package com.gbros.tabslite.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import com.gbros.tabslite.utilities.tagKey
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.playlist.PlaylistEntry
import com.gbros.tabslite.data.playlist.PlaylistTab
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.ui.common.CenteredListWidth
import com.gbros.tabslite.ui.common.InfoCard
import com.gbros.tabslite.ui.common.SongListItem
import com.gbros.tabslite.ui.common.SongSelection
import com.gbros.tabslite.ui.theme.AppTheme

/**
 * A page of songs on the home screen (Favorites or Popular)
 */
@Composable
fun SongListView(
    modifier: Modifier = Modifier,
    songs: List<PlaylistTab>,
    onNavigateToTab: (tabId: String) -> Unit,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(4.dp),
    emptyListText: String = stringResource(id = R.string.message_empty_list),
    /**
     * The playlist entries of the songs picked to add to a playlist (see [SongSelection])
     */
    selectedEntryIds: Set<Int> = emptySet(),
    /**
     * Pick or unpick a song, or null if songs can't be picked from this list. A long press picks a
     * song; while any are picked, a tap picks or unpicks instead of opening the song.
     */
    onToggleSelected: ((entryId: Int) -> Unit)? = null,
    /**
     * Whether the songs haven't been read yet, so nothing is shown rather than [emptyListText]
     */
    isLoading: Boolean = false,
    playCounts: Map<String, Int> = emptyMap(),
    lastPlayed: Map<String, Long> = emptyMap(),
    tags: List<String> = emptyList(),
    selectedTags: Set<String> = emptySet(),
    onToggleTag: (String) -> Unit = {},
){
    Column {
        val chips = selectedTags.map { key -> tags.firstOrNull { tagKey(it) == key } ?: key } + tags.filter { tagKey(it) !in selectedTags }
        if (chips.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                for (tag in chips) {
                    FilterChip(selected = tagKey(tag) in selectedTags, onClick = { onToggleTag(tagKey(tag)) }, label = { Text("#$tag") })
                }
            }
        }
        if (isLoading) {
            // shows nothing until the songs are read, which is quick, so a spinner would only flash
        } else if (songs.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(all = 16.dp)
            ) {
                InfoCard(text = emptyListText)
            }
        } else {
            CenteredListWidth { padding ->
                Box {
                    LazyColumn(
                        verticalArrangement = verticalArrangement,
                        contentPadding = padding,
                        modifier = modifier
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(height = 6.dp))
                            Spacer(modifier = Modifier.windowInsetsPadding(WindowInsets(
                                top = WindowInsets.safeDrawing.getTop(LocalDensity.current),
                            )))
                        }
                        // Tonight rows have no saved playlist entry.
                        items(songs, key = { if (it.entry.entryId == 0) it.tab.tabId else it.entry.entryId }) { song ->
                            val open = { onNavigateToTab(song.tab.tabId) }
                            SongListItem(
                                modifier = if (onToggleSelected == null) {
                                    Modifier.clickable(onClick = open)
                                } else {
                                    Modifier.combinedClickable(
                                        onClick = { if (selectedEntryIds.isEmpty()) open() else onToggleSelected(song.entry.entryId) },
                                        onLongClick = { onToggleSelected(song.entry.entryId) },
                                    )
                                },
                                song = song.tab,
                                playCount = playCounts[song.tab.tabId],
                                selected = song.entry.entryId in selectedEntryIds,
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(height = 24.dp))
                            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.safeContent))
                        }
                    }
                    SmallFloatingActionButton(
                        onClick = { pickRandomSong(songs, lastPlayed, System.currentTimeMillis())?.let { onNavigateToTab(it.tab.tabId) } },
                        modifier = Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.safeContent).padding(8.dp),
                    ) { Icon(Icons.Default.Shuffle, contentDescription = stringResource(R.string.action_random_song)) }
                }
            }
        }
    }
}

@Composable @Preview
private fun SongListViewPreview(){
    val tab = Tab(tabId = "1", songId = "0", songName = "Long Time Ago", songGenre = "rock", artistName = "CoolGuyz", artistId = "1", versionsCount = 5, type = "Chords", version = 1, votes = 4, rating = 3.6, date = 1234, tonalityName = "C", difficulty = "expert", capo = 2, contributorUserName = "Joe Blow")
    val songs = List(2) { i -> PlaylistTab(tab, PlaylistEntry(entryId = i, playlistId = 1, tabId = tab.tabId, nextEntryId = null, prevEntryId = null, dateAdded = 1234, transpose = 0)) }

    AppTheme {
        SongListView(songs = songs, onNavigateToTab = {})
    }
}
