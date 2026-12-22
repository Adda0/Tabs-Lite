package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.data.tab.TabFileFormat
import com.gbros.tabslite.data.tab.TabViewMode
import com.gbros.tabslite.testing.TestApp
import com.gbros.tabslite.testing.selectTabViewMode
import com.gbros.tabslite.testing.setChordHints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SongDisplayTest {
    @get:Rule
    val app = TestApp(Edition.FOSS)

    @Test
    fun lyricsOnlyIsRememberedAndExported() = app.scenario {
        val song = backend.addTab(songName = "Sing with me", content = "[tab]R: {ch:C}Sing with me[/tab]\n\nR:")
        val tab = newTabScreen(song.tabId)
        assertEquals(listOf("C"), tab.state.shown().chordNames)

        tab.selectTabViewMode(TabViewMode.LyricsOnly)
        settle()
        val reopened = newTabScreen(song.tabId)
        val shown = reopened.state.shown()
        assertEquals(TabViewMode.LyricsOnly, shown.fork.tabViewMode)
        assertTrue(shown.content.all { it.content.chords.isEmpty() })

        val pdf = reopened.export(TabFileFormat.Pdf)
        settle()
        val body = documents.text(pdf).orEmpty().substringAfter('\n')
        assertEquals("R: Sing with me\n\nR: Sing with me", body)
    }

    @Test
    fun hintsTransposeAndAreFollowed() = app.scenario {
        val song = backend.addTab(songName = "Verses", content = "[tab]1. {ch:C}First verse[/tab]\n\n2. Later verse")
        val tab = newTabScreen(song.tabId)
        assertFalse(tab.state.shown().content.any { block -> block.content.chords.any { it.hint } })
        assertEquals(1, tab.state.shown().chordSequence.events.size)

        tab.setChordHints(true)
        tab.transposeUp()
        val shown = tab.state.shown()
        val hints = shown.content.flatMapIndexed { index, block -> block.content.chords.filter { it.hint }.map { index to it } }
        assertEquals(listOf("C#"), hints.map { it.second.chord })
        assertEquals(listOf("C#"), shown.chordNames)
        // the later verse's copied chord is followed where it's shown
        val (hintBlock, hint) = hints.single()
        val followed = shown.chordSequence.events
        assertEquals(listOf("C#", "C#"), followed.map { it.name })
        assertEquals(hintBlock to hint.start, followed.last().let { it.blockIndex to it.charOffset })
    }
}
