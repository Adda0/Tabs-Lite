package com.gbros.tabslite.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.ForkSettings
import com.gbros.tabslite.data.SettingsRepository
import com.gbros.tabslite.data.setClickSounds
import com.gbros.tabslite.data.setFitToScreenOnOpen
import com.gbros.tabslite.data.setFullScreenLayout
import com.gbros.tabslite.ui.common.rememberFullScreenLayout
import kotlinx.coroutines.launch

/**
 * Switch between full-screen lists and tabs and upstream's adaptive layout
 */
@Composable
fun FullScreenLayoutSetting(settings: SettingsRepository, modifier: Modifier = Modifier) {
    val fullScreen = rememberFullScreenLayout(settings)
    val scope = rememberCoroutineScope()
    SwitchSetting(
        title = stringResource(R.string.app_setting_full_screen_layout),
        description = stringResource(R.string.app_setting_full_screen_layout_description),
        checked = fullScreen,
        onCheckedChange = { scope.launch { settings.setFullScreenLayout(it) } },
        modifier = modifier,
    )
}

/**
 * Whether each song opens at the largest text size that shows all of it
 */
@Composable
fun FitToScreenSetting(settings: SettingsRepository, modifier: Modifier = Modifier) {
    val setting = remember(settings) { settings.observe { it.fork.fitToScreenOnOpen } }
    val fit by setting.collectAsState(initial = ForkSettings().fitToScreenOnOpen)
    val scope = rememberCoroutineScope()
    SwitchSetting(
        title = stringResource(R.string.app_setting_fit_to_screen),
        description = stringResource(R.string.app_setting_fit_to_screen_description),
        checked = fit,
        onCheckedChange = { scope.launch { settings.setFitToScreenOnOpen(it) } },
        modifier = modifier,
    )
}

/**
 * Whether pressing a button plays the system's click sound
 */
@Composable
fun ClickSoundsSetting(settings: SettingsRepository, modifier: Modifier = Modifier) {
    val setting = remember(settings) { settings.observe { it.fork.clickSounds } }
    val play by setting.collectAsState(initial = ForkSettings().clickSounds)
    val scope = rememberCoroutineScope()
    SwitchSetting(
        title = stringResource(R.string.app_setting_click_sounds),
        description = stringResource(R.string.app_setting_click_sounds_description),
        checked = play,
        onCheckedChange = { scope.launch { settings.setClickSounds(it) } },
        modifier = modifier,
    )
}

@Composable
private fun SwitchSetting(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
