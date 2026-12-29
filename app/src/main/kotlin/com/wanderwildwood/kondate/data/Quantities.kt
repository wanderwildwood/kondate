package com.wanderwildwood.kondate.data

import com.wanderwildwood.kondate.importer.RecipeWords
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Amounts at the head of an ingredient line, and the same line for more or fewer people.
 *
 * A scaled amount is rounded to what a cook can measure, by what it counts (see [rounded]), and
 * never to nothing. A line that is not scaled is left exactly as written.
 *
 * Only a number the line starts with is changed — "2 cups flour", "1 1/2 tsp salt", "½ onion",
 * "400g tomatoes", "2-3 cloves garlic". Anything else is left as written: "salt to taste" has
 * nothing to scale, and a number in the middle of a line ("1 can (400 g) tomatoes") is more often
 * a size than an amount, so only the 1 changes. Scaling is arithmetic, not cooking: three eggs
 * for half the servings comes out as 1 1/2, and the cook decides.
 */
object Quantities {

    private val VULGAR = mapOf(
        '½' to 0.5, '¼' to 0.25, '¾' to 0.75, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3,
        '⅛' to 0.125, '⅜' to 0.375, '⅝' to 0.625, '⅞' to 0.875,
        '⅕' to 0.2, '⅖' to 0.4, '⅗' to 0.6, '⅘' to 0.8, '⅙' to 1.0 / 6, '⅚' to 5.0 / 6,
    )
    private const val V = "½¼¾⅓⅔⅛⅜⅝⅞⅕⅖⅗⅘⅙⅚"

    /** One amount: 1 1/2, 1½, ½, 3/4, 1.5, 1,5, 2. The fraction slash ⁄ counts as /. */
    private const val AMOUNT = """\d+\s+\d+\s*[/⁄]\s*\d+|\d+\s*[$V]|[$V]|\d+\s*[/⁄]\s*\d+|\d+(?:[.,]\d+)?"""

    /** A line's head: an optional bullet, an amount, and perhaps a range to a second one. */
    private val HEAD = Regex("""^(\s*(?:[-•*]\s+)?)($AMOUNT)(?:(\s*(?:-|–|—|to)\s*)($AMOUNT))?""")

    /** What an amount counts, which decides how finely it is worth saying. */
    private enum class Measure { COUNT, SPOON, GRAMS, LITERS }

    /** Grams and milliliters: a scale or a jug. */
    private val GRAMS = setOf("g", "gr", "gram", "grams", "gramm", "gramme", "grammes", "gramos", "grammi", "gramow", "gramy", "mg", "ml", "dag", "dkg", "milliliter", "milliliters", "millilitre", "millilitres")

    /** The larger metric units, where a decimal is the usual way to write a part. */
    private val LITERS = setOf("kg", "l", "cl", "dl", "kilo", "kilos", "liter", "liters", "litre", "litres", "litro", "litros", "litri", "litry", "litrow")

    /** Spoons, cups and the old weights: measured in quarters and thirds. Compared without accents. */
    private val SPOONS = setOf(
        "tsp", "tsps", "teaspoon", "teaspoons", "tbsp", "tbsps", "tbs", "tbl", "tablespoon", "tablespoons", "t", "c", "cup", "cups",
        "lb", "lbs", "pound", "pounds", "oz", "ounce", "ounces", "fl", "pint", "pints", "quart", "quarts", "stick", "sticks",
        "tl", "el", "teeloffel", "essloffel", "teel", "essl", "tasse", "tassen", "tasses", "cuillere", "cuilleres", "cs", "cc",
        "cucharada", "cucharadas", "cucharadita", "cucharaditas", "taza", "tazas",
        "cucchiaio", "cucchiai", "cucchiaino", "cucchiaini", "tazza", "tazze",
        "lyzka", "lyzki", "lyzek", "lyzeczka", "lyzeczki", "lyzeczek", "szklanka", "szklanki", "szklanek", "msk", "tsk", "krm",
    )

    /** The word after an amount, past a "heaped" or a "large". */
    private val UNIT_WORD = Regex("""^\s*(?:(?:heaped|heaping|level|rounded|generous|scant|good|big|large|small|medium|gestrichene[rn]?|gehaufte[rn]?|knappe[rn]?)\s+)*(\p{L}+)""")

    private fun measureOf(rest: String): Measure {
        val word = UNIT_WORD.find(RecipeWords.plain(rest))?.groupValues?.get(1)
        return when (word) {
            in GRAMS -> Measure.GRAMS
            in LITERS -> Measure.LITERS
            in SPOONS -> Measure.SPOON
            else -> Measure.COUNT
        }
    }

    private val COOK_PARTS = listOf(0.0, 1.0 / 4, 1.0 / 3, 1.0 / 2, 2.0 / 3, 3.0 / 4, 1.0)

    private fun toStep(value: Double, step: Double): Double = max(step, (value / step).roundToLong() * step)

    /** The nearest quarter or third; an eighth for the smallest pinch of a spoon, and never nothing. */
    private fun toCookPart(value: Double): Double {
        if (value >= 10) return value.roundToLong().toDouble()
        if (value < 0.1875) return 0.125
        val whole = floor(value)
        return whole + COOK_PARTS.minBy { abs(it - (value - whole)) }
    }

    /**
     * [value] written as a cook would measure it. Things counted (eggs, onions, tins) come to
     * whole or half numbers; spoons and cups to quarters and thirds; grams and milliliters to
     * steps that grow with the amount (110 g rather than 108 g); kilograms and liters to 0.05.
     * [asWritten] is the unscaled amount: one written smaller than a half keeps its quarters.
     */
    private fun rounded(value: Double, asWritten: Double, measure: Measure, decimal: Boolean): String = when (measure) {
        Measure.GRAMS -> {
            val step = when {
                value < 1 -> 0.1
                value < 5 -> 0.5
                value < 20 -> 1.0
                value < 500 -> 5.0
                value < 1000 -> 10.0
                else -> 25.0
            }
            write(toStep(value, step), decimal = true)
        }
        Measure.LITERS -> {
            val r = toStep(value, 0.05)
            val part = r - floor(r)
            val quarters = listOf(0.0, 0.25, 0.5, 0.75, 1.0).any { abs(it - part) < 0.001 }
            write(r, decimal || !quarters)
        }
        Measure.SPOON -> write(toCookPart(value), decimal)
        Measure.COUNT -> write(
            when {
                value >= 10 -> value.roundToLong().toDouble()
                asWritten < 0.5 -> toCookPart(value)
                else -> toStep(value, 0.5)
            },
            decimal,
        )
    }

    /** The value of one amount as written, or null. */
    fun parse(text: String): Double? {
        val t = text.trim().replace('⁄', '/')
        if (t.isEmpty()) return null
        Regex("""^(\d+)\s+(\d+)\s*/\s*(\d+)$""").matchEntire(t)?.let { m ->
            val d = m.groupValues[3].toDouble()
            return if (d == 0.0) null else m.groupValues[1].toDouble() + m.groupValues[2].toDouble() / d
        }
        Regex("""^(\d+)?\s*([$V])$""").matchEntire(t)?.let { m ->
            return (m.groupValues[1].toDoubleOrNull() ?: 0.0) + VULGAR.getValue(m.groupValues[2][0])
        }
        Regex("""^(\d+)\s*/\s*(\d+)$""").matchEntire(t)?.let { m ->
            val d = m.groupValues[2].toDouble()
            return if (d == 0.0) null else m.groupValues[1].toDouble() / d
        }
        Regex("""^\d+(?:[.,]\d+)?$""").matchEntire(t)?.let { return t.replace(',', '.').toDouble() }
        return null
    }

    /**
     * [line] with the amount at its head multiplied by [factor], written the way the line wrote
     * it: a fraction stays a fraction where one fits, a decimal stays a decimal. A line with no
     * amount at its head comes back as it was.
     */
    fun scale(line: String, factor: Double): String {
        if (abs(factor - 1.0) < 1e-9) return line
        val m = HEAD.find(line) ?: return line
        val first = m.groups[2]!!.value
        // "1,000 g" (or "1.000 g") is a thousand, not one; a figure written that way is left alone.
        if (Regex("""^[1-9]\d{0,2}[.,]\d{3}$""").matches(first)) return line
        val a = parse(first) ?: return line
        // "00 flour" is a kind of flour, not no flour.
        if (a == 0.0) return line
        val sep = m.groups[3]?.value
        val second = m.groups[4]?.value
        val b = if (sep != null && second != null) parse(second) else null
        // A figure that runs on past a comma ("1,250,000") is not one this can read; leave it.
        val after = line.substring(m.range.last + 1)
        if (after.startsWith(",") && after.drop(1).firstOrNull()?.isDigit() == true) return line
        // "2% milk" is a strength and "1-inch piece" a size.
        if (after.startsWith("%") || (after.length > 1 && after[0] == '-' && after[1].isLetter())) return line
        val decimal = first.contains('.') || first.contains(',')
        val measure = measureOf(if (b != null) after else line.substring(m.groups[2]!!.range.last + 1))
        fun say(v: Double): String {
            val s = rounded(v * factor, v, measure, decimal)
            return if (first.contains(',')) s.replace('.', ',') else s
        }
        val head = m.groups[1]!!.value
        val scaled = if (sep != null && b != null) {
            val low = say(a)
            val high = say(b)
            if (low == high) low else low + sep + high
        } else {
            say(a)
        }
        val end = if (b != null) m.range.last + 1 else m.groups[2]!!.range.last + 1
        val rest = line.substring(end)
        // "1½cups" had the unit touching; a written amount that now ends in a fraction needs a space.
        val gap = if (rest.isNotEmpty() && rest[0].isLetter() && scaled.contains('/') && first.last() in V) " " else ""
        return head + scaled + gap + rest
    }

    private val FRACTIONS = listOf(
        1.0 / 8 to "1/8", 1.0 / 4 to "1/4", 1.0 / 3 to "1/3", 3.0 / 8 to "3/8", 1.0 / 2 to "1/2",
        5.0 / 8 to "5/8", 2.0 / 3 to "2/3", 3.0 / 4 to "3/4", 7.0 / 8 to "7/8",
    )

    /**
     * An amount written for a cook: a whole number when it is one (within a hair), else a whole
     * number and a kitchen fraction (1/8 to 7/8, thirds) when one is close, else up to two
     * decimal places. [decimal] keeps the decimal form for a line that used it ("1.5 kg").
     * Twenty and over is rounded to a whole number: nobody weighs 187.5 g of flour.
     */
    fun write(value: Double, decimal: Boolean = false): String {
        if (value >= 20) return value.roundToLong().toString()
        val whole = floor(value)
        val part = value - whole
        if (part < 0.02) return whole.toLong().toString()
        if (part > 0.98) return (whole + 1).toLong().toString()
        if (!decimal) {
            val near = FRACTIONS.minBy { abs(it.first - part) }
            if (abs(near.first - part) < 0.02) {
                return if (whole >= 1) "${whole.toLong()} ${near.second}" else near.second
            }
        }
        val rounded = (value * 100).roundToLong() / 100.0
        return rounded.toString().trimEnd('0').trimEnd('.')
    }
}
