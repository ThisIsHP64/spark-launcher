package dev.gearturner.sparklauncher.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

class ChoiceFilterTest {

    private val choices = listOf(Choice(1, "Google Maps"), Choice(2, "Messages"), Choice(3, "Maps Go"))

    @Test
    fun blankQueryKeepsEveryChoiceInOrder() {
        assertEquals(listOf(1, 2, 3), filterChoices(choices, "  ").map { it.value })
    }

    @Test
    fun matchingIgnoresCaseAndKeepsOrder() {
        assertEquals(listOf(1, 3), filterChoices(choices, "MAPS").map { it.value })
    }

    @Test
    fun noMatchLeavesNothing() {
        assertEquals(emptyList<Int>(), filterChoices(choices, "mail").map { it.value })
    }
}
