package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1200dp-h800dp-mdpi")
class TabHeaderLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private val tab = Tab(tabId = "t", songName = "Song", artistName = "Artist", difficulty = "novice", tuning = "E A D")
    private val state = TabUiState(
        tab = tab,
        songVersions = listOf(tab),
        fork = TabForkUiState(tags = listOf("tag")),
    )

    @Test
    fun wideHeaderUsesOneRowForControlsAndOneForDetails() {
        compose.setContent {
            AppTheme {
                BoxWithConstraints(Modifier.width(1200.dp).height(120.dp)) {
                    val columns = rememberTabColumns(state, rememberLazyListState(), maxWidth, maxHeight, false, 0, null, false)
                    Column {
                        TabTitleHeader(state, AnnotatedString("Song by Artist"), columns, TabForkActions())
                        TabDetails(state, {}, {}, {}, {}, {}, {}, {}, {}, TabForkActions())
                    }
                }
            }
        }

        assertSameRow(
            compose.onNodeWithContentDescription("Columns: 1"),
            compose.onNodeWithContentDescription("Decrease text size"),
            compose.onNodeWithText("Song by Artist"),
            compose.onNodeWithText("#tag"),
        )
        assertSameRow(
            compose.onNodeWithText("Difficulty: novice", substring = true),
            compose.onNodeWithText("Simplify"),
            compose.onNodeWithContentDescription("Chords down"),
            compose.onNodeWithText("Original: 0"),
        )
    }

    @Test
    fun narrowHeaderKeepsTheTitleInsideTheScreen() {
        compose.setContent {
            AppTheme {
                BoxWithConstraints(Modifier.width(320.dp).height(160.dp)) {
                    val columns = rememberTabColumns(state, rememberLazyListState(), maxWidth, maxHeight, false, 0, null, false)
                    Column {
                        TabTitleHeader(state, AnnotatedString("Song by Artist"), columns, TabForkActions())
                        TabDetails(state, {}, {}, {}, {}, {}, {}, {}, {}, TabForkActions())
                    }
                }
            }
        }

        val title = compose.onNodeWithText("Song by Artist").getUnclippedBoundsInRoot()
        assertTrue(title.left >= 0.dp)
        assertTrue(title.right <= 320.dp)
        assertTrue(compose.onNodeWithText("Original: 0").getUnclippedBoundsInRoot().right <= 320.dp)
    }

    private fun assertSameRow(vararg nodes: SemanticsNodeInteraction) {
        val centers = nodes.map { node ->
            node.getUnclippedBoundsInRoot().let { (it.top + it.bottom) / 2 }
        }
        assertEquals(centers.min().value, centers.max().value, 1f)
    }
}
