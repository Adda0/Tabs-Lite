package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.Preference

data class TabLayoutUiState(
    val columnCount: Int = Preference.DEFAULT_COLUMN_COUNT,
    val detailsHidden: Boolean = false,
    val headerDiagramsShown: Boolean = false,
    val blankLinesHidden: Boolean = false,
    val tempo: String = "",
    val rhythm: String = "",
)
