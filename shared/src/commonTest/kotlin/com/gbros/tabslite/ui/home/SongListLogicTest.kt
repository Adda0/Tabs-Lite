package com.gbros.tabslite.ui.home

import com.gbros.tabslite.data.playlist.PlaylistEntry
import com.gbros.tabslite.data.playlist.PlaylistTab
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.ui.common.SortBy
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongListLogicTest {
    private fun song(id: String, artist: String = "Artist") = PlaylistTab(
        Tab(tabId = id, songName = id, artistName = artist),
        PlaylistEntry(playlistId = -3, tabId = id, nextEntryId = null, prevEntryId = null, dateAdded = 0, transpose = 0),
    )

    @Test
    fun playSortsUseCountsAndRecencyIndependently() {
        val songs = listOf(song("a"), song("b"), song("c"))
        assertEquals(listOf("b", "c", "a"), sortSongs(songs, SortBy.MostPlayed, playCounts = mapOf("b" to 3, "c" to 1)).map { it.tab.tabId })
        assertEquals(listOf("c", "b", "a"), sortSongs(songs, SortBy.LastPlayed, lastPlayed = mapOf("b" to 1, "c" to 2)).map { it.tab.tabId })
        assertEquals(listOf("a", "b", "c"), sortSongs(songs, SortBy.NotPlayedRecently, lastPlayed = mapOf("b" to 1, "c" to 2)).map { it.tab.tabId })
    }

    @Test
    fun allSelectedTagsMustMatch() {
        val songs = listOf(song("rock"), song("easy"), song("both"))
        val data = mapOf(
            "rock" to TabLocalData("rock", tags = "rock"),
            "easy" to TabLocalData("easy", tags = "easy"),
            "both" to TabLocalData("both", tags = "rock, easy"),
        )
        assertEquals(listOf("both"), displaySongs(songs, data, setOf("rock", "easy"), SortBy.Name, emptyMap(), emptyMap()).songs.map { it.tab.tabId })
        assertEquals(listOf("easy", "rock"), displaySongs(songs, data, emptySet(), SortBy.Name, emptyMap(), emptyMap()).tags.map { it })
    }

    @Test
    fun randomPrefersSongsNotPlayedTonightAndUsesOnlyFilteredSongs() {
        val songs = listOf(song("old"), song("new"))
        val recent = mapOf("new" to 5_000L, "old" to 1_000L)
        assertEquals("old", pickRandomSong(songs, recent, RECENTLY_PLAYED_MS + 2_000L, Random(1))?.tab?.tabId)
        assertEquals("new", pickRandomSong(listOf(songs[1]), recent, RECENTLY_PLAYED_MS + 2_000L)?.tab?.tabId)
        assertNull(pickRandomSong(emptyList(), recent, RECENTLY_PLAYED_MS + 2_000L))
    }
}
