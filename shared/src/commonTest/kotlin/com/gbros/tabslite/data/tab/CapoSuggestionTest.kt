package com.gbros.tabslite.data.tab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CapoSuggestionTest {
    @Test
    fun chordCountIncludesEveryPlayedOccurrenceButNotHints() {
        assertEquals(mapOf("Am" to 2, "C" to 1), countChords("{ch:Am}one {ch:C} {ch:(Am)}two {ch~:C} {nt:-}"))
    }

    @Test
    fun openChordsAreEasierThanBarreChords() {
        assertTrue(chordDifficulty("C")!! < chordDifficulty("F")!!)
        assertTrue(chordDifficulty("Bm")!! < chordDifficulty("C#")!!)
        assertTrue(chordDifficulty("G7")!! < chordDifficulty("B")!!)
        assertEquals(chordDifficulty("C"), chordDifficulty("C/E"))
        assertNull(chordDifficulty("not a chord"))
    }

    @Test
    fun noCapoKeepsAlreadyEasyWrittenChords() {
        val best = suggestCapos(countChords("{ch:C}hello {ch:G}"), soundingSteps = 0, count = 1).single()
        assertEquals(CapoSuggestion(transpose = 0, capo = 0, difficulty = 0.0), best)
    }

    @Test
    fun rankedShapesKeepTheSoundingKey() {
        val choices = suggestCapos(countChords("{ch:E}hello"), soundingSteps = 0, count = 20)
        assertEquals(listOf(0, 2, 4), choices.take(3).map { it.capo })
        assertEquals(listOf(0, -2, -4), choices.take(3).map { it.transpose })
        assertEquals((0..7).toSet(), choices.map { it.capo }.toSet())
        assertTrue(choices.all { isSameTransposition(0, it.transpose + it.capo) })
        assertTrue(suggestCapos(countChords("{ch:F}hello"), soundingSteps = 21).all {
            it.transpose in -6..5 && isSameTransposition(21, it.transpose + it.capo)
        })
    }

    @Test
    fun unknownChordsDoNotProduceSuggestions() {
        assertTrue(suggestCapos(emptyMap(), soundingSteps = 0).isEmpty())
        assertTrue(suggestCapos(mapOf("123" to 2), soundingSteps = 0).isEmpty())
    }

    @Test
    fun labelsSeparateEasyMediumAndHardWays() {
        assertEquals(ChordDifficulty.Easy, CapoSuggestion(0, 0, 0.0).level)
        assertEquals(ChordDifficulty.Medium, CapoSuggestion(0, 0, 0.5).level)
        assertEquals(ChordDifficulty.Medium, CapoSuggestion(0, 0, 1.49).level)
        assertEquals(ChordDifficulty.Hard, CapoSuggestion(0, 0, 1.5).level)
    }
}
