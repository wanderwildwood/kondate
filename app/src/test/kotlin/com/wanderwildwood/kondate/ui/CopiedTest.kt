package com.wanderwildwood.kondate.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CopiedTest {
    @Test
    fun anAddressIsReadAsAPage() {
        assertEquals(Copied.Link("https://example.com/soup"), Copied.of("https://example.com/soup"))
        assertEquals(Copied.Link("https://example.com/soup"), Copied.of("Leek soup\nhttps://example.com/soup"))
    }

    @Test
    fun aRecipeIsSortedEvenWithAnAddressInIt() {
        val text = "Soup\nIngredients\n1 leek\nMethod\nBoil.\nhttps://example.com/soup"
        assertEquals(Copied.Recipe(text), Copied.of(text))
    }

    @Test
    fun aWordOrTwoOnlyGoesInTheBox() {
        assertEquals(Copied.Words("hunter2"), Copied.of("hunter2"))
        assertEquals(Copied.Words("Soup\n\n1 leek\n"), Copied.of("Soup\n\n1 leek\n"))
    }

    @Test
    fun nothingIsNothing() {
        assertEquals(Copied.Nothing, Copied.of(""))
        assertEquals(Copied.Nothing, Copied.of(" \n "))
    }
}
