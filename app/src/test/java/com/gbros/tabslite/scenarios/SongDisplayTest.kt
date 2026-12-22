package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.data.AutoscrollMode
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

    @Test
    fun followingChordsShowsTheHintsToFollow() = app.scenario {
        val content = "[tab]1. {ch:C}Hey there {ch:G}Delilah[/tab]\n[tab]{ch:Am}What's it {ch:F}like[/tab]\n\n2. Times Square can't\nshine as bright as you"
        val tab = newTabScreen(backend.addTab(songName = "Hey There Delilah", content = content).tabId)
        assertEquals(listOf("C", "G", "Am", "F"), tab.state.shown().chordSequence.events.map { it.name })
        assertFalse(tab.state.shown().fork.chordHintsShown)

        tab.chooseAutoscrollMode(AutoscrollMode.FollowChords)
        settle()
        val following = tab.state.shown()
        assertEquals(listOf("C", "G", "Am", "F", "C", "G", "Am", "F"), following.chordSequence.events.map { it.name })
        assertEquals(4, following.content.sumOf { block -> block.content.chords.count { it.hint } })
        assertTrue(following.fork.chordHintsShown)
        assertTrue(following.fork.chordHintsForFollowing)

        // without the microphone it scrolls by time, and the hints go with following
        tab.tapAutoscroll()
        tab.answerMicrophoneRequest(allow = false)
        settle()
        val refused = tab.state.shown()
        assertEquals(AutoscrollMode.Timed, refused.autoscroll.mode)
        assertEquals(4, refused.chordSequence.events.size)
        assertFalse(refused.fork.chordHintsShown)

        tab.chooseAutoscrollMode(AutoscrollMode.Timed)
        tab.setChordHints(true)
        settle()
        assertTrue(tab.state.shown().fork.chordHintsShown)
        assertFalse(tab.state.shown().fork.chordHintsForFollowing)
    }
}
