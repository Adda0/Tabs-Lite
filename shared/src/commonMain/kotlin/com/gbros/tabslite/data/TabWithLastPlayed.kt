package com.gbros.tabslite.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.gbros.tabslite.data.tab.Tab

/** A distinct song from tonight's playlist, latest play first. */
data class TabWithLastPlayed(
    @Embedded val tab: Tab,
    @ColumnInfo(name = "last_played") val lastPlayed: Long,
)
