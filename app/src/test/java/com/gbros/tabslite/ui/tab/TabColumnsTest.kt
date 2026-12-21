package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.gbros.tabslite.LoadingState
import com.gbros.tabslite.data.tab.TabContent
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp-mdpi")
class TabColumnsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun columnsAreLimitedToTheListViewport() {
        val content = TabContent((1..40).joinToString("\n") { "Line $it" }).contentBlocks
        compose.setContent {
            AppTheme {
                BoxWithConstraints(Modifier.width(400.dp).height(240.dp).testTag("viewport")) {
                    val scrollState = rememberLazyListState()
                    val state = TabUiState(
                        loadingState = LoadingState.Success,
                        content = content,
                        fork = TabForkUiState(layout = TabLayoutUiState(columnCount = 2)),
                    )
                    val columns = rememberTabColumns(state, scrollState, maxWidth, maxHeight, false, 0, null, false)
                    LazyColumn(state = scrollState, modifier = Modifier.fillMaxSize()) {
                        tabColumns(columns, state, false, {}, {}, Modifier.testTag("columns"))
                    }
                }
            }
        }

        val viewport = compose.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
        val columns = compose.onNodeWithTag("columns").getUnclippedBoundsInRoot()
        assertEquals(viewport.height, columns.height)
    }
}
