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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.SettingsRepository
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .toggleable(value = fullScreen, role = Role.Switch) { scope.launch { settings.setFullScreenLayout(it) } },
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.app_setting_full_screen_layout), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.app_setting_full_screen_layout_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = fullScreen, onCheckedChange = null)
    }
}
