package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import kotlinx.coroutines.runBlocking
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
    private var blockCount = 0

    /** A tab screen's list: a header, then the song, in a 400×300 dp screen */
    private fun show(columnCount: Int, lines: Int = 30, fitOnOpen: Boolean = false) {
        val content = song(lines)
        blockCount = content.size
        compose.setContent {
            AppTheme {
                BoxWithConstraints(Modifier.width(400.dp).height(300.dp)) {
                    val scrollState = rememberLazyListState()
                    val state = TabUiState(
                        loadingState = LoadingState.Success,
                        content = content,
                        fontSizeSp = fontSize,
                        fork = TabForkUiState(layout = TabLayoutUiState(columnCount = columnCount), fitToScreenOnOpen = fitOnOpen),
                    )
                    val tabColumns = rememberTabColumns(state, scrollState, maxWidth, maxHeight, false, 1, null, false)
                    tabColumns.FitToScreen(state) { size, _ -> fontSize = size }
                    LazyColumn(state = scrollState, modifier = Modifier.fillMaxSize().then(tabColumns.fit.areaModifier)) {
                        item { Spacer(Modifier.fillMaxWidth().height(60.dp)) }
                        if (tabColumns.used) {
                            tabColumns(tabColumns, state, false, {}, {}, Modifier)
                        } else {
                            items(state.content) { TabContentBlockView(block = it, fontSizeSp = state.fontSizeSp, fontStyle = state.fontStyle, onChordClick = {}) }
                        }
                        // the controls below the song, like the tab screen's
                        item { Spacer(Modifier.fillMaxWidth().height(48.dp)) }
                    }
                    columns = tabColumns
                    list = scrollState
                }
            }
        }
        compose.waitForIdle()
    }

    /** Whether the header and the whole song are on screen at once, with nothing to scroll to */
    private fun headerAndSongShown(): Boolean {
        val columns = columns!!
        val list = list!!
        val info = list.layoutInfo
        if (list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0) return false
        val songEnd = info.visibleItemsInfo.firstOrNull { it.index == if (columns.used) 1 else blockCount } ?: return false
        return songEnd.offset + songEnd.size <= info.viewportEndOffset && !(columns.used && columns.lastColumn.canScrollForward)
    }

    private fun fitAndCheck() {
        assertFalse(headerAndSongShown())
        // fitting goes back to the header from wherever the song was scrolled to
        compose.runOnIdle { list!!.requestScrollToItem(1) }
        compose.waitForIdle()
        compose.runOnIdle { columns!!.fit.request(save = true) }
        compose.waitForIdle()
        val fitted = fontSize
        assertTrue("the header and song aren't all shown at $fitted sp", headerAndSongShown())

        // the next size the search could have picked is too big
        fontSize = fitted + 0.3f
        compose.waitForIdle()
        assertFalse("the header and song are still all shown at $fontSize sp, bigger than the fitted $fitted sp", headerAndSongShown())
    }

    /** Runs a second of timed autoscroll */
    private fun autoscroll() {
        val pacer = AutoscrollPacer()
        for (ms in 0L..1000L step 100L) {
            compose.runOnIdle { runBlocking { columns!!.autoscrollFrame(pacer, ms * 1_000_000, delayMs = 2f) } }
            compose.waitForIdle()
        }
    }

    @Test
    fun shrinksALongSongToFitOneColumnBelowTheHeader() {
        show(columnCount = 1, lines = 15)
        fitAndCheck()
    }

    @Test
    fun fitsTheSongAcrossColumnsBelowTheHeader() {
        show(columnCount = 3, lines = 60)
        fitAndCheck()
    }

    @Test
    fun fitsAsTheSongOpensWhenChosen() {
        show(columnCount = 2, fitOnOpen = true)
        assertTrue("the text didn't change from 14 sp", fontSize != 14f)
        assertTrue(headerAndSongShown())
    }

    private fun autoscrollAfterFit(columnCount: Int, lines: Int) {
        show(columnCount = columnCount, lines = lines)
        compose.runOnIdle { columns!!.fit.request(save = true) }
        compose.waitForIdle()
        autoscroll()
        assertTrue("autoscroll moved a song fitted below the header", headerAndSongShown())
    }

    private fun autoscrollWithoutFit(columnCount: Int, lines: Int) {
        show(columnCount = columnCount, lines = lines)
        autoscroll()
        assertTrue("autoscroll didn't move a song that doesn't fit", list!!.firstVisibleItemIndex > 0 || list!!.firstVisibleItemScrollOffset > 0)
    }

    @Test
    fun autoscrollLeavesTheHeaderOfASongFittedInOneColumn() = autoscrollAfterFit(columnCount = 1, lines = 15)

    @Test
    fun autoscrollLeavesTheHeaderOfASongFittedInColumns() = autoscrollAfterFit(columnCount = 3, lines = 60)

    @Test
    fun autoscrollScrollsAwayFromASongThatDoesNotFitOneColumn() = autoscrollWithoutFit(columnCount = 1, lines = 15)

    @Test
    fun autoscrollScrollsAwayFromASongThatDoesNotFitColumns() = autoscrollWithoutFit(columnCount = 3, lines = 60)
}
