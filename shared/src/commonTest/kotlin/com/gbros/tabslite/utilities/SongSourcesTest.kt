package com.gbros.tabslite.utilities

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SongSourcesTest {
    @Test
    fun persistedIdsKeepTheirPrefixesPathsVersionsAndPageUrls() {
        val ids = mapOf(
            "plnyzpevnik:kabat:colorado" to "https://plnyzpevnik.cz/zpevnik/kabat/colorado",
            "velkyzpevnik:kabat:colorado?foo=bar" to "https://www.velkyzpevnik.cz/kabat/colorado?foo=bar",
            "kytaristka:kabat:colorado" to "https://kytaristka.cz/zpevnik/kabat/colorado",
            "supermusic:123" to "https://www.supermusic.cz/piesen.php?idpiesne=123",
            "zpevnikwz:456" to "https://www.zpevnik.wz.cz/index.php?id=456",
        )
        ids.forEach { (id, pageUrl) ->
            val song = requireNotNull(SongSources.sourceOf(id))
            assertEquals(0, song.version)
            assertEquals(id, song.tabId)
            assertEquals(song.copy(version = 2), SongSources.sourceOf("$id@2"))
            assertEquals("$id@2", song.copy(version = 2).tabId)
            assertEquals(pageUrl, SongSources.pageUrl("$id@2"))
        }
        assertNull(SongSources.sourceOf("7567-12345"))
        assertNull(SongSources.pageUrl("7567-12345"))
        assertNull(SongSources.sourceOf("plnyzpevnik:"))
        assertNull(SongSources.sourceOf("plnyzpevnik:kabat:colorado@99999999999"))
    }

    @Test
    fun htmlTextDropsTagsAndDecodesEntities() {
        assertEquals("Fešáci & \"Blowin'\" <ok> A\u00A0B", SongbookPages.htmlText("<b>Fe&#353;&#225;ci</b> &amp; &quot;Blowin&apos;&quot; &lt;ok&gt; A&nbsp;B"))
        assertEquals("ěx&unknown;", SongbookPages.htmlText("&#283;&#x78;&unknown;"))
        assertEquals("𝄞 &#1114112;", SongbookPages.htmlText("&#x1D11E; &#1114112;"))
    }

    @Test
    fun javascriptLiteralsUnescapeUnicodeAndEscapes() {
        assertEquals("a\nb\tA;\\\"", SongbookPages.unescapeJavaScript("a\\nb\\t\\u0041\\x3b\\\\\\\""))
        assertEquals("\\", SongbookPages.unescapeJavaScript("\\"))
    }

    @Test
    fun quotedLiteralsIncludeQuotesAndKeepEscapedQuotesInside() {
        val text = "self.__next_f.push([1,\"first \\\"quoted\\\"\") self.__next_f.push([1,\"second\") self.__next_f.push([1,ignored)"
        assertEquals(listOf("\"first \\\"quoted\\\"\"", "\"second\""), SongbookPages.quotedLiteralsAfter(text, "self.__next_f.push([1,"))
    }

    @Test
    fun schemaRecordingIsPreferredOverBreadcrumbs() {
        val html = """
            <script type="application/ld+json">[{"@type":"BreadcrumbList","itemListElement":[{"position":1,"name":"Home"},{"position":2,"name":"Artists"},{"position":3,"name":"Artist"},{"position":4,"name":"Song"}]},{"@type":"MusicRecording","name":"Real Song","byArtist":{"name":"Real Artist"}}]</script>
        """
        assertEquals("Real Song" to "Real Artist", SongbookPages.musicRecording(html.trimIndent()))
    }

    @Test
    fun breadcrumbsGiveSongAndArtistWhenRecordingIsMissing() {
        val html = """<script type="application/ld+json">{"@type":"BreadcrumbList","itemListElement":[{"position":1,"name":"Home"},{"position":2,"name":"Artists"},{"position":3,"name":"Artist"},{"position":4,"name":"Song"}]}</script>"""
        assertEquals("Song" to "Artist", SongbookPages.musicRecording(html))
        assertNull(SongbookPages.musicRecording("<html>none</html>"))
    }

    @Test
    fun flightRowsRespectUtf8LengthsAndLineRows() {
        val payload = "1:plain row\n2:T3,ěx3:next row\n"
        assertEquals(mapOf("1" to "plain row", "2" to "ěx", "3" to "next row"), SongbookPages.parseFlightRows(payload))
    }

    @Test
    fun variantsAreFoundNestedInPagePayload() {
        val json = Json.parseToJsonElement("""{"outer":[{"variants":[{"order":1,"chordpro":"one"},{"order":2,"chordpro":"two"}]}]}""")
        assertEquals(listOf(JsonPrimitive("one"), JsonPrimitive("two")), SongbookPages.findVariants(json)?.map { it["chordpro"] })
    }

    @Test
    fun unknownArtistCategoryIsRemovedFromZpevnikResult() {
        assertEquals("Ostatní", SongbookPages.zpevnikWzArtist(" - Ostatní "))
        assertEquals("Artist", SongbookPages.zpevnikWzArtist(" Artist "))
    }

    @Test
    fun plnyZpevnikKeepsEachVersionInOrderWithItsOwnContentAndMetadata() {
        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "artist/song")
        val first = "{title: Song}\n{artist: Artist}\n{key: G}\n{capo: 2}\n{tempo: 120}\n[G]Pěj"
        val last = "{title: Song}\n{artist: Artist}\n{key: Am}\n[Am]Last"
        val payload = """0:{"other":[{"variants":[{"order":8,"chordpro":${JsonPrimitive(last)}},{"order":1,"chordpro":"${'$'}2"},{"order":8,"chordpro":${JsonPrimitive(last)}}]}]}""" +
            "\n2:T${first.encodeToByteArray().size.toString(16)},$first"
        val versions = SongbookPages.versions(page, flightPage(payload))
        assertEquals(listOf("plnyzpevnik:artist:song", "plnyzpevnik:artist:song@1", "plnyzpevnik:artist:song@2"), versions.map { it.song.tabId })
        assertEquals(
            listOf(
                DownloadedSong(page, 3, "Song", "Artist", "[tab]{ch:G}Pěj[/tab]", "G", 2, "120 BPM"),
                DownloadedSong(page.copy(version = 1), 3, "Song", "Artist", "[tab]{ch:Am}Last[/tab]", "Am"),
                DownloadedSong(page.copy(version = 2), 3, "Song", "Artist", "[tab]{ch:Am}Last[/tab]", "Am"),
            ),
            versions,
        )
    }

    @Test
    fun aMissingVersionReferenceDoesNotGiveTheNextVersionItsId() {
        val page = SongbookSong(SongSource.PLNY_ZPEVNIK, "artist/song")
        val payload = """0:{"variants":[{"order":1,"chordpro":"${'$'}2"},{"order":2,"chordpro":"[G]Different lyrics"}]}"""
        assertFailsWith<SongPageException> { SongbookPages.versions(page, flightPage(payload)) }
    }

    @Test
    fun kytaristkaUsesTheEmbeddedChordProAndSchemaMetadata() {
        val page = SongbookSong(SongSource.KYTARISTKA, "artist/song")
        val html = """
            <script type="application/ld+json">{"@type":"MusicRecording","name":"Song","byArtist":{"name":"Artist"}}</script>
            <script>({chordpro:"{title: Old title}\n{key: Am}\n[Am]A \u010desky"})</script>
        """
        assertEquals(listOf(DownloadedSong(page, 1, "Song", "Artist", "[tab]{ch:Am}A česky[/tab]", "Am")), SongbookPages.versions(page, html))
    }

    @Test
    fun htmlSongPagesKeepTheChordsWithTheirLyrics() {
        val velkyZpevnik = SongbookSong(SongSource.VELKY_ZPEVNIK, "artist/song")
        val superMusic = SongbookSong(SongSource.SUPERMUSIC, "123")
        val zpevnikWz = SongbookSong(SongSource.ZPEVNIK_WZ, "456")
        assertEquals(
            listOf(DownloadedSong(velkyZpevnik, 1, "Song", "Artist", "[tab]{ch:C}Hello th{ch:G}ere world[/tab]", "C")),
            SongbookPages.versions(velkyZpevnik, """
                <h1>Song</h1><a title="Detail interpreta">Artist</a><a href="?tune=C&amp;do=print">Print</a>
                <pre id="chordbox"><span class="chord">C</span>       <span class="chord">G</span>
                Hello there world</pre>
            """.trimIndent()),
        )
        assertEquals(
            listOf(DownloadedSong(superMusic, 1, "Song", "Artist", "[tab]{ch:Am}First[/tab]\n[tab]{ch:G}Second[/tab]")),
            SongbookPages.versions(superMusic, """
                <script type="application/ld+json">{"@type":"MusicRecording","name":"Song","byArtist":{"name":"Artist"}}</script>
                <div class="chord-text" id="chordText"><sup><a class="chord">Am</a></sup>First<br/><sup><a class="chord">G</a></sup>Second</div>
            """.trimIndent()),
        )
        assertEquals(
            listOf(DownloadedSong(zpevnikWz, 1, "Song", "Ostatní", "[tab]{ch:C}Hello th{ch:G}ere world[/tab]")),
            SongbookPages.versions(zpevnikWz, """
                <h1>Song (<a href="?id_a=5">- Ostatní</a>)</h1><div class="song">C       G<br />Hello there world</div>
            """.trimIndent()),
        )
    }

    @Test
    fun publicSearchResultsUseStoredPageIdsAndExcludeNonSongs() {
        val plnyZpevnik = SongSource.PLNY_ZPEVNIK
        val velkyZpevnik = SongSource.VELKY_ZPEVNIK
        val superMusic = SongSource.SUPERMUSIC
        val zpevnikWz = SongSource.ZPEVNIK_WZ
        val song = """{"type":"song","artistSlug":"artist","songSlug":"song","title":"Song","artist":"Artist"}"""
        val artist = """{"type":"artist","artistSlug":"artist","title":"Artist"}"""
        assertEquals(
            List(20) { SongSearchHit(SongbookSong(plnyZpevnik, "artist/song"), "Song", "Artist") },
            SongbookPages.searchResults(plnyZpevnik, """{"results":[$artist,${List(21) { song }.joinToString(",")}]}"""),
        )
        assertEquals(
            listOf(SongSearchHit(SongbookSong(velkyZpevnik, "artist/song"), "Song", "Artist")),
            SongbookPages.searchResults(velkyZpevnik, """[{"type":"song","url":"/artist/song/","name":"Song","interpret":"Artist"}]"""),
        )
        assertEquals(
            listOf(SongSearchHit(SongbookSong(superMusic, "123"), "Song", "Artist")),
            SongbookPages.searchResults(superMusic, """
                <div class="result-item"><a href="piesen.php?id=122">Lyrics</a><span class="result-artist"><a href="">Artist</a></span><span class="result-song-type">text</span></div>
                <div class="result-item"><a href="piesen.php?id=123"><b>Song</b></a><span class="result-artist"><a href="">Artist</a></span><span class="result-song-type">akordy</span></div>
            """.trimIndent()),
        )
        assertEquals(
            listOf(SongSearchHit(SongbookSong(zpevnikWz, "456"), "Song", "Ostatní")),
            SongbookPages.searchResults(zpevnikWz, """<li><a href="?id=456">Song</a> (<a href="?id=2">- Ostatní</a>)</li>"""),
        )
    }

    @Test
    fun successfulEmptySearchIsNotAnUnreadableResponse() {
        assertEquals(emptyList(), SongbookPages.searchResults(SongSource.PLNY_ZPEVNIK, """{"results":[]}"""))
        assertEquals(emptyList(), SongbookPages.searchResults(SongSource.VELKY_ZPEVNIK, "[]"))
        assertEquals(emptyList(), SongbookPages.searchResults(SongSource.SUPERMUSIC, """<input name="hladane">"""))
        assertEquals(emptyList(), SongbookPages.searchResults(SongSource.ZPEVNIK_WZ, """<input name="nazev">"""))
        for (source in SongSource.entries) {
            assertFailsWith<SongPageException> { SongbookPages.searchResults(source, "<html>Unexpected response</html>") }
            assertFailsWith<SongPageException> { SongbookPages.versions(SongbookSong(source, "song"), "<html>Unexpected response</html>") }
        }
    }

    private fun flightPage(payload: String): String = "<script>self.__next_f.push([1,${JsonPrimitive(payload)}])</script>"
}
