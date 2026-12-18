package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.LoadingState
import com.gbros.tabslite.data.tab.LOCAL_FILE_ACCESS_TYPE
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.data.tab.TabOrigin
import com.gbros.tabslite.testing.FakeTabsBackend
import com.gbros.tabslite.testing.TestApp
import com.gbros.tabslite.testing.songbookDownload
import com.gbros.tabslite.testing.songbookSearch
import com.gbros.tabslite.testing.storeDownloaded
import com.gbros.tabslite.testing.storedLocalData
import com.gbros.tabslite.testing.storedTabs
import com.gbros.tabslite.ui.common.Message
import com.gbros.tabslite.utilities.DownloadedSong
import com.gbros.tabslite.utilities.SongPageException
import com.gbros.tabslite.utilities.SongSearchHit
import com.gbros.tabslite.utilities.SongSource
import com.gbros.tabslite.utilities.SongbookSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LocalSearchTest {
    @get:Rule
    val app = TestApp(Edition.FOSS)

    private val local = Tab(
        tabId = "local-file",
        songId = "local-song",
        songName = "Blowin in the Wind",
        artistName = "bob dylan",
        type = "Chords",
        tabAccessType = LOCAL_FILE_ACCESS_TYPE,
        content = "[ch]G[/ch] Krásná slova",
    )

    @Test
    fun downloadedSuggestionsSearchLyricsTagsAndLanguageAndExposeMetadata() = app.scenario {
        storeDownloaded(local, TabLocalData(local.tabId, tags = "Rock.Ballad", language = "cz"))
        val searchBar = newSearch("nothing").searchBar

        searchBar.type("krasna")
        val lyric = searchBar.suggestions.shown().tabs.single()
        assertEquals("Krásná slova", lyric.snippet?.text)
        assertEquals("Rock.Ballad", lyric.localData?.tags)
        assertEquals("cz", lyric.localData?.language)

        searchBar.type("#rock lang:cz")
        assertEquals(listOf(local.tabId), searchBar.suggestions.shown().tabs.map { it.tab.tabId })
        searchBar.type("")
        assertTrue(searchBar.suggestions.shown().tabs.isEmpty())
    }

    @Test
    fun localLyricsAreMergedWithRemoteResultsAndEmptySearchesStayEmpty() = app.scenario {
        val remote = backend.addTab(songName = "Blowin' in the Wind", artistName = "Bob Dylan")
        storeDownloaded(local)

        val merged = newSearch("Blowin").state.shown().results.single()
        assertEquals(setOf(TabOrigin.LocalFile, TabOrigin.UltimateGuitar), merged.origins.toSet())

        val localOnly = newSearch("krasna").state.shown()
        assertEquals(listOf(local.tabId), localOnly.results.map { it.song.tabId })
        backend.failure = FakeTabsBackend.Failure.Offline
        val offline = newSearch("krasna").state.shown()
        assertEquals(listOf(local.tabId), offline.results.map { it.song.tabId })
        assertEquals(LoadingState.Error(Message.SearchNoInternet), offline.loadingState)
        backend.failure = null
        assertTrue(newSearch("no such song").state.shown().results.isEmpty())
        assertTrue(storedTabs(remote.songId).isNotEmpty())
    }

    @Test
    fun unsupportedSongbookSearchStillShowsOtherSourceHits() = app.scenario {
        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "dylan/blowin")
        songbookSearch = { source, _ ->
            when (source) {
                SongSource.KYTARISTKA -> throw SongPageException("Unsupported")
                SongSource.PLNY_ZPEVNIK -> listOf(SongSearchHit(page, "Blowin in the Wind", "Bob Dylan"))
                else -> emptyList()
            }
        }

        val result = newSearch("Blowin").state.shown().results.single()
        assertEquals(page.tabId, result.song.tabId)
        assertEquals(listOf(TabOrigin.Songbook(SongSource.PLNY_ZPEVNIK)), result.origins)
    }

    @Test
    fun openingASongbookVersionStoresEveryPageVersionWithStableIds() = app.scenario {
        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "dylan/blowin")
        songbookDownload = {
            listOf(
                DownloadedSong(page, 2, "Blowin in the Wind", "Bob Dylan", "first", tempo = "120"),
                DownloadedSong(page.copy(version = 1), 2, "Blowin in the Wind", "Bob Dylan", "second", tempo = "100"),
            )
        }
        storeDownloaded(local.copy(songName = "Blowin' in the Wind", artistName = "Bob Dylan"))

        newTabScreen(page.copy(version = 1).tabId).state.shown()
        val first = storedTabs(page.tabId)
        assertEquals(listOf(page.tabId, page.copy(version = 1).tabId), first.map { it.tabId }.sorted())
        assertEquals(listOf("100", "120"), listOf(page.tabId, page.copy(version = 1).tabId).map { checkNotNull(storedLocalData(it)).tempo }.sorted())
        storeDownloaded(first[0], TabLocalData(page.tabId, defaultTranspose = 2, tags = "keep", language = "cz"))

        val versions = newSongVersions(page.tabId).state.shown().versions
        assertEquals(local.tabId, versions.first().tabId)
        assertEquals(first.map { it.tabId }.toSet(), versions.drop(1).map { it.tabId }.toSet())
        assertEquals(2, storedLocalData(page.tabId)?.defaultTranspose)
        assertEquals("keep", storedLocalData(page.tabId)?.tags)
        assertEquals("cz", storedLocalData(page.tabId)?.language)

        newTabScreen(page.copy(version = 1).tabId).state.shown()
        assertEquals(first.sortedBy { it.tabId }, storedTabs(page.tabId).sortedBy { it.tabId })
    }

    @Test
    fun localFilesAppearInUltimateGuitarVersionListsBeforeVotes() = app.scenario {
        val low = backend.addTab(songName = "Blowin' in the Wind", artistName = "Bob Dylan", votes = 2)
        val high = backend.addTab(songName = "Blowin' in the Wind", artistName = "Bob Dylan", version = 2, votes = 20)
        storeDownloaded(local)

        val versions = newSongVersions(low.songId).state.shown().versions
        assertEquals(listOf(local.tabId, high.tabId, low.tabId), versions.map { it.tabId })
    }

    @Test
    fun missingSongsAndMissingSongbookVersionsHaveNoFakeRows() = app.scenario {
        assertTrue(newSongVersions("missing-song").state.shown().versions.isEmpty())

        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "dylan/blowin")
        songbookDownload = { listOf(DownloadedSong(page, 1, "Song", "Artist", "content")) }
        val state = newTabScreen(page.copy(version = 3).tabId).state.shown()
        assertTrue(state.loadingState is LoadingState.Error)
        assertTrue(storedTabs(page.tabId).isEmpty())
    }
}
