package com.gbros.tabslite.scenarios

import com.gbros.tabslite.Edition
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.data.tab.isSameTransposition
import com.gbros.tabslite.testing.TestApp
import com.gbros.tabslite.testing.resetAutoscroll
import com.gbros.tabslite.testing.resetPlayingKey
import com.gbros.tabslite.testing.selectCapoSuggestion
import com.gbros.tabslite.testing.selectFavoriteKey
import com.gbros.tabslite.testing.selectOriginalKey
import com.gbros.tabslite.testing.setAutoscrollSpeed
import com.gbros.tabslite.testing.stepCapo
import com.gbros.tabslite.testing.storeSongHeaders
import com.gbros.tabslite.testing.toggleFavoriteKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LocalPlayingSettingsTest {
    @get:Rule val app = TestApp(Edition.FOSS)

    @Test
    fun capoAndShapeChangesSurviveReloadAndReopeningOutsideFavorites() = app.scenario {
        val tab = backend.addTab("Song", content = "[tab]{ch:C} words[/tab]", capo = 2)
        val screen = newTabScreen(tab.tabId)
        screen.stepCapo(up = false, keepKey = false)
        screen.stepCapo(up = false, keepKey = false)
        screen.stepCapo(up = true, keepKey = true)
        screen.reload()
        settle()
        close(screen)

        val reopened = newTabScreen(tab.tabId)
        val restored = reopened.state.shown()
        assertEquals(-1, restored.transpose)
        assertEquals(1, restored.fork.playingKey.capo)
        assertEquals(listOf("B"), restored.chordNames)

        reopened.stepCapo(up = false, keepKey = false)
        settle()
        close(reopened)
        val noCapo = newTabScreen(tab.tabId)
        assertEquals(0, noCapo.state.shown().fork.playingKey.capo)
        noCapo.resetPlayingKey()
        settle()
        close(noCapo)
        val reset = newTabScreen(tab.tabId).state.shown()
        assertEquals(0, reset.transpose)
        assertEquals(2, reset.fork.playingKey.capo)
        assertEquals(listOf("C"), reset.chordNames)
    }

    @Test
    fun favoriteAndOriginalChoicesAreDistinctAndRestoreBothShapesAndCapo() = app.scenario {
        val tab = backend.addTab("Song", content = "[tab]{ch:E} words[/tab]", capo = 2)
        storeSongHeaders(TabLocalData(tab.tabId, originalTranspose = -2))
        val screen = newTabScreen(tab.tabId)
        screen.selectOriginalKey()
        assertEquals(-2, screen.state.shown().transpose)
        screen.toggleFavoriteKey()
        screen.selectFavoriteKey(screen.state.shown().fork.playingKey.favoriteKeys.single())
        val favorite = FavoriteKey(-2, 2, best = true)
        assertEquals(listOf(favorite), screen.state.shown().fork.playingKey.favoriteKeys)
        screen.resetPlayingKey()
        settle()
        close(screen)

        val reopened = newTabScreen(tab.tabId)
        assertEquals(listOf(favorite), reopened.state.shown().fork.playingKey.favoriteKeys)
        reopened.stepCapo(up = false, keepKey = false)
        reopened.selectFavoriteKey(favorite)
        val selected = reopened.state.shown()
        assertEquals(-2, selected.transpose)
        assertEquals(2, selected.fork.playingKey.capo)
        assertEquals(listOf(favorite), selected.fork.playingKey.favoriteKeys)
        reopened.toggleFavoriteKey()
        settle()
        close(reopened)
        assertTrue(newTabScreen(tab.tabId).state.shown().fork.playingKey.favoriteKeys.isEmpty())
    }

    @Test
    fun selectingAnEasierCapoKeepsTheSoundingKey() = app.scenario {
        val tab = backend.addTab("Song", content = "[tab]{ch:F#} words[/tab]")
        val screen = newTabScreen(tab.tabId)
        val initial = screen.state.shown()
        val suggestion = initial.fork.playingKey.suggestions.first()
        assertTrue(suggestion.capo > 0)
        screen.selectCapoSuggestion(suggestion)
        val selected = screen.state.shown()
        assertEquals(suggestion.capo, selected.fork.playingKey.capo)
        assertTrue(isSameTransposition(initial.transpose + initial.fork.playingKey.capo, selected.transpose + selected.fork.playingKey.capo))
    }

    @Test
    fun autoscrollStartsFromTempoUnlessTheSongHasItsOwnSpeed() = app.scenario {
        val song = backend.addTab("With tempo")
        val other = backend.addTab("Without tempo")
        storeSongHeaders(TabLocalData(song.tabId, tempo = "4/4 (240 BPM)"))
        val screen = newTabScreen(song.tabId)
        val initial = screen.state.shown()
        assertEquals(2_000f / (2.4f * initial.fontSizeSp), initial.autoscroll.delayMs!!, 0.001f)
        screen.setAutoscrollSpeed(0.65f)
        screen.tapAutoscroll()
        assertFalse(screen.state.shown().autoscroll.paused)
        screen.resetAutoscroll()
        val reset = screen.state.shown().autoscroll
        assertTrue(reset.paused)
        assertEquals(0.65f, reset.sliderPosition, 0f)
        close(screen)
        assertEquals(0.65f, newTabScreen(other.tabId).state.shown().autoscroll.sliderPosition, 0f)
        assertEquals(0.65f, newTabScreen(song.tabId).state.shown().autoscroll.sliderPosition, 0f)
    }
}
