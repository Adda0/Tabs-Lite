package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.ForkSettings
import com.gbros.tabslite.data.LocalDataAccess
import com.gbros.tabslite.data.PlayHistory
import com.gbros.tabslite.data.PlaylistRepository
import com.gbros.tabslite.data.SettingsRepository
import com.gbros.tabslite.data.setChordHints
import com.gbros.tabslite.data.setExpandSectionReferences
import com.gbros.tabslite.data.setHeaderDiagrams
import com.gbros.tabslite.data.setHideBlankLines
import com.gbros.tabslite.data.setHideTabDetails
import com.gbros.tabslite.data.setTabViewMode
import com.gbros.tabslite.data.tab.CapoSuggestion
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.MAX_CAPO
import com.gbros.tabslite.data.tab.TabLocalData
import com.gbros.tabslite.data.tab.TabViewMode
import com.gbros.tabslite.data.tab.countChords
import com.gbros.tabslite.data.tab.displayedContent
import com.gbros.tabslite.data.tab.favoriteKeys
import com.gbros.tabslite.data.tab.formatFavoriteKeys
import com.gbros.tabslite.data.tab.keyOrFirstChord
import com.gbros.tabslite.data.tab.suggestCapos
import com.gbros.tabslite.utilities.allTags
import com.gbros.tabslite.utilities.parseTags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

internal const val TEXT_SIZE_STEP_SP = 2f
private const val PLAYED_AFTER_MS = 30_000L

/** What the fork adds to the tab screen, shown as [TabUiState.fork] */
data class TabForkUiState(
    /** Whether notes, personal ratings and the user's own tabs are kept on the device */
    val localFirst: Boolean = false,
    val tags: List<String> = emptyList(),
    val allTags: List<String> = emptyList(),
    val sectionReferencesExpanded: Boolean = ForkSettings().expandSectionReferences,
    /** Whether chord hints are shown: chosen, or while autoscroll follows chords ([chordHintsForFollowing]) */
    val chordHintsShown: Boolean = ForkSettings().chordHints,
    /** Chord hints are shown because autoscroll follows chords, which follows them too; they can't be hidden then */
    val chordHintsForFollowing: Boolean = false,
    val tabViewMode: TabViewMode = ForkSettings().tabViewMode,
    val layout: TabLayoutUiState = TabLayoutUiState(),
    val playingKey: TabPlayingKeyUiState = TabPlayingKeyUiState(),
    /** Fit the song to the screen each time it opens ([com.gbros.tabslite.data.ForkSettings.fitToScreenOnOpen]) */
    val fitToScreenOnOpen: Boolean = ForkSettings().fitToScreenOnOpen,
    /** Counts the autoscroll resets, each of which scrolls the tab back to the top */
    val autoscrollResets: Int = 0,
)

val TabUiState.canShareTab: Boolean
    get() = tab?.let { !it.isDeviceOnly && (!it.isPrivate || accountsAvailable) } == true

/** Writes the user's changes back to the song file a tab was imported from; nothing for other tabs */
interface TabFileWriter {
    suspend fun writeTags(tabId: String, tags: List<String>)
    suspend fun writeFavorites(tabId: String, favorites: List<FavoriteKey>)
    suspend fun writeAutoscroll(tabId: String, value: Float)
}

/** How the fork's view settings change the tab's text, around transposing and simplifying it */
internal data class TabDisplayOptions(
    val expandReferences: Boolean,
    val chordHints: Boolean,
    val viewMode: TabViewMode,
    val hideBlankLines: Boolean,
) {
    /** Chord hints are also shown while autoscroll follows chords, so verses written without chords can be followed */
    constructor(settings: ForkSettings, followingChords: Boolean) :
        this(settings.expandSectionReferences, settings.chordHints || followingChords, settings.tabViewMode, settings.hideBlankLines)

    /** Before transposing */
    fun prepare(content: String): String = displayedContent(content, expandReferences = expandReferences, chordHints = chordHints)

    /** After simplifying chords */
    fun finish(text: String): String {
        val shown = viewMode.apply(text)
        return if (hideBlankLines) shown.lineSequence().filterNot { it.isBlank() }.joinToString("\n") else shown
    }
}

/** What [TabForkController] uses of the screen's [TabViewModel] */
internal interface TabForkHost {
    fun transpose(): Int
    fun capo(): Int
    fun changePlayingKey(transpose: Int?, capo: Int?)
    fun showSaveFailed(ex: Exception)
    suspend fun resolveTabId(): String?
}

/**
 * The fork's features of the tab screen: the capo and favorite keys, tags, view and layout
 * settings, and the play history
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TabForkController internal constructor(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val localFirst: Boolean,
    private val settings: SettingsRepository,
    private val playlists: PlaylistRepository,
    private val localData: LocalDataAccess,
    private val files: TabFileWriter?,
    private val clock: Clock,
    private val tempoLineHeightPx: (fontSp: Float) -> Float,
    private val source: StateFlow<TabViewModel.Source?>,
    /** The transposition and capo the user set on the screen, if they did */
    keyEdits: Flow<Pair<Int?, Int?>>,
    /** Whether autoscroll is set to follow chords and can listen */
    followingChords: Flow<Boolean>,
    private val host: TabForkHost,
) {
    /** The favorite keys the user set on this screen, shown at once while they're saved */
    private val localFavoriteKeys = MutableStateFlow<List<FavoriteKey>?>(null)
    private val autoscrollResets = MutableStateFlow(0)
    private val favoriteKeyWrites = Mutex()
    private val autoscrollWrites = Mutex()
    private var playRecorded = false

    init {
        recordPlayOnceShown()
    }

    private val tags = combine(
        source.map { it?.tab?.tabId }.distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(null) else localData.observeTabLocalData(id) }
            .map { parseTags(it?.tags.orEmpty()) },
        localData.observeAllTagLists().map { allTags(it) },
    ) { tags, allTags -> tags to allTags }

    private val layout = combine(settings.settings, source.map { it?.local }.distinctUntilChanged()) { settings, local ->
        TabLayoutUiState(
            columnCount = local?.takeIf { it.columnCountSet }?.columnCount?.coerceAtLeast(1) ?: settings.fork.columnCountDefault,
            detailsHidden = settings.fork.hideTabDetails,
            headerDiagramsShown = settings.fork.headerDiagrams,
            blankLinesHidden = settings.fork.hideBlankLines,
            tempo = local?.tempo.orEmpty(),
            rhythm = local?.rhythm.orEmpty(),
        )
    }.distinctUntilChanged()

    private val viewSettings = combine(settings.settings, followingChords.distinctUntilChanged(), ::Pair)

    /** How the song's text is shown */
    internal val displayOptions: Flow<TabDisplayOptions> =
        viewSettings.map { (settings, following) -> TabDisplayOptions(settings.fork, following) }.distinctUntilChanged()

    private val keyInfo = source.map { current ->
        val tab = current?.tab
        tab?.tonalityName.orEmpty() to tab?.content.orEmpty()
    }.distinctUntilChanged().map { (key, content) ->
        keyOrFirstChord(key, content) to countChords(content)
    }.flowOn(ioDispatcher)

    private val playingKey = combine(
        source,
        combine(keyEdits, localFavoriteKeys) { (transpose, capo), favorites -> Triple(transpose, capo, favorites) }.distinctUntilChanged(),
        keyInfo,
    ) { source, (transpose, capo, favorites), (writtenKey, chordCounts) ->
        val writtenCapo = source?.tab?.capo ?: 0
        val playingCapo = capo ?: source?.local?.currentCapo ?: writtenCapo
        TabPlayingKeyUiState(
            writtenKey = writtenKey,
            writtenCapo = writtenCapo,
            capo = playingCapo,
            favoriteKeys = favorites ?: source?.local.favoriteKeys(writtenCapo),
            originalTranspose = source?.local?.originalTranspose ?: 0,
            suggestions = suggestCapos(chordCounts, (transpose ?: source?.savedTranspose ?: 0) + playingCapo),
        )
    }.distinctUntilChanged()

    internal val state: Flow<TabForkUiState> = combine(tags, viewSettings, layout, playingKey, autoscrollResets) { (tags, allTags), (settings, following), layout, playingKey, resets ->
        TabForkUiState(
            localFirst = localFirst,
            tags = tags,
            allTags = allTags,
            sectionReferencesExpanded = settings.fork.expandSectionReferences,
            chordHintsShown = settings.fork.chordHints || following,
            chordHintsForFollowing = following,
            tabViewMode = settings.fork.tabViewMode,
            layout = layout,
            playingKey = playingKey,
            fitToScreenOnOpen = settings.fork.fitToScreenOnOpen,
            autoscrollResets = resets,
        )
    }.distinctUntilChanged()

    //#region playing key

    fun onCapoStep(up: Boolean, keepKey: Boolean) {
        val current = host.capo()
        if ((up && current >= MAX_CAPO) || (!up && current <= 0)) return
        val step = if (up) 1 else -1
        host.changePlayingKey(transpose = if (keepKey) host.transpose() - step else null, capo = current + step)
    }

    fun onTransposeToOriginalClick() {
        val source = source.value ?: return
        source.tab?.let { host.changePlayingKey(source.local?.originalTranspose ?: 0, it.capo) }
    }

    fun onCapoSuggestionClick(suggestion: CapoSuggestion) = host.changePlayingKey(suggestion.transpose, suggestion.capo)

    fun onSelectFavoriteKey(favorite: FavoriteKey) {
        if (!favorite.sameAs(host.transpose(), host.capo())) {
            host.changePlayingKey(favorite.transpose, favorite.capo)
        } else {
            val favorites = currentFavoriteKeys()
            val current = favorites.firstOrNull { it.sameAs(favorite.transpose, favorite.capo) } ?: return
            saveFavoriteKeys(favorites.map { it.copy(best = !current.best && it == current) })
        }
    }

    fun onToggleFavoriteKey() {
        val transpose = host.transpose()
        val capo = host.capo()
        val favorites = currentFavoriteKeys()
        val remaining = favorites.filterNot { it.sameAs(transpose, capo) }
        saveFavoriteKeys(if (remaining.size != favorites.size) remaining else favorites + FavoriteKey(transpose, capo))
    }

    private fun currentFavoriteKeys(): List<FavoriteKey> =
        localFavoriteKeys.value ?: source.value?.let { it.local.favoriteKeys(it.tab?.capo ?: 0) }.orEmpty()

    private fun saveFavoriteKeys(favorites: List<FavoriteKey>) {
        val tab = source.value?.tab ?: return
        localFavoriteKeys.value = favorites
        playlists.edit {
            favoriteKeyWrites.withLock {
                reportingFailure {
                    localData.setFavoriteKeys(tab.tabId, formatFavoriteKeys(favorites), favorites.firstOrNull { it.best }?.transpose)
                    files?.writeFavorites(tab.tabId, favorites)
                }
            }
        }
    }

    //#endregion

    /** Save tags both beside the song and back to a local file when it has one. */
    fun onTagsChange(tags: List<String>) {
        val id = source.value?.tab?.tabId ?: return
        val normalized = parseTags(tags.joinToString(","))
        scope.launch(ioDispatcher) {
            reportingFailure {
                files?.writeTags(id, normalized)
                localData.upsert((localData.getTabLocalData(id) ?: TabLocalData(id)).copy(tags = normalized.joinToString(", ")))
            }
        }
    }

    fun onSectionReferencesExpandedToggled(expand: Boolean) {
        scope.launch { settings.setExpandSectionReferences(expand) }
    }

    fun onChordHintsToggled(show: Boolean) {
        scope.launch { settings.setChordHints(show) }
    }

    fun onTabViewModeSelected(mode: TabViewMode) {
        scope.launch { settings.setTabViewMode(mode) }
    }

    fun onColumnCountChange(count: Int) {
        scope.launch {
            host.resolveTabId()?.let { localData.setColumnCount(it, count) }
        }
    }

    fun onDetailsHiddenToggled(hide: Boolean) {
        scope.launch { settings.setHideTabDetails(hide) }
    }

    fun onHeaderDiagramsToggled(show: Boolean) {
        scope.launch { settings.setHeaderDiagrams(show) }
    }

    fun onBlankLinesHiddenToggled(hide: Boolean) {
        scope.launch { settings.setHideBlankLines(hide) }
    }

    //#region autoscroll and play history

    internal fun onAutoscrollReset() {
        autoscrollResets.update { it + 1 }
    }

    /** Runs [save], which returns the ID of the tab it saved [value] for, then writes it to the tab's song file */
    internal suspend fun saveAutoscroll(value: Float, save: suspend () -> String?) = reportingFailure {
        autoscrollWrites.withLock { save()?.let { id -> files?.writeAutoscroll(id, value) } }
    }

    /** The autoscroll speed for the tab's tempo at [fontSp], if it has one */
    internal suspend fun tempoSliderPosition(fontSp: Float): Float? {
        val tempo = host.resolveTabId()?.let { localData.getTabLocalData(it)?.tempo }.orEmpty()
        return autoscrollPositionForTempo(tempo, tempoLineHeightPx(fontSp))
    }

    /** Count this opening once, either after 30 seconds or when autoscroll starts. */
    internal fun recordPlay() {
        if (playRecorded) return
        val id = source.value?.tab?.tabId ?: return
        playRecorded = true
        scope.launch(ioDispatcher) { localData.insert(PlayHistory(tabId = id, playedAt = clock.now().toEpochMilliseconds())) }
    }

    private fun recordPlayOnceShown() {
        scope.launch {
            source.map { it?.tab?.takeIf { tab -> tab.content.isNotBlank() }?.tabId }.filterNotNull().first()
            delay(PLAYED_AFTER_MS)
            recordPlay()
        }
    }

    //#endregion

    private inline fun reportingFailure(block: () -> Unit) {
        try {
            block()
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            host.showSaveFailed(ex)
        }
    }
}
