package com.gbros.tabslite.utilities

import com.gbros.tabslite.data.chord.Chord
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.stripChordMarkup
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

/** The `tabslite-song/1` song file format as specified in docs/formats/tabslite-song-1.md */
class LocalSongFileFormatTest {
    private fun parse(text: String) = parseLocalSongFile(text) ?: throw AssertionError("not a valid song file:\n$text")

    private fun song(vararg headerLines: String, body: String = "la la") =
        parse((listOf("song_name: Song", "artist_name: Artist") + headerLines).joinToString("\n") + "\n\n" + body)

    // File, Structure

    @Test
    fun specExampleReadsItsHeaderAndPutsTheChordsOverTheLyrics() {
        val song = parse(
            """
            song_name: Bones In The Ocean
            artist_name: The Longest Johns
            language: en
            capo: 1
            tempo: 3/4
            key: C
            favorite_key: *C@1, D

                   C         C           F            C
            1. Oh, I bid farewell to the port and the land
                     Am      Am             G               G
               And I paddle away from Brave England's white sands

            R: As the souls of the dead fill the space of my mind
            """.trimIndent()
        )

        assertEquals("Bones In The Ocean", song.songName)
        assertEquals("The Longest Johns", song.artistName)
        assertEquals("en", song.language)
        assertEquals(1, song.capo)
        assertEquals("3/4", song.tempo)
        assertEquals("C", song.key)
        assertEquals(listOf(FavoriteKey(0, capo = 1, best = true), FavoriteKey(2, capo = 0)), song.favorites)
        assertTrue(song.content.contains("{ch:Am}"))
        val lyrics = stripChordMarkup(song.content)
        assertTrue(lyrics.contains("1. Oh, I bid farewell to the port and the land"))
        assertTrue(lyrics.contains("And I paddle away from Brave England's white sands"))
        assertTrue(lyrics.contains("R: As the souls of the dead fill the space of my mind"))
        assertFalse(lyrics.contains("C         C"))
    }

    @Test
    fun oneBlankLineAfterTheHeaderIsDroppedAndFurtherOnesAreBody() {
        assertEquals("first", stripChordMarkup(song(body = "first").content))
        assertEquals("\nfirst", stripChordMarkup(song(body = "\nfirst").content))
    }

    @Test
    fun headerEndsAtTheFirstLineThatIsNoHeaderLine() {
        val song = parse("song_name: Song\nartist_name: Artist\nHello there\ntempo: 4/4")
        assertEquals("", song.tempo)
        assertEquals("Hello there\ntempo: 4/4", stripChordMarkup(song.content))
    }

    @Test
    fun sectionLabelDirectlyUnderTheHeaderIsReadAsAHeaderLine() {
        val song = parse("song_name: Song\nartist_name: Artist\nR: la la la\n\nverse")
        assertFalse(stripChordMarkup(song.content).contains("la la la"))
    }

    @Test
    fun headerNamesIgnoreCaseAndSpellingOfSeparatorsAndFavourite() {
        val song = parse("Song-Name: Song\nARTIST_name: Artist\nKey: C\nFavourite-Key: D\nVERSION-DESCRIPTION: by me")
        assertEquals("Song", song.songName)
        assertEquals("Artist", song.artistName)
        assertEquals(listOf(FavoriteKey(2, capo = 0)), song.favorites)
        assertEquals("by me", song.versionDescription)
    }

    @Test
    fun valuesAreTrimmedAndARepeatedNameKeepsTheLastLine() {
        val song = parse("  song_name :   First  \nartist_name:\tArtist \nsong_name: Second ")
        assertEquals("Second", song.songName)
        assertEquals("Artist", song.artistName)
    }

    @Test
    fun unknownAndReservedNamesAreIgnored() {
        val song = song("notes: a hand-written note", "format: tabslite-song/1", "mood: happy")
        assertEquals("Song", song.songName)
        assertEquals("la la", stripChordMarkup(song.content))
    }

    @Test
    fun anyLineEndingReadsTheSame() {
        val lf = parse("song_name: Song\nartist_name: Artist\ncapo: 2\n\nG\nla la\n")
        assertEquals(lf, parse("song_name: Song\r\nartist_name: Artist\r\ncapo: 2\r\n\r\nG\r\nla la\r\n"))
        assertEquals(lf, parse("song_name: Song\rartist_name: Artist\rcapo: 2\r\rG\rla la\r"))
    }

    // Validity

    @Test
    fun songNameAndArtistNameAreRequiredAndNonBlank() {
        assertNull(parseLocalSongFile("song_name: Song\n\nla la"))
        assertNull(parseLocalSongFile("artist_name: Artist\n\nla la"))
        assertNull(parseLocalSongFile("song_name: Song\nartist_name:   \n\nla la"))
        assertNull(parseLocalSongFile(""))
    }

    @Test
    fun aFileNotStartingWithAHeaderLineIsNoSong() {
        assertNull(parseLocalSongFile("Bones In The Ocean\nsong_name: Song\nartist_name: Artist\n\nla la"))
        assertNull(parseLocalSongFile("{title: Song}\n{artist: Artist}\n[C]la la"))
    }

    @Test
    fun unparsableOptionalValuesAreTreatedAsAbsent() {
        val song = song("capo: high", "autoscroll: fast", "language: de", "original_key: ???", "key: C")
        assertEquals(0, song.capo)
        assertNull(song.autoscroll)
        assertEquals("", song.language)
        assertNull(song.originalTranspose)
    }

    // Header fields

    @Test
    fun optionalFieldsDefaultWhenMissing() {
        val song = song()
        assertEquals(0, song.capo)
        assertEquals("E A D G B E", song.tuning)
        assertEquals("novice", song.difficulty)
        assertEquals("", song.songGenre)
        assertEquals("", song.versionDescription)
        assertEquals("", song.key)
        assertEquals("", song.language)
        assertEquals("", song.tempo)
        assertNull(song.originalTranspose)
        assertNull(song.autoscroll)
        assertEquals(emptyList<FavoriteKey>(), song.favorites)
        assertEquals(emptyList<RhythmReference>(), song.rhythms)
        assertEquals(emptyList<String>(), song.tags)
    }

    @Test
    fun displayOnlyFieldsAreReadAsWritten() {
        val song = song("tuning: D A D G A D", "difficulty: advanced", "song_genre: Folk", "version_description: zpevnik.cz")
        assertEquals("D A D G A D", song.tuning)
        assertEquals("advanced", song.difficulty)
        assertEquals("Folk", song.songGenre)
        assertEquals("zpevnik.cz", song.versionDescription)
    }

    @Test
    fun languageIsCzOrEnInAnyCase() {
        assertEquals("cz", song("language: CZ").language)
        assertEquals("en", song("language: En").language)
        assertEquals("", song("language: cs").language)
    }

    @Test
    fun tempoIsKeptAsWritten() {
        assertEquals("3/4 (~90 BPM)", song("tempo: 3/4 (~90 BPM)").tempo)
    }

    @Test
    fun autoscrollIsClampedToTheSliderRange() {
        assertEquals(0.42f, song("autoscroll: 0.42").autoscroll)
        assertEquals(1f, song("autoscroll: 1.5").autoscroll)
        assertEquals(0f, song("autoscroll: -0.2").autoscroll)
    }

    @Test
    fun rhythmListsLabelledOrBareIdsUnderEitherName() {
        assertEquals(
            listOf(RhythmReference("verse", "8"), RhythmReference("r", "4")),
            song("rhythm: verse: 8, r: 4").rhythms,
        )
        assertEquals(listOf(RhythmReference("", "3u")), song("rhythms: 3u").rhythms)
        assertEquals(listOf(RhythmReference("R: last", "2")), song("rhythm: R: last: 2").rhythms)
    }

    @Test
    fun tagsDropDuplicatesIgnoringCaseDiacriticsAndPunctuation() {
        assertEquals(listOf("Táborák", "rock.balady"), song("tags: Táborák, taborak, , rock.balady, TÁBORÁK!").tags)
        assertEquals(listOf("vánoční"), song("tag: vánoční").tags)
    }

    // Keys and transposition

    @Test
    fun originalKeyIsTheIntervalFromTheWrittenKeyLessTheCapo() {
        assertEquals(5, song("key: Am", "original_key: Dm").originalTranspose)
        assertEquals(0, song("key: C", "capo: 2", "original_key: D").originalTranspose)
        assertEquals(-1, song("key: C", "capo: 2", "original_key: C#").originalTranspose)
    }

    @Test
    fun keyIntervalsTakeTheShortWayRound() {
        assertEquals(-3, song("key: C", "original_key: A").originalTranspose)
        assertEquals(6, song("key: C", "original_key: F#").originalTranspose)
        assertEquals(-5, song("key: C", "original_key: G").originalTranspose)
    }

    @Test
    fun keyNamesAcceptCzechHFlatsAndAnySuffix() {
        assertEquals(1, song("key: H", "original_key: C").originalTranspose)
        assertEquals(1, song("key: Hmi", "original_key: Cmi").originalTranspose)
        assertEquals(-2, song("key: c", "original_key: Bb").originalTranspose)
    }

    @Test
    fun originalKeyNeedsTheWrittenKey() {
        assertNull(song("original_key: Dm").originalTranspose)
    }

    // Favourite list

    @Test
    fun favoriteKeysAreChordShapesWithOptionalCapoAndBestMarker() {
        assertEquals(
            listOf(FavoriteKey(2, capo = 1), FavoriteKey(2, capo = 2, best = true), FavoriteKey(4, capo = 0)),
            song("key: C", "favorite_key: D@1, *D@2, E").favorites,
        )
        assertEquals(listOf(FavoriteKey(0, capo = 5)), song("key: Am", "favorite_key: Am@5").favorites)
    }

    @Test
    fun favoriteTransposeCountsHalfStepsFromTheWrittenChords() {
        assertEquals(
            listOf(FavoriteKey(2, capo = 2), FavoriteKey(-3, capo = 0, best = true), FavoriteKey(0, capo = 0)),
            song("favorite_transpose: +2@2, *-3, 0").favorites,
        )
    }

    @Test
    fun favoriteEntriesThatDoNotParseAreSkippedOneByOne() {
        assertEquals(
            listOf(FavoriteKey(2, capo = 1), FavoriteKey(4, capo = 0)),
            song("key: C", "favorite_key: D@1, Xyz, @3, D@E, E").favorites,
        )
    }

    @Test
    fun favoriteChordNamesNeedTheWrittenKey() {
        assertEquals(emptyList<FavoriteKey>(), song("favorite_key: D@1, E").favorites)
    }

    @Test
    fun bothFavoriteFieldsAreConcatenatedFavoriteKeyFirst() {
        assertEquals(
            listOf(FavoriteKey(2, capo = 0), FavoriteKey(-1, capo = 3)),
            song("favorite_transpose: -1@3", "key: C", "favorite_key: D").favorites,
        )
    }

    // Write-back

    private val transposeChord: (String, Int, Boolean) -> String = { chord, steps, flats -> Chord.transposeChord(chord, steps, flats) }

    @Test
    fun favoritesAreWrittenAsChordShapesWhenTheFileHasAKeyAndReadBackTheSame() {
        val favorites = listOf(FavoriteKey(2, capo = 1), FavoriteKey(2, capo = 2, best = true), FavoriteKey(4, capo = 0))
        val value = favorites.joinToString(", ") { formatFavoriteEntry(it, "C", useFlats = false, transposeChord) }
        assertEquals("D@1, *D@2, E", value)

        val file = "song_name: Song\nartist_name: Artist\nkey: C\n\nla la"
        assertEquals(favorites, parse(withFavoriteHeader(file, "favorite_key" to value)).favorites)
    }

    @Test
    fun favoritesAreWrittenAsHalfStepsWithoutAKeyAndReadBackTheSame() {
        val favorites = listOf(FavoriteKey(2, capo = 2, best = true), FavoriteKey(-3, capo = 0), FavoriteKey(0, capo = 1))
        val value = favorites.joinToString(", ") { formatFavoriteEntry(it, "", useFlats = false, transposeChord) }
        assertEquals("*+2@2, -3, 0@1", value)

        val file = "song_name: Song\nartist_name: Artist\n\nla la"
        assertEquals(favorites, parse(withFavoriteHeader(file, "favorite_transpose" to value)).favorites)
    }

    @Test
    fun newHeaderLineIsAppendedToTheEndOfTheHeader() {
        assertEquals(
            "song_name: Song\nartist_name: Artist\nautoscroll: 0.42\n\nla la\n",
            withAutoscrollHeader("song_name: Song\nartist_name: Artist\n\nla la\n", 0.42f),
        )
    }

    @Test
    fun autoscrollIsWrittenWithTwoDecimalsAndADot() {
        val written = withAutoscrollHeader("song_name: Song\nartist_name: Artist\n\nla la", 0.5f)
        assertTrue(written.lines().contains("autoscroll: 0.50"))
        assertEquals(0.5f, parse(written).autoscroll)
    }

    @Test
    fun existingLineOfTheFieldInAnySpellingIsReplacedInPlaceAndDuplicatesRemoved() {
        val file = "song_name: Song\nFavourite-Key: D\nartist_name: Artist\nfavorite_transpose: +1\nkey: C\n\nla la"
        assertEquals(
            "song_name: Song\nfavorite_key: E\nartist_name: Artist\nkey: C\n\nla la",
            withFavoriteHeader(file, "favorite_key" to "E"),
        )
    }

    @Test
    fun tagsReplaceATagLineAndAreRemovedWhenThereAreNone() {
        val file = "song_name: Song\ntag: old\nartist_name: Artist\n\nla la"
        assertEquals("song_name: Song\ntags: a, b\nartist_name: Artist\n\nla la", withTagsHeader(file, listOf("a", "b")))
        assertEquals("song_name: Song\nartist_name: Artist\n\nla la", withTagsHeader(file, emptyList()))
    }

    @Test
    fun emptyFavoriteListRemovesTheLine() {
        assertEquals(
            "song_name: Song\nartist_name: Artist\n\nla la",
            withFavoriteHeader("song_name: Song\nfavorite_key: D\nartist_name: Artist\n\nla la", null),
        )
    }

    @Test
    fun writeBackLeavesBodyUnknownHeadersAndLineEndingsUntouched() {
        val body = "R: la la\r\nfoo: bar\r\n  G\r\nsing\r\n"
        assertEquals(
            "song_name: Song\r\nmood: happy\r\nartist_name: Artist\r\ntags: x\r\n\r\n$body",
            withTagsHeader("song_name: Song\r\nmood: happy\r\nartist_name: Artist\r\n\r\n$body", listOf("x")),
        )
    }

    @Test
    fun writeBackKeepsOldMacLineEndings() {
        assertEquals(
            "song_name: Song\rartist_name: Artist\rautoscroll: 0.50\r\rla la\r",
            withAutoscrollHeader("song_name: Song\rartist_name: Artist\r\rla la\r", 0.5f),
        )
    }

    @Test
    fun writingTheSameValueAgainChangesNothing() {
        val file = "song_name: Song\nartist_name: Artist\ntags: a, b\n\nla la"
        assertEquals(file, withTagsHeader(file, listOf("a", "b")))
    }

    // File names of created songs are tested in androidHostTest.
}
