package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.tab.CapoSuggestion
import com.gbros.tabslite.data.tab.FavoriteKey

/** The chord key as written and the ways this song can be played. */
data class TabPlayingKeyUiState(
    val writtenKey: String = "",
    val writtenCapo: Int = 0,
    val capo: Int = 0,
    val favoriteKeys: List<FavoriteKey> = emptyList(),
    val originalTranspose: Int = 0,
    val suggestions: List<CapoSuggestion> = emptyList(),
)
