package com.gbros.tabslite.ui.common

/**
 * The ways a song list can be sorted
 */
enum class SortBy {
    DateAdded,
    Name,
    ArtistName,
    Popularity,
    LastPlayed,
    NotPlayedRecently,
    MostPlayed;

    // labels: SortByLabels.kt in the app
    companion object
}
