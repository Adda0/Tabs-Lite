package com.gbros.tabslite.testing

import com.gbros.tabslite.ui.common.SortBy
import com.gbros.tabslite.data.tab.CapoSuggestion
import com.gbros.tabslite.data.tab.FavoriteKey
import com.gbros.tabslite.data.tab.TabViewMode

// The fork's actions on the screens of TestScreens.kt

fun TestHomeScreen.sortLocalFiles(sortBy: SortBy) = viewModel.sortLocalFiles(sortBy)

fun TestHomeScreen.toggleTag(tag: String) = viewModel.toggleTagFilter(tag)

fun TestHomeScreen.saveTonight(title: String) = viewModel.saveTonightAsPlaylist(title)

fun TestTabScreen.selectTabViewMode(mode: TabViewMode) = viewModel.fork.onTabViewModeSelected(mode)

fun TestTabScreen.setChordHints(show: Boolean) = viewModel.fork.onChordHintsToggled(show)

fun TestTabScreen.resetPlayingKey() = viewModel.onTransposeResetClick()

fun TestTabScreen.stepCapo(up: Boolean, keepKey: Boolean) = viewModel.fork.onCapoStep(up, keepKey)

fun TestTabScreen.toggleFavoriteKey() = viewModel.fork.onToggleFavoriteKey()

fun TestTabScreen.selectFavoriteKey(key: FavoriteKey) = viewModel.fork.onSelectFavoriteKey(key)

fun TestTabScreen.selectOriginalKey() = viewModel.fork.onTransposeToOriginalClick()

fun TestTabScreen.selectCapoSuggestion(suggestion: CapoSuggestion) = viewModel.fork.onCapoSuggestionClick(suggestion)

fun TestTabScreen.resetAutoscroll() = viewModel.onAutoscrollResetClick()

fun TestTabScreen.setAutoscrollSpeed(position: Float) {
    viewModel.onAutoscrollSliderValueChange(position)
    viewModel.onAutoscrollSliderValueChangeFinished()
}
