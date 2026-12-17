package com.gbros.tabslite.utilities

import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalSongSearchTest {
    private fun song(id: String, name: String, artist: String = "Artist", content: String = "", songId: String = id) =
        Tab(tabId = id, songId = songId, songName = name, artistName = artist, content = content)

    private fun index(vararg songs: Tab) = LocalSongSearchIndex(songs.toList())

    @Test
    fun searchIgnoresCaseDiacriticsAndChordMarkup() {
        val songs = index(song("1", "Píseň", artist = "Fešáci", content = "[tab]Při{ch:Am}šel déšť\n{ch:C}dál[/tab]"))
        val result = songs.search("PRISEL").single()
        assertEquals("1", result.tab.tabId)
        assertEquals("Přišel déšť", result.snippet?.text)
        assertEquals("Píseň", songs.search("fesaci").single().tab.songName)
        assertTrue(songs.search("am").isEmpty())
    }

    @Test
    fun songNameOutranksArtistWhichOutranksLyrics() {
        val results = index(
            song("lyrics", "Other", content = "{ch:Am}Slow train rolling\n"),
            song("artist", "Other", artist = "Slow Train"),
            song("name", "Slow Train"),
        ).search("slow train")
        assertEquals(listOf("name", "artist", "lyrics"), results.map { it.tab.tabId })
        assertNull(results.first().snippet)
    }

    @Test
    fun artistAndTitleTogetherMatchAsAnArtistResult() {
        val result = index(song("1", "Slow", artist = "Train"), song("2", "Other", content = "Slow train"))
            .search("slow train")
        assertEquals(listOf("1", "2"), result.map { it.tab.tabId })
        assertNull(result.first().snippet)
    }

    @Test
    fun wholePhraseOutranksPartialMatchesAndTiesKeepInputOrder() {
        val results = index(
            song("partial", "Train in the rain"),
            song("first", "Slow train"),
            song("second", "Slow train home"),
        ).search("slow train")
        assertEquals(listOf("first", "second", "partial"), results.map { it.tab.tabId })
    }

    @Test
    fun fuzzyMatchesUseLettersInOrderWithTheSameInitial() {
        val songs = index(song("1", "Today"), song("2", "Komendianti"))
        assertEquals("Today", songs.search("tday").single().tab.songName)
        assertTrue(songs.search("man").isEmpty())
    }

    @Test
    fun resultsAreCappedAndKeepOnlyTheBestVersionForEachSongId() {
        val versions = listOf(song("lyric", "Other", content = "Riding home", songId = "1"), song("title", "Home", songId = "1"))
        val others = (2..25).map { song("$it", "Home") }
        val results = LocalSongSearchIndex(versions + others).search("home").map { it.tab.tabId }
        assertEquals(listOf("title") + (2..20).map { "$it" }, results)
    }

    @Test
    fun emptyQueriesReturnNothingAndIdsCanBeFoundVerbatim() {
        val songs = index(song("abc-123", "Unrelated name"))
        assertTrue(songs.search("").isEmpty())
        assertTrue(songs.search(" #\"\" ").isEmpty())
        assertEquals("abc-123", songs.search("abc-123").single().tab.tabId)
    }

    @Test
    fun tagFiltersSelectNestedTagsAndAcceptQuotedOrUnquotedSpaces() {
        val data = listOf(
            TabLocalData("1", tags = "rock.balady, na tábor"),
            TabLocalData("2", tags = "rockabilly"),
            TabLocalData("3", tags = "Táborák"),
        )
        val songs = LocalSongSearchIndex(listOf(song("1", "One"), song("2", "Two"), song("3", "Three")), data.associateBy { it.tabId })
        assertEquals("One", songs.search("#rock").single().tab.songName)
        assertEquals("Three", songs.search("#taborak").single().tab.songName)
        assertEquals("One", songs.search("#rock.balady #na_tabor").single().tab.songName)
        assertEquals(data.first(), songs.search("#\"na tábor\"").single().localData)
    }

    @Test
    fun artistTitleAndLanguageFiltersCombineWithFreeText() {
        val songs = LocalSongSearchIndex(
            listOf(
                song("1", "Píseň o královně", artist = "Karel Kabát"),
                song("2", "Píseň o královně", artist = "Karel Kabát"),
                song("3", "Píseň o královně", artist = "Olympic"),
                song("4", "Píseň o královně", artist = "Karel Kabát"),
            ),
            listOf(TabLocalData("1", language = "cs"), TabLocalData("2", language = "en"), TabLocalData("3", language = "cs"))
                .associateBy { it.tabId },
        )
        assertEquals("1", songs.search("@\"karel kabat\" lang:CS =\"pisen o\" kralvne").single().tab.tabId)
        assertEquals("2", songs.search("=pisen lang:\"en\"").single().tab.tabId)
        assertEquals("3", songs.search("@oly lang:cs").single().tab.tabId)
        assertTrue(songs.search("@kabat lang:cs olympic").isEmpty())
        assertTrue(songs.search("lang:cs lang:en").isEmpty())
    }

    @Test
    fun snippetPrefersWholePhraseAndHighlightsOriginalPunctuationAndAccents() {
        val result = index(song("1", "Other", content = "Stop, but don't wait\n{ch:Am}Don't {ch:C}sto\u0301p now"))
            .search("dont stop").single()
        val snippet = assertNotNull(result.snippet)
        assertEquals("Don't sto\u0301p now", snippet.text)
        assertEquals(listOf("Don't", "sto\u0301p"), snippet.highlights.map { snippet.text.substring(it) })
    }

    @Test
    fun longSnippetStartsNearItsMatchWithAnEllipsis() {
        val result = index(song("1", "Other", content = "x".repeat(60) + " a matching line")).search("matching").single()
        val snippet = assertNotNull(result.snippet)
        assertEquals("…a matching line", snippet.text)
        assertEquals("matching", snippet.text.substring(snippet.highlights.single()))
    }

    @Test
    fun fuzzyOnlyLyricMatchDoesNotInventAHighlight() {
        val result = index(song("1", "Other", content = "Going home today")).search("tday").single()
        assertNull(result.snippet)
    }
}
