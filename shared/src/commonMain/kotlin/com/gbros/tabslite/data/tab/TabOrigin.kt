package com.gbros.tabslite.data.tab

import com.gbros.tabslite.utilities.SongSource
import com.gbros.tabslite.utilities.SongSources

const val LOCAL_EDIT_ACCESS_TYPE = "local_edit"
const val LOCAL_FILE_ACCESS_TYPE = "local_file"

sealed interface TabOrigin {
    data object LocalEdit : TabOrigin
    data object LocalAuthor : TabOrigin
    data object LocalFile : TabOrigin
    data object UltimateGuitar : TabOrigin
    data class Songbook(val source: SongSource) : TabOrigin
}

val Tab.origin: TabOrigin
    get() = when (tabAccessType) {
        LOCAL_EDIT_ACCESS_TYPE -> TabOrigin.LocalEdit
        Tab.LOCAL_AUTHOR_ACCESS_TYPE -> TabOrigin.LocalAuthor
        LOCAL_FILE_ACCESS_TYPE -> TabOrigin.LocalFile
        else -> SongSources.sourceOf(tabId)?.let { TabOrigin.Songbook(it.source) } ?: TabOrigin.UltimateGuitar
    }

/** Version-picker order: local edits, authored tabs, local files, Ultimate Guitar, then songbook sites. */
fun List<Tab>.sortedAsVersions(): List<Tab> = sortedWith(versionOrder)

/** Version-list order: device-only first, then most voted, keeping picker order for ties. */
fun List<Tab>.sortedAsVersionList(): List<Tab> = sortedWith(versionListOrder)

private val versionOrder = compareBy<Tab> {
    when (val origin = it.origin) {
        TabOrigin.LocalEdit -> 0
        TabOrigin.LocalAuthor -> 1
        TabOrigin.LocalFile -> 2
        TabOrigin.UltimateGuitar -> 3
        is TabOrigin.Songbook -> 4 + origin.source.ordinal
    }
}.thenBy { it.version }

private val versionListOrder = compareBy<Tab> { !it.isDeviceOnly }.thenByDescending { it.votes }.then(versionOrder)

/** The base label for a version, using labels from the caller wherever translation is needed. */
inline fun tabVersionLabel(tab: Tab, localOriginLabel: (TabOrigin) -> String, versionNumberLabel: (Int) -> String): String {
    val origin = tab.origin
    if (origin == TabOrigin.UltimateGuitar) return versionNumberLabel(tab.version)
    val name = if (origin is TabOrigin.Songbook) origin.source.siteName else localOriginLabel(origin)
    return if (tab.version > 0) "$name ${tab.version}" else name
}

/** Number repeated labels in display order: `Local file 1`, or `Version 1 (1)` after a digit. */
fun tabVersionLabels(labelsByTabId: Map<String, String>): Map<String, String> {
    val counts = labelsByTabId.values.groupingBy { it }.eachCount()
    val numbered = mutableMapOf<String, Int>()
    return labelsByTabId.mapValues { (_, label) ->
        if (counts.getValue(label) == 1) label else {
            val number = (numbered[label] ?: 0) + 1
            numbered[label] = number
            if (label.lastOrNull()?.isDigit() == true) "$label ($number)" else "$label $number"
        }
    }
}
