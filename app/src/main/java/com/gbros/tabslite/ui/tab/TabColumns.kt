package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.LoadingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The tab's text in columns side by side ([TabLayoutUiState.columnCount]): the header scrolls away
 * above them, then the last column scrolls on its own. With one column ([used] is false) the tab
 * scrolls as a list, as usual.
 */
internal class TabColumns(
    val count: Int,
    val maxColumns: Int,
    val lastColumn: ScrollState,
    val autoscroll: MultiColumnAutoscroll,
    private val scrollState: LazyListState,
    private val firstBlockItemIndex: Int,
    private val stickyHeaderItemIndex: Int?,
    private val isTv: Boolean,
    private val loaded: Boolean,
    private val scope: CoroutineScope,
    private val pinnedHeightPx: MutableState<Int>,
    val pinnedHeight: Dp,
    val bottomInset: Dp,
    val viewportHeight: Dp,
    val scrollHeader: NestedScrollConnection,
    val fit: TabFit,
    private val chordsInHeader: Boolean,
    private val headerHeightPx: MutableIntState,
    val headerHeight: Dp,
    private val lastBlockItemIndex: Int,
    private val bottomInsetPx: Int,
) {
    val used: Boolean get() = count > 1

    val atTop: Boolean get() = !scrollState.canScrollBackward && (!used || !lastColumn.canScrollBackward)

    val atEnd: Boolean get() = !scrollState.canScrollForward && (!used || !lastColumn.canScrollForward)

    /** For the pinned chords, whose height the columns leave free */
    val pinnedModifier: Modifier get() = if (used) Modifier.onSizeChanged { pinnedHeightPx.value = it.height } else Modifier

    fun scrollBy(px: Float) {
        scope.launch {
            if (used && loaded) {
                if (scrollState.firstVisibleItemIndex < (stickyHeaderItemIndex ?: firstBlockItemIndex) && px > 0) {
                    scrollState.scrollToItem(stickyHeaderItemIndex ?: firstBlockItemIndex)
                }
                val canScrollColumn = if (px > 0) lastColumn.canScrollForward else lastColumn.canScrollBackward
                if (canScrollColumn) {
                    lastColumn.animateScrollBy(px)
                } else if (isTv) {
                    scrollState.animateScrollBy(px)
                }
            } else scrollState.animateScrollBy(px)
        }
    }

    fun viewportHeight(): Int =
        if (used && lastColumn.viewportSize > 0) lastColumn.viewportSize else scrollState.layoutInfo.viewportSize.height

    @Composable
    fun rememberRevealed(enabled: Boolean): Boolean {
        val revealList = rememberRevealOnManualScroll(scrollState.interactionSource, scrollState, enabled = enabled)
        val revealColumn = rememberRevealOnManualScroll(lastColumn.interactionSource, lastColumn, enabled = used && enabled)
        return revealList || revealColumn
    }

    /** Keeps the columns in view while following chords; the columns follow the chord themselves */
    @Composable
    fun FollowChords(following: Boolean, hasCurrentChord: Boolean) {
        LaunchedEffect(following, hasCurrentChord) {
            if (following && hasCurrentChord && scrollState.firstVisibleItemIndex < firstBlockItemIndex) {
                scrollState.scrollToItem(stickyHeaderItemIndex ?: firstBlockItemIndex)
            }
        }
    }

    /**
     * One frame of timed autoscroll: the header first, then the columns in reading order. It holds while
     * the whole song is on screen, so a song that fits below the header doesn't scroll the header away;
     * hiding it is up to the details button.
     */
    suspend fun autoscrollFrame(pacer: AutoscrollPacer, frameTimeNanos: Long, delayMs: Float?) {
        if (delayMs == null || scrollState.isScrollInProgress || (used && lastColumn.isScrollInProgress) || songInView()) {
            pacer.skip(frameTimeNanos)
            return
        }
        val px = pacer.pixelsFor(frameTimeNanos, delayMs).toFloat()
        if (px <= 0f) return
        if (!used) {
            if (scrollState.canScrollForward) scrollState.scrollBy(px)
        } else {
            val headerRemaining = scrollState.remainingHeaderHeight(firstBlockItemIndex, stickyHeaderItemIndex)
            if (scrollState.firstVisibleItemIndex < firstBlockItemIndex &&
                (headerRemaining == null || headerRemaining > 0) && scrollState.canScrollForward
            ) {
                scrollState.scrollBy(minOf(px, headerRemaining?.toFloat() ?: px))
            } else {
                val waiting = (autoscroll.fixedColumnsHeight - autoscroll.fixedColumnsProgress).coerceAtLeast(0f)
                val read = minOf(px, waiting)
                autoscroll.fixedColumnsProgress += read
                if (px > read && lastColumn.canScrollForward) lastColumn.scrollBy(px - read)
            }
        }
    }

    /** The song's first and last lines are both on screen, below the pinned chords and above the bottom inset */
    private fun songInView(): Boolean {
        val info = scrollState.layoutInfo
        val visible = info.visibleItemsInfo
        val first = visible.firstOrNull { it.index == firstBlockItemIndex } ?: return false
        val last = visible.firstOrNull { it.index == lastBlockItemIndex } ?: return false
        val top = visible.firstOrNull { it.index == stickyHeaderItemIndex }?.let { it.offset + it.size } ?: info.viewportStartOffset
        // the columns leave the bottom inset free themselves
        val bottom = info.viewportEndOffset - if (used) 0 else bottomInsetPx
        return first.offset >= top && last.offset + last.size <= bottom && !(used && lastColumn.canScrollForward)
    }

    /**
     * Fits the text to the screen when [fit] is asked to, and as a song opens when the user chose that,
     * then shows the whole song below the header
     */
    @Composable
    fun FitToScreen(state: TabUiState, onFitTextSize: (fontSizeSp: Float, save: Boolean) -> Unit) {
        val fork = state.fork
        val chords = state.chords
        // the text size and header height of the last fit
        var applied by remember { mutableStateOf<Pair<Float, Int>?>(null) }
        // the header grows as the song's details load: fit again then, unless the user zoomed since
        val header = applied?.takeIf { it.first != state.fontSizeSp }?.second ?: headerHeightPx.intValue
        // again when what's shown or the room for it changes, but not on coming back to this screen
        val autoFitKey = listOf(
            state.tab?.tabId, fit.area, header, count, chordsInHeader, chords.instrument, chords.pinnedVariations.size, chords.pinnedPianoChords.size,
            fork.chordHintsShown, fork.tabViewMode, fork.sectionReferencesExpanded, fork.layout.blankLinesHidden, fork.layout.detailsHidden,
        ).hashCode()
        var lastAutoFit by rememberSaveable { mutableStateOf<Int?>(null) }
        // each layout only once, so a header whose height follows the text size can't keep the fit changing
        val autoFitted = remember(state.tab?.tabId) { mutableSetOf<Int>() }
        val headerMeasured = (stickyHeaderItemIndex ?: firstBlockItemIndex) == 0 || headerHeightPx.intValue > 0
        if (fork.fitToScreenOnOpen && loaded && state.content.isNotEmpty() && fit.area != IntSize.Zero && headerMeasured &&
            lastAutoFit != autoFitKey && autoFitKey !in autoFitted
        ) {
            LaunchedEffect(autoFitKey) {
                lastAutoFit = autoFitKey
                autoFitted += autoFitKey
                fit.request(save = false)
            }
        }
        TabFitMeasurer(fit, state, count, chordsInHeader, headerHeightPx.intValue, viewportHeight, bottomInset) { request, fontSizeSp ->
            applied = fontSizeSp to headerHeightPx.intValue
            onFitTextSize(fontSizeSp, request.save)
            fit.done(request)
            if (used) lastColumn.scrollTo(0)
            scrollState.scrollToItem(0)
        }
    }
}

@Composable
internal fun rememberTabColumns(
    state: TabUiState,
    scrollState: LazyListState,
    readingWidth: Dp,
    viewportHeight: Dp,
    chordsInHeader: Boolean,
    firstBlockItemIndex: Int,
    stickyHeaderItemIndex: Int?,
    isTv: Boolean,
): TabColumns {
    val tabId = state.tab?.tabId
    val maxColumns = (readingWidth.value / 48).toInt().coerceAtLeast(1)
    val columnCount = state.fork.layout.columnCount.coerceAtMost(maxColumns)
    val lastColumn = key(tabId, columnCount) { rememberScrollState() }
    val columnAutoscroll = remember(tabId, columnCount) { MultiColumnAutoscroll() }
    val resets = state.fork.autoscrollResets
    var lastReset by remember { mutableIntStateOf(resets) }
    LaunchedEffect(resets) {
        if (lastReset != resets) {
            columnAutoscroll.fixedColumnsProgress = 0f
            lastColumn.scrollTo(0)
            scrollState.scrollToItem(0)
            lastReset = resets
        }
    }
    val pinnedHeightPx = remember(chordsInHeader) { mutableStateOf(0) }
    val pinnedHeight = with(LocalDensity.current) { pinnedHeightPx.value.toDp() }
    val bottomInset = WindowInsets.safeContent.asPaddingValues().calculateBottomPadding()
    // what's above the pinned chords and the song, kept from when it was last in view
    val headerHeightPx = remember { mutableIntStateOf(0) }
    val headerItems = stickyHeaderItemIndex ?: firstBlockItemIndex
    LaunchedEffect(scrollState, headerItems) {
        snapshotFlow {
            scrollState.layoutInfo.visibleItemsInfo.takeIf { items -> items.any { it.index == 0 } }
                ?.filter { it.index < headerItems }?.sumOf { it.size }
        }.filterNotNull().collect { headerHeightPx.intValue = it }
    }
    val scrollHeader = remember(firstBlockItemIndex, stickyHeaderItemIndex) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f || scrollState.firstVisibleItemIndex >= firstBlockItemIndex) return Offset.Zero
                val distance = scrollState.remainingHeaderHeight(firstBlockItemIndex, stickyHeaderItemIndex)
                val consumed = scrollState.dispatchRawDelta(minOf(-available.y, distance?.toFloat() ?: -available.y))
                return Offset(0f, -consumed)
            }
        }
    }
    return TabColumns(
        count = columnCount,
        maxColumns = maxColumns,
        lastColumn = lastColumn,
        autoscroll = columnAutoscroll,
        scrollState = scrollState,
        firstBlockItemIndex = firstBlockItemIndex,
        stickyHeaderItemIndex = stickyHeaderItemIndex,
        isTv = isTv,
        loaded = state.loadingState is LoadingState.Success,
        scope = rememberCoroutineScope(),
        pinnedHeightPx = pinnedHeightPx,
        pinnedHeight = pinnedHeight,
        bottomInset = bottomInset,
        viewportHeight = viewportHeight,
        scrollHeader = scrollHeader,
        fit = remember { TabFit() },
        chordsInHeader = chordsInHeader,
        headerHeightPx = headerHeightPx,
        headerHeight = with(LocalDensity.current) { headerHeightPx.intValue.toDp() },
        // the columns are one list item
        lastBlockItemIndex = firstBlockItemIndex + if (columnCount > 1) 0 else state.content.size - 1,
        bottomInsetPx = with(LocalDensity.current) { bottomInset.roundToPx() },
    )
}

/**
 * The tab's content in [columns] (when [TabColumns.used]), as one list item filling the screen, or
 * only the room below the header when the whole song fits there
 */
internal fun LazyListScope.tabColumns(
    columns: TabColumns,
    state: TabUiState,
    followingChords: Boolean,
    onFollowPositionSet: (eventIndex: Int) -> Unit,
    onTextClick: (chord: String) -> Unit,
    backToReading: Modifier,
) {
    item {
        val currentChord = state.currentChord
        MultiColumnTabContent(
            blocks = state.content,
            columnCount = columns.count,
            fontSizeSp = state.fontSizeSp,
            fontStyle = state.fontStyle,
            notation = state.chords.chordNotation,
            lastColumnScrollState = columns.lastColumn,
            autoscroll = columns.autoscroll,
            onChordClick = onTextClick,
            modifier = Modifier.heightIn(min = (columns.viewportHeight - columns.headerHeight).coerceAtLeast(0.dp), max = columns.viewportHeight).fillMaxWidth()
                .padding(bottom = columns.pinnedHeight + columns.bottomInset).nestedScroll(columns.scrollHeader).then(backToReading),
            currentBlockIndex = currentChord?.blockIndex,
            currentChordOffset = currentChord?.charOffset,
            onTextTap = if (followingChords) {
                { block, offset -> state.chordSequence.eventAt(block, offset)?.let { onFollowPositionSet(it.index) } }
            } else null,
        )
    }
}

private fun LazyListState.remainingHeaderHeight(firstBlockItemIndex: Int, stickyHeaderItemIndex: Int?): Int? {
    val visible = layoutInfo.visibleItemsInfo
    val firstBlock = visible.firstOrNull { it.index == firstBlockItemIndex } ?: return null
    val pinnedHeight = visible.firstOrNull { it.index == stickyHeaderItemIndex }?.size ?: 0
    return (firstBlock.offset - pinnedHeight).coerceAtLeast(0)
}
