package com.wanderwildwood.kondate.importer

import com.wanderwildwood.kondate.data.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pasted recipes in the languages other than English that the headings are known in. */
class PastedLanguagesTest {

    private fun check(text: String, yield: String, prep: String, cook: String, ingredients: Int, steps: Int, notes: String = ""): Recipe {
        val r = PastedRecipe.parse(text)
        assertEquals("yield", yield, r.recipeYield)
        assertEquals("prep", prep, r.prepTime)
        assertEquals("cook", cook, r.cookTime)
        assertEquals(r.ingredients.toString(), ingredients, r.ingredients.size)
        assertEquals(r.steps.toString(), steps, r.steps.size)
        assertEquals("notes", notes, r.notes)
        return r
    }

    @Test
    fun german() {
        val r = check(
            "Linsensuppe\nVorbereitungszeit: 15 Minuten\nKochzeit: 1 Stunde und 10 Minuten\nGesamtzeit ca. 85 Min.\n" +
                "Zutaten für 4 Personen\n250 g Linsen\n1 Zwiebel\nSalz\nZubereitung\nSchritt 1: Die Zwiebel schneiden.\nAlles kochen.\nTipps\nSchmeckt auch kalt.",
            "4 Personen", "PT15M", "PT1H10M", 3, 2, "Schmeckt auch kalt.",
        )
        assertEquals("PT1H25M", r.totalTime)
        assertEquals("Die Zwiebel schneiden.", r.steps[0].text)
    }

    @Test
    fun french() {
        check(
            "Soupe aux poireaux\nPour 4 personnes\nPréparation : 20 min\nTemps de cuisson : 1 h 30\nIngrédients :\n- 3 poireaux\n- 1 l d’eau\n" +
                "Préparation\nÉtape 1\nLaver les poireaux.\nÉtape 2\nCuire doucement.\nAstuces\nServir chaud.",
            "4 personnes", "PT20M", "PT1H30M", 2, 2, "Servir chaud.",
        )
    }

    @Test
    fun spanish() {
        check(
            "Tortilla de patatas\nRaciones: 6 personas\nTiempo de preparación: 10 minutos\nTiempo de cocción: 1 hora y 5 minutos\nINGREDIENTES\n4 patatas\n6 huevos\n" +
                "Elaboración\n1. Freír las patatas.\n2. Añadir los huevos.\nConsejos\nMejor tibia.",
            "6 personas", "PT10M", "PT1H5M", 2, 2, "Mejor tibia.",
        )
    }

    @Test
    fun italian() {
        check(
            "Pasta e ceci\nPreparazione: 15 minuti\nCottura: 2 ore\nIngredienti per 4 persone\n200 g di pasta\n1 spicchio d'aglio\n" +
                "Procedimento\nScaldare l'olio.\nUnire i ceci.",
            "4 persone", "PT15M", "PT2H", 2, 2,
        )
    }

    @Test
    fun polish() {
        check(
            "Zupa pomidorowa\nCzas przygotowania: 20 minut\nCzas gotowania: 1 godzina\nSkładniki na 4 porcje:\n1 kg pomidorów\n1 cebula\nsól\n" +
                "Sposób przygotowania:\nPokroić cebulę.\nGotować razem.",
            "4 porcje", "PT20M", "PT1H", 3, 2,
        )
    }

    @Test
    fun swedish() {
        check(
            "Ärtsoppa\n4 portioner\nTillagningstid: 1 timme och 30 minuter\nIngredienser\n5 dl gula ärtor\n1 gul lök\n" +
                "Gör så här\nBlötlägg ärtorna.\nKoka upp.",
            "4 portioner", "", "PT1H30M", 2, 2,
        )
    }

    @Test
    fun aWordInsideAnIngredientOrAStepIsNoHeading() {
        val r = PastedRecipe.parse("Brot\nZutaten\n500 g Mehl\n2 Portionen Hefe\nZubereitung\nPreparazione del pane\nKochzeit beachten und 20 Minuten warten.")
        assertEquals(listOf("500 g Mehl", "2 Portionen Hefe"), r.ingredients)
        assertEquals(2, r.steps.size)
        assertEquals("", r.recipeYield)
        assertEquals("", r.cookTime)
    }

    @Test
    fun aHeadingForAPartGivesNoNumberOfServings() {
        assertNull(RecipeWords.yieldInHeading("Zutaten für den Teig"))
        assertEquals("4 servings", PastedRecipe.parse("Soup\nIngredients for 4\n1 leek").recipeYield)
    }

    @Test
    fun plainKeepsEveryLetterInItsPlace() {
        val s = "Für Ärtsoppa, składniki – Étape ½ ’"
        assertEquals(s.length, RecipeWords.plain(s).length)
    }

    @Test
    fun ingredientGroupsInOtherLanguages() {
        fun list(text: String) = PastedRecipe.parse(text).ingredients
        assertEquals(
            listOf("# Für den Teig", "200 g Mehl", "# Für die Füllung", "2 Äpfel", "# Guss", "Zucker"),
            list("Kuchen\nZutaten für den Teig\n200 g Mehl\nZutaten für die Füllung\n2 Äpfel\nGuss:\nZucker"),
        )
        assertEquals(listOf("# Pour la sauce", "sel"), list("Plat\nIngrédients\nPour la sauce :\nsel"))
        assertEquals(listOf("# Para la salsa", "sal"), list("Plato\nIngredientes\nPara la salsa\nsal"))
        assertEquals(listOf("# Per il ripieno", "sale"), list("Piatto\nIngredienti\nPer il ripieno\nsale"))
        assertEquals(listOf("# Na ciasto", "sól"), list("Ciasto\nSkładniki\nNa ciasto\nsól"))
        assertEquals(listOf("# Till såsen", "salt"), list("Rätt\nIngredienser\nTill såsen\nsalt"))
    }
}
