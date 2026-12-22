package com.gbros.tabslite.data

import com.gbros.tabslite.data.tab.TabViewMode
import com.gbros.tabslite.ui.common.SortBy

/**
 * Names of the fork's own [Preference] rows. They keep the names earlier fork versions stored.
 */
object ForkPreference {
    const val LOCAL_FILES_SORT: String = "LOCAL_FILES_SORT"
    const val TAG_FILTER: String = "TAG_FILTER"
    const val EXPAND_SECTION_REFERENCES: String = "EXPAND_SECTION_REFERENCES"
    const val CHORD_HINTS: String = "CHORD_HINTS"
    const val TAB_VIEW_MODE: String = "TAB_VIEW_MODE"
    const val COLUMN_COUNT_DEFAULT: String = "TWO_COLUMN_VIEW_DEFAULT"
    const val HIDE_TAB_DETAILS: String = "HIDE_TAB_DETAILS"
    const val HEADER_DIAGRAMS: String = "HEADER_DIAGRAMS"
    const val HIDE_BLANK_LINES: String = "HIDE_BLANK_LINES"
    const val FULL_SCREEN_LAYOUT: String = "FULL_SCREEN_LAYOUT"
    const val FIT_TO_SCREEN_ON_OPEN: String = "FIT_TO_SCREEN_ON_OPEN"
    const val CLICK_SOUNDS: String = "CLICK_SOUNDS"

    /** SAF grants belong to this install; backup restores cannot reuse them. */
    const val LOCAL_IMPORT_FOLDER_URIS: String = "LOCAL_IMPORT_FOLDER_URI"

    const val DEFAULT_COLUMN_COUNT: Int = 1
}

/**
 * The fork's own settings, kept in [Settings.fork]
 */
data class ForkSettings(
    val localFilesSort: SortBy = SortBy.Name,
    val tagFilter: Set<String> = emptySet(),
    val expandSectionReferences: Boolean = true,
    val chordHints: Boolean = false,
    val tabViewMode: TabViewMode = TabViewMode.Normal,
    val columnCountDefault: Int = ForkPreference.DEFAULT_COLUMN_COUNT,
    val hideTabDetails: Boolean = false,
    val headerDiagrams: Boolean = false,
    val hideBlankLines: Boolean = false,
    /** Lists and tabs each fill the window instead of upstream's adaptive list-detail layout */
    val fullScreenLayout: Boolean = true,
    /** Each song opens at the largest text size that shows all of it at once */
    val fitToScreenOnOpen: Boolean = false,
    /** Pressing a button plays the system's click sound, when the system has touch sounds on */
    val clickSounds: Boolean = true,
) {
    companion object {
        fun fromPreferences(values: Map<String, String>): ForkSettings {
            val defaults = ForkSettings()
            return ForkSettings(
                localFilesSort = values[ForkPreference.LOCAL_FILES_SORT]
                    ?.let { name -> SortBy.entries.firstOrNull { it.name == name } } ?: defaults.localFilesSort,
                tagFilter = parseTagFilter(values[ForkPreference.TAG_FILTER]),
                expandSectionReferences = values[ForkPreference.EXPAND_SECTION_REFERENCES]?.toBooleanStrictOrNull()
                    ?: defaults.expandSectionReferences,
                chordHints = values[ForkPreference.CHORD_HINTS]?.toBooleanStrictOrNull() ?: defaults.chordHints,
                tabViewMode = values[ForkPreference.TAB_VIEW_MODE]
                    ?.let { name -> TabViewMode.entries.firstOrNull { it.name == name } } ?: defaults.tabViewMode,
                columnCountDefault = parseColumnCount(values[ForkPreference.COLUMN_COUNT_DEFAULT]),
                hideTabDetails = values[ForkPreference.HIDE_TAB_DETAILS]?.toBooleanStrictOrNull() ?: defaults.hideTabDetails,
                headerDiagrams = values[ForkPreference.HEADER_DIAGRAMS]?.toBooleanStrictOrNull() ?: defaults.headerDiagrams,
                hideBlankLines = values[ForkPreference.HIDE_BLANK_LINES]?.toBooleanStrictOrNull() ?: defaults.hideBlankLines,
                fullScreenLayout = values[ForkPreference.FULL_SCREEN_LAYOUT]?.toBooleanStrictOrNull()
                    ?: defaults.fullScreenLayout,
                fitToScreenOnOpen = values[ForkPreference.FIT_TO_SCREEN_ON_OPEN]?.toBooleanStrictOrNull()
                    ?: defaults.fitToScreenOnOpen,
                clickSounds = values[ForkPreference.CLICK_SOUNDS]?.toBooleanStrictOrNull() ?: defaults.clickSounds,
            )
        }

        // earlier fork versions stored a two-column switch here
        private fun parseColumnCount(value: String?): Int =
            value?.toIntOrNull()?.coerceAtLeast(ForkPreference.DEFAULT_COLUMN_COUNT)
                ?: if (value.equals("true", ignoreCase = true)) 2 else ForkPreference.DEFAULT_COLUMN_COUNT

        internal fun parseTagFilter(value: String?): MutableSet<String> =
            value.orEmpty().split(',').filterTo(mutableSetOf()) { it.isNotEmpty() }
    }
}

private suspend fun SettingsRepository.save(name: String, value: String) = dataAccess.upsert(Preference(name, value))

suspend fun SettingsRepository.setLocalFilesSort(sortBy: SortBy) = save(ForkPreference.LOCAL_FILES_SORT, sortBy.name)
suspend fun SettingsRepository.toggleTagFilter(tagKey: String) = dataAccess.updateTagFilter(tagKey, toggle = true)
suspend fun SettingsRepository.selectTagFilter(tagKey: String) = dataAccess.updateTagFilter(tagKey, toggle = false)
suspend fun SettingsRepository.setExpandSectionReferences(expand: Boolean) =
    save(ForkPreference.EXPAND_SECTION_REFERENCES, expand.toString())
suspend fun SettingsRepository.setChordHints(show: Boolean) = save(ForkPreference.CHORD_HINTS, show.toString())
suspend fun SettingsRepository.setTabViewMode(mode: TabViewMode) = save(ForkPreference.TAB_VIEW_MODE, mode.name)
suspend fun SettingsRepository.setColumnCountDefault(count: Int) =
    save(ForkPreference.COLUMN_COUNT_DEFAULT, count.coerceAtLeast(ForkPreference.DEFAULT_COLUMN_COUNT).toString())
suspend fun SettingsRepository.setHideTabDetails(hide: Boolean) = save(ForkPreference.HIDE_TAB_DETAILS, hide.toString())
suspend fun SettingsRepository.setHeaderDiagrams(show: Boolean) = save(ForkPreference.HEADER_DIAGRAMS, show.toString())
suspend fun SettingsRepository.setHideBlankLines(hide: Boolean) = save(ForkPreference.HIDE_BLANK_LINES, hide.toString())
suspend fun SettingsRepository.setFullScreenLayout(fullScreen: Boolean) =
    save(ForkPreference.FULL_SCREEN_LAYOUT, fullScreen.toString())
suspend fun SettingsRepository.setFitToScreenOnOpen(fit: Boolean) =
    save(ForkPreference.FIT_TO_SCREEN_ON_OPEN, fit.toString())
suspend fun SettingsRepository.setClickSounds(play: Boolean) = save(ForkPreference.CLICK_SOUNDS, play.toString())
