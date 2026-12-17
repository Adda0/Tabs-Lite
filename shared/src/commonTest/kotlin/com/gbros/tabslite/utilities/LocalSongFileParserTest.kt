package com.gbros.tabslite.utilities

import kotlin.test.assertEquals
import kotlin.test.Test

class LocalSongFileParserTest {
    @Test
    fun descriptionOfTheSongIsKeptApartFromTheVersionDescription() {
        val song = parseLocalSongFile(
            "song_name: Come Out Ye Black and Tans\n" +
                "artist_name: The Wolfe Tones\n" +
                "description: Irish rebel song by Dominic Behan\n" +
                "version_description: capo 2, simpler chords\n" +
                "\n" +
                "1. I was born a poor man's son\n"
        )!!
        assertEquals("Irish rebel song by Dominic Behan", song.description)
        assertEquals("capo 2, simpler chords", song.versionDescription)
    }

    @Test
    fun descriptionIsBlankWhenNotGiven() {
        val song = parseLocalSongFile("song_name: A\nartist_name: B\n\nla la\n")!!
        assertEquals("", song.description)
    }
}
