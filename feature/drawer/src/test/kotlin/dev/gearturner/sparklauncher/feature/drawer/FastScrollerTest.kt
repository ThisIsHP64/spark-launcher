package dev.gearturner.sparklauncher.feature.drawer

import org.junit.Assert.assertEquals
import org.junit.Test

class FastScrollerTest {

    @Test
    fun eachLetterStartsAtItsFirstApp() {
        val sections = fastScrollSections(listOf("Alarm", "App", "Books", "Camera", "Chrome"))
        assertEquals(listOf(FastScrollSection("A", 0), FastScrollSection("B", 2), FastScrollSection("C", 3)), sections)
    }

    @Test
    fun accentsFileUnderTheirBareLetter() {
        assertEquals("E", sectionLetter("Écran"))
        assertEquals("A", sectionLetter("ärzte"))
    }

    @Test
    fun digitsAndSymbolsShareOneSection() {
        assertEquals("#", sectionLetter("1Password"))
        assertEquals("#", sectionLetter("@home"))
        assertEquals("#", sectionLetter("   "))
    }

    @Test
    fun otherScriptsKeepTheirOwnFirstCharacter() {
        assertEquals("Ж", sectionLetter("жизнь"))
        assertEquals("日", sectionLetter("日記"))
    }

    @Test
    fun aLetterSeenAgainLaterIsNotListedTwice() {
        val sections = fastScrollSections(listOf("Alpha", "Beta", "apple"))
        assertEquals(listOf("A", "B"), sections.map { it.letter })
    }

    @Test
    fun aFingerPicksTheLetterWhoseShareItIsIn() {
        assertEquals(0, sectionAt(0f, 4))
        assertEquals(1, sectionAt(0.26f, 4))
        assertEquals(3, sectionAt(1f, 4))
        // a finger dragged past either end stays on the first or last letter
        assertEquals(0, sectionAt(-0.5f, 4))
        assertEquals(3, sectionAt(1.5f, 4))
    }
}
