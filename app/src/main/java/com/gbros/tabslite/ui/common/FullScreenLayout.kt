package com.gbros.tabslite.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import com.gbros.tabslite.data.ForkSettings
import com.gbros.tabslite.data.SettingsRepository

/**
 * Whether song lists and tabs each fill the window, as in the fork's earlier versions, instead of
 * upstream's adaptive layout (a tab beside its list, a navigation rail, lists narrowed to
 * [ListMaxWidth]). False outside the app's root, so previews and screen tests keep upstream's layout.
 */
val LocalFullScreenLayout = compositionLocalOf { false }

/**
 * How wide song lists get: the whole window in the full-screen layout, else [ListMaxWidth]
 */
@Composable
fun listMaxWidth(): Dp = if (LocalFullScreenLayout.current) Dp.Infinity else ListMaxWidth

/**
 * The user's layout setting, full screen until it has loaded
 */
@Composable
fun rememberFullScreenLayout(settings: SettingsRepository): Boolean {
    val setting = remember(settings) { settings.observe { it.fork.fullScreenLayout } }
    return setting.collectAsState(initial = ForkSettings().fullScreenLayout).value
}
