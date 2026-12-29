package com.wanderwildwood.kondate.importer

import java.text.Normalizer

/**
 * The words pasted recipes use for their own parts, in English, German, French, Spanish, Italian,
 * Polish and Swedish: the headings, the lines that say how many it feeds and how long it takes.
 * Everything here is compared [plain]: lower case, no accents.
 */
internal object RecipeWords {

    enum class Part { INGREDIENTS, STEPS, NOTES, END }

    enum class Kind { YIELD, PREP, COOK, TOTAL }

    private val MARKS = Regex("\\p{Mn}+")

    /** Lower case and without accents, one letter for one letter, so a place in it is the same place in [text]. */
    fun plain(text: String): String = buildString(text.length) {
        for (c in text) {
            val bare = when (c) {
                'ł', 'Ł' -> "l"
                '’' -> "'"
                '\u00a0', '\u202f' -> " "
                else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD).replace(MARKS, "").lowercase()
            }
            append(if (bare.length == 1) bare[0] else c)
        }
    }

    // English first, then de, fr, es, it, pl, sv.
    private val INGREDIENTS = Regex(
        """^(?:ingredients?(?:\s+list)?|zutaten(?:liste)?|ingredientes|ingredienti|skladniki|ingredienser)""" +
            """(?:\s+(?:for|fur|pour|para|per|na|dla|till)\b(.*))?$""",
    )
    private val YOU_NEED = Regex("""^(?:what )?you'?ll need$""")
    private val STEPS = Regex(
        """^(?:(?:(?:cooking|preparation|recipe)\s+)?(?:instructions?|directions?|method|steps?|preparation|procedure)(?:\s+steps?)?|""" +
            """zubereitung(?:sschritte)?|anleitung|arbeitsschritte|schritte|so (?:geht'?s|wird'?s gemacht)|""" +
            """etapes?(?: de (?:la )?preparation)?|realisation|methode|""" +
            """(?:modo de )?(?:preparacion|elaboracion)|instrucciones|pasos|procedimiento|""" +
            """preparazione|procedimento|istruzioni|esecuzione|""" +
            """(?:sposob )?(?:przygotowani[ea]|wykonani[ea])|instrukcj[ae]|kroki|""" +
            """tillagning|gor sa har|instruktioner|metod|steg)$""",
    )
    private val NOTES = Regex(
        """^(?:(?:recipe\s+|cook'?s\s+)?(?:notes?|tips?)|notizen|tipps?|hinweise?|anmerkung(?:en)?|astuces?|conseils?|remarques?|""" +
            """notas?|consejos?|trucos?|consigli[o]?|suggeriment[io]|notatki|uwagi|wskazowki|porady|anteckningar)$""",
    )
    private val END = Regex(
        """^(?:nutrition(?:\s+(?:facts|information|info))?|equipment|comments?|reviews?|related(?:\s+recipes?)?|""" +
            """you may also like|more recipes?|share(?:\s+this.*)?|leave a (?:comment|reply)|rate this recipe|""" +
            """did you make this.*|storage|print recipe|""" +
            """nahrwert(?:e|angaben)?(?: pro portion)?|utensilien|zubehor|kommentare?|bewertungen|ahnliche rezepte|""" +
            """valeurs? nutritionnelles?|ustensiles|materiel|commentaires?|""" +
            """informacion nutricional|valores nutricionales|utensilios|comentarios?|""" +
            """valori nutrizionali|commenti|wartosci odzywcze|komentarze|naringsvarden?|kommentarer)$""",
    )

    /** What a heading (bare, without its marks and colon) opens, or null when it is no heading. */
    fun partOf(heading: String): Part? = plain(heading).let { h ->
        when {
            INGREDIENTS.matches(h) || YOU_NEED.matches(h) -> Part.INGREDIENTS
            STEPS.matches(h) -> Part.STEPS
            NOTES.matches(h) -> Part.NOTES
            END.matches(h) -> Part.END
            else -> null
        }
    }

    /** "4 Personen" out of the heading "Zutaten für 4 Personen"; null when it says no number. */
    fun yieldInHeading(heading: String): String? {
        val rest = INGREDIENTS.matchEntire(plain(heading))?.groups?.get(1) ?: return null
        return heading.substring(rest.range).trim().takeIf { r -> r.any { it.isDigit() } }
    }

    private val PREPOSITION = Regex("""\s(?:for|fur|pour|para|per|na|dla|till)\b""")

    /**
     * "For the sauce" out of the heading "Ingredients for the sauce"; null when the heading names
     * no part, only the ingredients or how many they feed.
     */
    fun groupInHeading(heading: String): String? {
        val h = plain(heading)
        val rest = INGREDIENTS.matchEntire(h)?.groups?.get(1)?.value ?: return null
        if (rest.isBlank() || rest.any { it.isDigit() } || PEOPLE_WORD.containsMatchIn(rest)) return null
        val from = PREPOSITION.find(h)?.range?.first ?: return null
        return heading.substring(from).trim().replaceFirstChar { it.uppercase() }
    }

    // A part named without a colon: "For the sauce", "Für den Teig", "Na ciasto", "Till såsen".
    private val FOR_PART = Regex(
        """^(?:(?:for|to make) the\s.+|to (?:serve|garnish|finish|decorate)|fur (?:den|die|das)\s.+|zum (?:servieren|garnieren)|""" +
            """pour (?:la|le|les|l')\s?.+|para (?:la|el|los|las)\s.+|per (?:il|la|le|i|lo|gli|l')\s?.+|""" +
            """(?:na|do) (?:ciasto|farsz|sos|sosu|nadzienie|krem|polewe|marynate|podania|dekoracji)|""" +
            """till (?:servering(?:en)?|garnering|sasen|fyllningen|degen|smeten))$""",
    )

    /** Whether a line with no amount and no colon names a part of the ingredients. */
    fun isForPart(line: String): Boolean =
        line.length <= 40 && line.none { it.isDigit() || it == ',' } && FOR_PART.matches(plain(line))

    private const val PEOPLE = "servings?|personen|portionen|portion|personnes?|parts?|portions|personas?|raciones|porciones|comensales|" +
        "person[ae]|porzioni|osob|osoby|porcj[aei]|portioner|personer"
    private val PEOPLE_WORD by lazy { Regex("""\b(?:$PEOPLE|people)\b""") }

    private val WHOLE_YIELD = Regex("""^(?:(?:for|fur|pour|para|per|dla|till)\s+)?(\d+(?:\s*[-–]\s*\d+)?\s+(?:$PEOPLE))$""")

    /** A line that only says how many it feeds: "Pour 4 personnes", "4 Portionen". */
    fun yieldLine(line: String): String? =
        WHOLE_YIELD.matchEntire(plain(line))?.groups?.get(1)?.let { line.substring(it.range) }

    private const val YIELDS = "serves|servings?|serving size|yield|makes|" +
        "portionen|personen|ergibt|portions|personnes|raciones|porciones|comensales|porzioni|dosi per|liczba porcji|porcje|antal portioner|portioner"
    private const val PREPS = "prep(?:aration)?(?:\\s+time)?|" +
        "vorbereitungszeit|vorbereitung|arbeitszeit|zubereitungszeit|zubereitung|temps de preparation|tiempo de preparacion|preparacion|" +
        "tempo di preparazione|preparazione|czas przygotowania|forberedelsetid|forberedelse"
    private const val COOKS = "cook(?:ing)?(?:\\s+time)?|" +
        "koch-?\\s*/\\s*backzeit|kochzeit|backzeit|garzeit|temps de cuisson|cuisson|tiempo de coccion|coccion|tempo di cottura|cottura|" +
        "czas gotowania|czas pieczenia|koktid|tillagningstid"
    private const val TOTALS = "total(?:\\s+time)?|ready\\s+in|" +
        "gesamtzeit|temps total|tiempo total|tempo totale|czas calkowity|calkowity czas|total tid|totaltid"
    private const val NUMBER_WORDS = "one|two|three|four|five|six|eight|ten|twelve"

    /** The label at the start of a "Prep time: 10 min" line, and any after it on the same line. */
    val LABEL = Regex(
        """\b(?:($YIELDS)|($PREPS)|($COOKS)|($TOTALS))\b(?=\s*:|\s+(?:(?:ca|env|ok)\b\.?\s*)?(?:\d|[½¼¾⅓⅔]|(?:$NUMBER_WORDS)\b))""",
    )

    /** The same, only where a colon follows. */
    val LABEL_STRICT = Regex("""\b(?:($YIELDS)|($PREPS)|($COOKS)|($TOTALS))\b(?=\s*:)""")

    fun kindOf(label: MatchResult): Kind = when {
        label.groups[1] != null -> Kind.YIELD
        label.groups[2] != null -> Kind.PREP
        label.groups[3] != null -> Kind.COOK
        else -> Kind.TOTAL
    }

    private val HOURS = Regex("""\b(?:stunden?|std|heures?|horas?|or[ae]|godzin[aey]?|godz|timm(?:e|ar)|tim)\b\.?""")
    private val MINUTES = Regex("""\b(?:minuten|minutos?|minut[io]|minuty|minuter|minut)\b""")
    private val AND = Regex("""(?<=hours|minutes)\s+(?:und|et|y|e|i|och)\s+(?=\d)""")
    private val H_THEN_MINUTES = Regex("""(\d+)\s*h\s*(\d{1,2})(?!\d|\s*[a-z])""")
    private val H_ALONE = Regex("""(\d)\s+h\b""")

    /** A time in any of these languages said in English, for [com.wanderwildwood.kondate.data.Durations]. */
    fun timeInEnglish(value: String): String = plain(value)
        .replace(HOURS, "hours").replace(MINUTES, "minutes").replace(AND, " and ")
        .replace(H_THEN_MINUTES, "$1h $2m").replace(H_ALONE, "$1h")
}
