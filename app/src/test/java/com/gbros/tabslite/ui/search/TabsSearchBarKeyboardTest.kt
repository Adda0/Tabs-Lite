package com.gbros.tabslite.ui.search

import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import com.gbros.tabslite.utilities.FocusMoveKeys
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The search bar with a keyboard, whose Tab may pass through it on the way to the list below */
@RunWith(RobolectricTestRunner::class)
class TabsSearchBarKeyboardTest {
    @get:Rule
    val compose = createComposeRule()

    private var query by mutableStateOf("wonder")

    private fun showSearchBar() = compose.setContent {
        TabsSearchBar(
            state = TabsSearchBarState(
                query = query,
                suggestions = SearchSuggestionsUiState(searches = listOf("wonderwall")),
                onQueryChange = { query = it },
            ),
            onSearch = {},
            onNavigateToTab = {},
            onNavigateToPlaylistEntry = {},
        )
    }

    @Test
    fun tabbingIntoTheFieldLeavesTheSearchBarClosedUntilTheUserTypes() {
        showSearchBar()
        val now = SystemClock.uptimeMillis()
        FocusMoveKeys.onKeyEvent(KeyEvent(AndroidKeyEvent(now, now, AndroidKeyEvent.ACTION_DOWN, AndroidKeyEvent.KEYCODE_TAB, 0)))
        compose.onNode(hasSetTextAction()).requestFocus()
        compose.onNodeWithText("wonderwall").assertDoesNotExist()

        compose.onNode(hasSetTextAction()).performTextInput("w")
        compose.onNodeWithText("wonderwall").assertIsDisplayed()
    }
}
