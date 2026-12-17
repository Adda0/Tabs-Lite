package com.gbros.tabslite.data.tab

import com.gbros.tabslite.utilities.SongSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MergedSongSearchResultTest {
    @Test
    fun versionsShareAKeyAcrossCaseDiacriticsAndPunctuation() {
        assertEquals("dont stop me now" to "queen", songKey(" Don't - STOP, me now!! ", "QUEEN"))
        assertEquals(songKey("Fešáci", "Michal Tučný"), songKey("Fes\u030ca\u0301ci", "MICHAL TUCNY"))
        assertEquals(songKey("Blowin’ in the Wind", "Bob Dylan"), songKey("Blowin In The Wind", "Bob Dylan"))
        assertNotEquals(songKey("Fešáci", "Michal Tučný"), songKey("Fešáci", "Someone Else"))
    }

    @Test
    fun mergeKeepsFirstRowAndCountsEachSongIdOnceAcrossOrigins() {
        val ug = Tab("ug1", songId = "ug", songName = "Fešáci", artistName = "Michal Tučný", versionsCount = 4)
        val ugOtherVersion = ug.copy(tabId = "ug2", songName = "FESACI", versionsCount = 6)
        val book = ug.copy(tabId = "kytaristka:artist:song", songId = "book", versionsCount = 0)
        val cover = ug.copy(tabId = "other", songId = "cover", artistName = "Someone Else", versionsCount = 1)
        val results = MergedSongSearchResult.merge(listOf(ug, cover, ugOtherVersion, book))
        assertEquals(listOf(ug, cover), results.map { it.tab })
        assertEquals(listOf(TabOrigin.UltimateGuitar, TabOrigin.Songbook(SongSource.KYTARISTKA)), results.first().origins)
        assertEquals(listOf(4, 1), results.map { it.versionCount })
    }
}
