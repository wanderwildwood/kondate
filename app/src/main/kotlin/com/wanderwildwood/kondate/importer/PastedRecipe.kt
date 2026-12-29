package com.wanderwildwood.kondate.importer

import com.wanderwildwood.kondate.data.Durations
import com.wanderwildwood.kondate.data.Plain
import com.wanderwildwood.kondate.data.Recipe
import com.wanderwildwood.kondate.data.Step
import com.wanderwildwood.kondate.importer.RecipeWords.Kind
import com.wanderwildwood.kondate.importer.RecipeWords.Part

/**
 * A recipe draft made from text copied out of a browser or an email: the one route that works
 * whatever a site thinks of apps. Nothing is fetched; it only reads the words it is given.
 *
 * The first line is the name. Lines under an Ingredients heading are the ingredients, lines
 * under Instructions, Directions, Method, Steps or Preparation are the method; the same in the
 * other languages [RecipeWords] knows. A Serves or
 * Yield line and Prep, Cook or Total lines fill those boxes. Without headings, a line that
 * starts with a quantity is an ingredient and a numbered line is a step. Whatever it cannot
 * place goes to the notes, so no word is lost; the person edits the draft before saving.
 */
object PastedRecipe {

    private enum class Mode { NONE, INGREDIENTS, STEPS, NOTES }

    private val MARKUP = Regex("""(\*\*|__|`)""")
    private val BULLET = Regex("""^(?:\[[ xX]?]\s*|[•·‣◦▪▫■□☐☑✓✔►▶○●*\-–—+]\s*)+""")
    private const val STEP = "(?:step|schritt|étape|etape|paso|passo|krok|steg)"
    private val NUMBERING = Regex("""^(?:$STEP\s*)?\d{1,2}\s*(?:[.:)]|\s[-–—])\s+""", RegexOption.IGNORE_CASE)
    private val NUMBER_ONLY = Regex("""^(?:$STEP\s*)?\d{1,2}\s*[.:)]?$""", RegexOption.IGNORE_CASE)
    private val QUANTITY_FIRST = Regex(
        """^(?:\d|[½¼¾⅓⅔⅛]|(?:a|one|two|three|half)\s+(?:pinch|dash|handful|few|bunch|clove|can|tin|small|large|medium|cup|tsp|tbsp)\b)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String): Recipe {
        var name = ""
        var yield = ""
        var prep = ""
        var cook = ""
        var total = ""
        val ingredients = mutableListOf<String>()
        val steps = mutableListOf<Step>()
        val notes = mutableListOf<String>()
        var mode = Mode.NONE
        var seenSteps = false

        for (raw in text.replace("\r", "").lines()) {
            val line = raw.replace(MARKUP, "").replace(' ', ' ').trim()
            if (line.isEmpty()) continue
            if (name.isEmpty()) {
                name = line.trimStart('#').trim().trimEnd(':').trim()
                continue
            }
            val heading = headingOf(line)
            if (heading != null) {
                when (RecipeWords.partOf(heading)) {
                    Part.INGREDIENTS -> {
                        mode = Mode.INGREDIENTS
                        // "Ingredients for the sauce" opens a part of the list, and names it.
                        RecipeWords.groupInHeading(heading)?.let { ingredients += "# $it" }
                        if (yield.isEmpty()) yield = RecipeWords.yieldInHeading(heading)?.let(::yieldText).orEmpty()
                        continue
                    }
                    Part.STEPS -> { mode = Mode.STEPS; seenSteps = true; continue }
                    Part.NOTES -> { mode = Mode.NOTES; continue }
                    Part.END -> { mode = Mode.NOTES; notes += line.trimEnd(':'); continue }
                    null -> Unit
                }
            }
            if (mode == Mode.NONE && yield.isEmpty()) {
                val feeds = RecipeWords.yieldLine(line)
                if (feeds != null) { yield = feeds; continue }
            }
            val meta = metaIn(line, strict = mode == Mode.INGREDIENTS || mode == Mode.STEPS)
            if (meta != null) {
                for ((kind, value) in meta) {
                    when (kind) {
                        Kind.YIELD -> if (yield.isEmpty()) yield = yieldText(value)
                        Kind.PREP -> if (prep.isEmpty()) prep = timeText(value)
                        Kind.COOK -> if (cook.isEmpty()) cook = timeText(value)
                        Kind.TOTAL -> if (total.isEmpty()) total = timeText(value)
                    }
                }
                continue
            }
            val bare = line.replace(BULLET, "").trim()
            if (bare.isEmpty()) continue
            when (mode) {
                Mode.INGREDIENTS -> ingredients += partIn(bare)?.let { "# $it" } ?: bare
                Mode.STEPS -> {
                    if (NUMBER_ONLY.matches(bare)) continue
                    steps += Step(bare.replace(NUMBERING, "").trim())
                }
                Mode.NOTES -> notes += line
                Mode.NONE -> when {
                    NUMBERING.containsMatchIn(bare) && !seenSteps && bare.length > 12 -> steps += Step(bare.replace(NUMBERING, "").trim())
                    QUANTITY_FIRST.containsMatchIn(bare) && bare.length <= 100 && !NUMBERING.containsMatchIn(bare) -> ingredients += bare
                    else -> notes += line
                }
            }
        }
        // A total the text did not give is the sum, when it gave both parts as times.
        if (total.isEmpty()) {
            val p = Durations.isoSeconds(prep)
            val c = Durations.isoSeconds(cook)
            if (p != null && c != null) total = Durations.isoOfMinutes((p + c) / 60)
        }
        return Recipe(
            id = "",
            name = name,
            recipeYield = yield,
            prepTime = prep,
            cookTime = cook,
            totalTime = total,
            ingredients = ingredients,
            steps = steps,
            notes = notes.joinToString("\n"),
        )
    }

    /**
     * The part a line among the ingredients names: "# Sauce", a short line ending in a colon
     * ("For the sauce:"), or a "For the sauce" with no colon. Null for an ingredient.
     */
    private fun partIn(line: String): String? {
        if (line.startsWith("#")) return Plain.partName(line)?.trimEnd(':', ' ', '#')?.takeIf { it.isNotEmpty() }
        if (line.length > 50 || QUANTITY_FIRST.containsMatchIn(line)) return null
        if (line.endsWith(":")) return line.trimEnd(':', ' ').takeIf { it.isNotEmpty() }
        return line.takeIf { RecipeWords.isForPart(it) }
    }

    /** A line that is only a heading, bare: "Ingredients:", "## Method", "INSTRUCTIONS". */
    private fun headingOf(line: String): String? {
        val h = line.trimStart('#', ' ').trimEnd(':', ' ', '#')
        return if (h.isNotEmpty() && h.length <= 40) h else null
    }

    /**
     * The label and value pairs of a line that is made of them ("Prep Time: 10 mins  Cook Time: 20 mins"),
     * or null when the line does not start with a label. Inside the ingredients and the method
     * a colon is required, so "Cook 5 minutes until golden" stays a step.
     */
    private fun metaIn(line: String, strict: Boolean): List<Pair<Kind, String>>? {
        if (line.length > 140) return null
        val body = line.replace(BULLET, "")
        val found = (if (strict) RecipeWords.LABEL_STRICT else RecipeWords.LABEL).findAll(RecipeWords.plain(body)).toList()
        if (found.isEmpty() || found[0].range.first != 0) return null
        return found.mapIndexed { i, m ->
            val end = if (i + 1 < found.size) found[i + 1].range.first else body.length
            RecipeWords.kindOf(m) to body.substring(m.range.last + 1, end).trimStart(' ', ':', '-', '–').trim(' ', '|', ',', ';', '·', '•')
        }.takeIf { pairs -> pairs.all { it.second.isNotEmpty() } }
    }

    private fun yieldText(value: String): String =
        if (value.all { it.isDigit() } ) "$value servings" else value

    /**
     * Whether text copied somewhere is long enough to be a recipe: three lines or more. A word, a
     * password or an address that happens to be on the clipboard is not made into one.
     */
    fun looksLikeOne(text: String): Boolean = text.lines().count { it.isNotBlank() } >= 3

    /** "1 hour 15 minutes" as an ISO duration; words it cannot read ("overnight") as they were written. */
    private fun timeText(value: String): String {
        val seconds = Durations.inText(RecipeWords.timeInEnglish(value)).firstOrNull()?.seconds
        val minutes = seconds?.let { (it + 30) / 60 }
        return if (minutes != null && minutes > 0) Durations.isoOfMinutes(minutes) else value
    }
}
