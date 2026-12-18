package com.gbros.tabslite.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gbros.tabslite.R
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabOrigin
import com.gbros.tabslite.data.tab.tabVersionLabel
import com.gbros.tabslite.data.tab.tabVersionLabels

/** Where a version came from, as shown to the user. */
@Composable
fun tabOriginLabel(origin: TabOrigin): String = when (origin) {
    TabOrigin.LocalEdit -> stringResource(R.string.tab_origin_local_edit)
    TabOrigin.LocalAuthor -> stringResource(R.string.tab_origin_local_author)
    TabOrigin.LocalFile -> stringResource(R.string.tab_origin_local_file)
    TabOrigin.UltimateGuitar -> "ultimate-guitar.com"
    is TabOrigin.Songbook -> origin.source.siteName
}

@Composable
fun tabVersionLabel(tab: Tab): String = tabVersionLabel(
    tab = tab,
    localOriginLabel = { tabOriginLabel(it) },
    versionNumberLabel = { stringResource(R.string.tab_version_number, it) },
)

/** Number repeated labels in display order, so identical versions remain distinguishable. */
@Composable
fun tabVersionLabels(tabs: List<Tab>): Map<String, String> =
    tabVersionLabels(tabs.associate { it.tabId to tabVersionLabel(it) })
