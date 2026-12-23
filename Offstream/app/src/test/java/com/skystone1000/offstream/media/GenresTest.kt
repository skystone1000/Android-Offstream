package com.skystone1000.offstream.media

import org.junit.Assert.assertEquals
import org.junit.Test

class GenresTest {
    @Test fun severalGenres_areSplit_andEachIsListedOnce() {
        assertEquals(listOf("Rock", "Jazz"), genresOf("Rock;rock ; Jazz"))
        assertEquals(listOf("Rock", "Jazz"), genresOf("Rock\u0000Jazz"))
    }

    @Test fun slash_isPartOfTheName() = assertEquals(listOf("R&B/Soul"), genresOf("R&B/Soul"))

    @Test fun numbersInANameAreKept() = assertEquals(listOf("2 Tone", "80s"), genresOf("2 Tone;80s"))

    @Test fun nothingUseful_givesNoGenre() =
        listOf(null, "", " ; ", "<unknown>", "(17)", "17").forEach { assertEquals("for $it", emptyList<String>(), genresOf(it)) }
}
