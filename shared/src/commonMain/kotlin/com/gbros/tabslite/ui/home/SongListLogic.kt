package com.gbros.tabslite.ui.home

import com.gbros.tabslite.data.playlist.PlaylistEntry
import com.gbros.tabslite.data.playlist.PlaylistTab
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.ui.common.SortBy
import com.gbros.tabslite.utilities.hasAllTags
import kotlin.random.Random

const val RECENTLY_PLAYED_MS = 12 * 60 * 60 * 1000L

/** A song played tonight, with a unique placeholder entry for its list item. */
data class PlayedSong(val tab: Tab, val lastPlayed: Long) {
    fun playlistTab() = PlaylistTab(tab, PlaylistEntry(entryId = 0, playlistId = 0, tabId = tab.tabId, nextEntryId = null, prevEntryId = null, dateAdded = lastPlayed, transpose = 0))
}

data class SongListDisplay(
    val songs: List<PlaylistTab>,
    val lastPlayed: Map<String, Long>,
    val playCounts: Map<String, Int>,
    val tags: List<String>,
)

fun sortSongs(songs: List<PlaylistTab>, sortBy: SortBy, lastPlayed: Map<String, Long> = emptyMap(), playCounts: Map<String, Int> = emptyMap()): List<PlaylistTab> = when (sortBy) {
    SortBy.Name -> songs.sortedBy { it.tab.songName }
    SortBy.Popularity -> songs.sortedByDescending { it.tab.votes }
    SortBy.ArtistName -> songs.sortedBy { it.tab.artistName }
    SortBy.DateAdded -> songs.sortedByDescending { it.entry.dateAdded }
    SortBy.LastPlayed -> songs.sortedByDescending { lastPlayed[it.tab.tabId] ?: 0L }
    SortBy.NotPlayedRecently -> songs.sortedBy { lastPlayed[it.tab.tabId] ?: 0L }
    SortBy.MostPlayed -> songs.sortedByDescending { playCounts[it.tab.tabId] ?: 0 }
}

fun displaySongs(songs: List<PlaylistTab>, localData: Map<String, TabLocalData>, selectedTags: Set<String>, sortBy: SortBy, lastPlayed: Map<String, Long>, playCounts: Map<String, Int>): SongListDisplay = SongListDisplay(
    songs = sortSongs(songs.filter { hasAllTags(localData[it.tab.tabId]?.tags.orEmpty(), selectedTags) }, sortBy, lastPlayed, playCounts),
    lastPlayed = lastPlayed,
    playCounts = playCounts,
    tags = com.gbros.tabslite.utilities.allTags(localData.values.map { it.tags }),
)

/** Prefer an unplayed or not recently played song; fall back once all have been played. */
fun pickRandomSong(songs: List<PlaylistTab>, lastPlayed: Map<String, Long>, now: Long, random: Random = Random.Default): PlaylistTab? {
    val notRecent = songs.filter { now - (lastPlayed[it.tab.tabId] ?: 0L) >= RECENTLY_PLAYED_MS }
    return notRecent.ifEmpty { songs }.randomOrNull(random)
}
