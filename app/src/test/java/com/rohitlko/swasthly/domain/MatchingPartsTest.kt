package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MatchingPartsTest {

    private fun parts(name: String, query: String) = matchingParts(name, query).map(name::substring)

    @Test
    fun `finds the start of every matching word`() {
        assertEquals(listOf("Da", "da"), parts("Dal, dark", "da"))
        assertEquals(listOf("Rice", "whi"), parts("Rice, white, cooked", "whi rice"))
        assertEquals(listOf("Egg"), parts("Egg, whole", "EGGS"))
        assertEquals(listOf("Pât"), parts("Pâté", "pat"))
    }

    @Test
    fun `nothing for another name or no search`() {
        assertEquals(emptyList<String>(), parts("Lentils, dry", "dal"))
        assertEquals(emptyList<String>(), parts("Medal", "dal"))
        assertEquals(emptyList<String>(), parts("Dal", " "))
    }
}
