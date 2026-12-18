package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.ForkPreference

data class TabLayoutUiState(
    val columnCount: Int = ForkPreference.DEFAULT_COLUMN_COUNT,
    val detailsHidden: Boolean = false,
    val headerDiagramsShown: Boolean = false,
    val blankLinesHidden: Boolean = false,
    val tempo: String = "",
    val rhythm: String = "",
)
