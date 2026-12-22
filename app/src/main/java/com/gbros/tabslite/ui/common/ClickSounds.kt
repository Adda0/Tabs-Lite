package com.gbros.tabslite.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.SoundEffectOnInteraction
import com.gbros.tabslite.data.ForkSettings
import com.gbros.tabslite.data.SettingsRepository

/**
 * Let [content]'s buttons play the system's click sound only while the Click sounds setting is on
 */
@Composable
fun ClickSounds(settings: SettingsRepository, content: @Composable () -> Unit) {
    val setting = remember(settings) { settings.observe { it.fork.clickSounds } }
    val play by setting.collectAsState(initial = ForkSettings().clickSounds)
    ClickSounds(play = play, content = content)
}

/**
 * Let [content]'s buttons play the system's click sound only if [play]. Dialogs and menus opened
 * from [content] follow it too.
 */
@Composable
fun ClickSounds(play: Boolean, content: @Composable () -> Unit) = SoundEffectOnInteraction(enabled = play, content = content)
