package com.gbros.tabslite.data

import com.gbros.tabslite.utilities.DownloadedSong
import com.gbros.tabslite.utilities.NotFoundException
import com.gbros.tabslite.utilities.SongPageException
import com.gbros.tabslite.utilities.SongSearchHit
import com.gbros.tabslite.utilities.SongSource
import com.gbros.tabslite.utilities.SongbookSong
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SongbookClientTest {
    private val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "artist/song")

    @Test
    fun unsupportedSearchDoesNotHideOtherSources() = runTest {
        val client = SongbookClient(searchSource = { source, _ ->
            when (source) {
                SongSource.KYTARISTKA -> throw SongPageException("Unsupported")
                SongSource.PLNY_ZPEVNIK -> listOf(SongSearchHit(page, "Song", "Artist"))
                else -> emptyList()
            }
        })

        val result = client.search("song").single()
        assertEquals("plnyzpevnik:artist:song", result.tabId)
        assertEquals(result.tabId, result.songId)
        assertEquals("Song", result.songName)
        assertEquals("Artist", result.artistName)
        assertEquals(page.pageUrl, result.versionDescription)
    }

    @Test
    fun downloadingEveryPageVersionUsesStableIdsGroupingAndMetadata() = runTest {
        val versions = listOf(
            DownloadedSong(page, 2, "Song", "Artist", "first", key = "C", capo = 2, tempo = "4/4 120"),
            DownloadedSong(page.copy(version = 1), 2, "Song", "Artist", "second", key = "D", tempo = "100"),
        )
        val client = SongbookClient(downloadPage = { versions })

        val first = client.download(page.tabId)
        val second = client.download(page.tabId)
        assertEquals(first, second)
        assertEquals(listOf("plnyzpevnik:artist:song", "plnyzpevnik:artist:song@1"), first.tabs.map { it.tabId })
        assertEquals(listOf(page.tabId), first.tabs.map { it.songId }.distinct())
        assertEquals(listOf(1, 2), first.tabs.map { it.version })
        assertEquals(listOf("first", "second"), first.tabs.map { it.content })
        assertEquals(listOf("4/4 120", "100"), first.localData.map { it.tempo })
        assertEquals(listOf("C", "D"), first.tabs.map { it.tonalityName })
        assertEquals(2, first.tabs[0].capo)
        assertTrue(first.tabs.all { it.versionDescription == page.pageUrl })
    }

    @Test
    fun aPageMissingTheRequestedVersionIsNotFound() = runTest {
        val client = SongbookClient(downloadPage = {
            listOf(DownloadedSong(page, 1, "Song", "Artist", "content"))
        })

        assertFailsWith<NotFoundException> { client.download(page.copy(version = 2).tabId) }
    }

    @Test
    fun anEmptyPageIsNotFoundRatherThanReturningAnEmptySuccess() = runTest {
        val client = SongbookClient(downloadPage = { emptyList() })
        assertFailsWith<NotFoundException> { client.download(page.tabId) }
    }
}
