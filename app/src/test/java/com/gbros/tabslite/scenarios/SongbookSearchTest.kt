package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.testing.FakeTabsBackend
import com.gbros.tabslite.testing.TestApp
import com.gbros.tabslite.testing.songbookSearch
import com.gbros.tabslite.utilities.SongSearchHit
import com.gbros.tabslite.utilities.SongSource
import com.gbros.tabslite.utilities.SongbookSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Merged public-source searches keep their source results across retries, not across pages. */
@RunWith(RobolectricTestRunner::class)
class SongbookSearchTest {
    @get:Rule val app = TestApp(Edition.FOSS)

    @Test
    fun completedSongbookResultsSurviveARemoteTimeoutAndAreNotRepeated() = app.scenario {
        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "dylan/blowin")
        var songbookRequests = 0
        songbookSearch = { source, _ ->
            if (source == SongSource.PLNY_ZPEVNIK) songbookRequests++
            if (source == SongSource.PLNY_ZPEVNIK) listOf(SongSearchHit(page, "Blowin in the Wind", "Bob Dylan")) else emptyList()
        }
        backend.failure = FakeTabsBackend.Failure.Timeout

        val search = newSearch("Blowin")
        assertEquals(listOf(page.tabId), search.state.shown().results.map { it.song.tabId })
        assertEquals(1, songbookRequests)

        backend.failure = null
        search.tapTryAgain()
        search.state.shown()
        search.scrollToEnd()
        assertEquals(1, songbookRequests)
        assertTrue(search.state.shown().allResultsLoaded)
    }

    @Test
    fun aRemoteResponseWithoutResultsDoesNotRepeatSongbookRows() = app.scenario {
        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "dylan/blowin")
        songbookSearch = { _, _ -> listOf(SongSearchHit(page, "Blowin in the Wind", "Bob Dylan")) }

        val search = newSearch("Blowin")
        assertEquals(listOf(page.tabId), search.state.shown().results.map { it.song.tabId })
        search.scrollToEnd()
        assertTrue(search.state.shown().allResultsLoaded)
        assertEquals(1, search.state.shown().results.size)
    }
}
