package com.gbros.tabslite.data.tab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TranspositionTest {
    @Test
    fun favoritesParseLegacyOffsetsAndIgnoreInvalidEntries() {
        assertEquals(
            listOf(FavoriteKey(2, 0), FavoriteKey(-3, 1, best = true)),
            parseFavoriteKeys("2@0, -3*, x", defaultCapo = 1),
        )
        val favorites = listOf(FavoriteKey(2, 0), FavoriteKey(-3, 4, best = true))
        assertEquals("2@0,-3@4*", formatFavoriteKeys(favorites))
        assertEquals(favorites, parseFavoriteKeys(formatFavoriteKeys(favorites), defaultCapo = 1))
    }

    @Test
    fun migratedBestKeyUsesTheWrittenCapo() {
        val old = TabLocalData("song", favoriteTranspose = -3, favoriteTransposes = "-3, 2@0")
        assertEquals(listOf(FavoriteKey(-3, 2, best = true), FavoriteKey(2, 0)), old.favoriteKeys(writtenCapo = 2))
    }

    @Test
    fun favoritesMatchOctaveEquivalentShapesButNotADifferentCapo() {
        val preferred = FavoriteKey(2, 2)
        assertTrue(preferred.sameAs(14, 2))
        assertFalse(preferred.sameAs(2, 3))
        assertFalse(preferred.sameAs(3, 1)) // same sounding key, different shapes
        assertTrue(isSameTransposition(-12, 0))
        assertFalse(isSameTransposition(null, 0))
    }

    @Test
    fun theShortestIntervalHandlesEnharmonicAndGermanNames() {
        assertEquals(2, transposeBetweenKeys("C", "D"))
        assertEquals(-2, transposeBetweenKeys("D", "C"))
        assertEquals(6, transposeBetweenKeys("F#", "C"))
        assertEquals(-1, transposeBetweenKeys("C", "B"))
        assertEquals(0, transposeBetweenKeys("Hmi", "Bm"))
        assertEquals(0, transposeBetweenKeys("C♯", "D♭"))
        assertEquals(4, transposeBetweenKeys("Bb", "D"))
        assertEquals(-4, transposeBetweenKeys("f#m", "D"))
        assertNull(transposeBetweenKeys("X#", "C"))
        assertNull(transposeBetweenKeys("C", ""))
    }

    @Test
    fun keyFallsBackToTheFirstWrittenChordIgnoringHintsAndDecorations() {
        assertEquals("G", keyOrFirstChord("G", "{ch:Am7}"))
        assertEquals("Am", keyOrFirstChord("", "{ch~:G} la la {ch:{Am7}} {ch:C}"))
        assertEquals("C", keyOrFirstChord("", "{ch:Cmaj7}"))
        assertEquals("Hm", keyOrFirstChord("", "{ch:(Hmi)}"))
        assertEquals("", keyOrFirstChord("", "no chords"))
    }
}
