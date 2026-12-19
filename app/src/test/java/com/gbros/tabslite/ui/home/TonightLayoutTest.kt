package com.gbros.tabslite.ui.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.ui.common.LocalFullScreenLayout
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land")
class TonightLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun multipleRecentSongsAreVisibleAndOpenIndependently() {
        val songs = listOf(
            PlayedSong(Tab(tabId = "one", songName = "First song"), lastPlayed = 2).playlistTab(),
            PlayedSong(Tab(tabId = "two", songName = "Second song"), lastPlayed = 1).playlistTab(),
        )
        val opened = mutableListOf<String>()
        compose.setContent {
            AppTheme {
                CompositionLocalProvider(LocalFullScreenLayout provides true) {
                    LocalFilesHomePage(
                        state = HomeUiState(tonight = SongListUiState(songs = songs)),
                        tonight = true,
                        onNavigateToTab = opened::add,
                        onToggleTag = {},
                        onSaveTonight = {},
                    )
                }
            }
        }
        compose.onNodeWithText("First song").assertIsDisplayed().performClick()
        compose.onNodeWithText("Second song").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf("one", "two"), opened) }
    }
}
