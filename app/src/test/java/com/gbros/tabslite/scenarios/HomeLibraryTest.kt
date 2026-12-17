package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.data.PlayHistory
import com.gbros.tabslite.data.playlist.Playlist
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.testing.TestApp
import com.gbros.tabslite.ui.common.SortBy
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeLibraryTest {
    @get:Rule val app = TestApp(Edition.FOSS)

    @Test
    fun tonightUsesRecentPlaysAndSavesThemInPlayOrder() = app.scenario {
        val tabs = listOf("Alpha", "Beta", "Gamma").map { backend.addTab(it) }
        tabs.forEach { storeDownloaded(it) }
        TestScope(dispatcher).launch {
            dataAccess.insert(Playlist(playlistId = Playlist.LOCAL_FILES_PLAYLIST_ID, userCreated = false, title = "Local Files", dateCreated = 0, dateModified = 0, description = ""))
            tabs.forEach { dataAccess.appendToPlaylist(Playlist.LOCAL_FILES_PLAYLIST_ID, it.tabId, 0) }
            val local = database.localDataAccess()
            local.insert(PlayHistory(tabId = tabs[0].tabId, playedAt = nowMs - 13L * 60 * 60 * 1000))
            local.insert(PlayHistory(tabId = tabs[0].tabId, playedAt = nowMs - 3L * 60 * 60 * 1000))
            local.insert(PlayHistory(tabId = tabs[1].tabId, playedAt = nowMs - 2L * 60 * 60 * 1000))
            local.insert(PlayHistory(tabId = tabs[2].tabId, playedAt = nowMs - 1L * 60 * 60 * 1000))
        }
        settle()
        val home = newHome()
        assertEquals(listOf("Gamma", "Beta", "Alpha"), home.state.shown().tonight.songs.map { it.tab.songName })

        home.saveTonight("Saturday night")
        settle()
        val playlist = TestScope(dispatcher).async { dataAccess.getPlaylists().single { it.title == "Saturday night" } }.also { settle() }.getCompleted()
        val entries = TestScope(dispatcher).async { dataAccess.getOrderedEntriesInPlaylist(playlist.playlistId) }.also { settle() }.getCompleted()
        assertEquals(tabs.map { it.tabId }, entries.map { it.tabId })
        assertEquals(listOf(0, 0, 0), entries.map { it.transpose })
    }

    @Test
    fun localFilesPersistSortAndFilterThroughLocalMetadata() = app.scenario {
        val rock = backend.addTab("Rock song")
        val easy = backend.addTab("Easy song")
        val both = backend.addTab("Both")
        listOf(rock, easy, both).forEach { storeDownloaded(it) }
        TestScope(dispatcher).launch {
            dataAccess.insert(Playlist(playlistId = Playlist.LOCAL_FILES_PLAYLIST_ID, userCreated = false, title = "Local Files", dateCreated = 0, dateModified = 0, description = ""))
            listOf(rock, easy, both).forEach { dataAccess.appendToPlaylist(Playlist.LOCAL_FILES_PLAYLIST_ID, it.tabId, 0) }
            database.localDataAccess().upsertAll(listOf(TabLocalData(rock.tabId, tags = "rock"), TabLocalData(easy.tabId, tags = "easy"), TabLocalData(both.tabId, tags = "rock, easy")))
        }
        settle()
        val home = newHome()
        home.sortLocalFiles(SortBy.ArtistName)
        settle()
        assertEquals(SortBy.ArtistName, home.state.shown().localFiles.sortBy)
        home.toggleTag("rock")
        home.toggleTag("easy")
        settle()
        assertEquals(listOf("Both"), home.state.shown().localFiles.songs.map { it.tab.songName })
    }

    @Test
    fun oneOpeningCountsOnceAfterThirtySecondsOrAutoscroll() = app.scenario {
        val tab = backend.addTab("Played")
        val screen = newTabScreen(tab.tabId)
        settle()
        assertEquals(0, TestScope(dispatcher).async { database.localDataAccess().observePlayCounts().first().size }.also { settle() }.getCompleted())
        dispatcher.scheduler.advanceTimeBy(30_000L)
        TestScope(dispatcher).runCurrent()
        assertEquals(1, TestScope(dispatcher).async { database.localDataAccess().observePlayCounts().first().single().playCount }.also { settle() }.getCompleted())
        screen.tapAutoscroll()
        settle()
        assertEquals(1, TestScope(dispatcher).async { database.localDataAccess().observePlayCounts().first().single().playCount }.also { settle() }.getCompleted())
    }

    @Test
    fun autoscrollCountsAnOpeningImmediatelyOnlyOnce() = app.scenario {
        val tab = backend.addTab("Played")
        val screen = newTabScreen(tab.tabId)
        screen.tapAutoscroll()
        settle()
        screen.tapAutoscroll()
        screen.tapAutoscroll()
        settle()
        assertEquals(1, TestScope(dispatcher).async { database.localDataAccess().observePlayCounts().first().single().playCount }.also { settle() }.getCompleted())
    }
}
