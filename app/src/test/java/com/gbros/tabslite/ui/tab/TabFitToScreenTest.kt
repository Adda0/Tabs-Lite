package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.LoadingState
import com.gbros.tabslite.data.tab.TabContent
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp-mdpi")
class TabFitToScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun song(lines: Int) = TabContent((1..lines).joinToString("\n") { "Line $it of the song" }).contentBlocks

    private var fontSize by mutableFloatStateOf(14f)
    private var columns: TabColumns? = null
    private var list: LazyListState? = null

    private fun show(columnCount: Int, lines: Int = 30, fitOnOpen: Boolean = false) {
        val content = song(lines)
        compose.setContent {
            AppTheme {
                BoxWithConstraints(Modifier.width(400.dp).height(240.dp)) {
                    val scrollState = rememberLazyListState()
                    val state = TabUiState(
                        loadingState = LoadingState.Success,
                        content = content,
                        fontSizeSp = fontSize,
                        fork = TabForkUiState(layout = TabLayoutUiState(columnCount = columnCount), fitToScreenOnOpen = fitOnOpen),
                    )
                    val tabColumns = rememberTabColumns(state, scrollState, maxWidth, maxHeight, false, 0, null, false)
                    tabColumns.FitToScreen(state) { size, _ -> fontSize = size }
                    LazyColumn(state = scrollState, modifier = Modifier.fillMaxSize().then(tabColumns.fit.areaModifier)) {
                        if (tabColumns.used) {
                            tabColumns(tabColumns, state, false, {}, {}, Modifier)
                        } else {
                            items(state.content) { TabContentBlockView(block = it, fontSizeSp = state.fontSizeSp, fontStyle = state.fontStyle, onChordClick = {}) }
                        }
                    }
                    columns = tabColumns
                    list = scrollState
                }
            }
        }
        compose.waitForIdle()
    }

    private fun needsScrolling(): Boolean {
        val columns = columns!!
        return if (columns.used) columns.lastColumn.canScrollForward else list!!.canScrollForward
    }

    private fun fitAndCheck() {
        compose.runOnIdle { columns!!.fit.request(save = true) }
        compose.waitForIdle()
        val fitted = fontSize
        assertFalse("the song still scrolls at $fitted sp", needsScrolling())

        // the next size the search could have picked is too big
        fontSize = fitted + 0.3f
        compose.waitForIdle()
        assertTrue("the song still fits at ${fontSize} sp, bigger than the fitted $fitted sp", needsScrolling())
    }

    @Test
    fun shrinksALongSongToFitOneColumn() {
        show(columnCount = 1, lines = 15)
        assertTrue(needsScrolling())
        fitAndCheck()
    }

    @Test
    fun fitsTheSongAcrossColumns() {
        show(columnCount = 3)
        fitAndCheck()
    }

    @Test
    fun fitsAsTheSongOpensWhenChosen() {
        show(columnCount = 2, fitOnOpen = true)
        assertTrue("the text didn't change from 14 sp", fontSize != 14f)
        assertFalse(needsScrolling())
    }
}
