package com.gbros.tabslite.ui.settings

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbros.tabslite.R
import com.gbros.tabslite.platform.LocalSongFiles
import com.gbros.tabslite.utilities.launchFilePicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LocalSongSettings(files: LocalSongFiles) {
    val folders by files.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val rescanOnStart by files.rescansOnStart.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var imported by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
    fun runImport(action: suspend () -> Int) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                imported = action()
                failed = false
            } catch (ex: CancellationException) {
                throw ex
            } catch (_: Exception) {
                imported = null
                failed = true
            } finally {
                busy = false
            }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) runImport { files.addFolder(folder) }
    }

    Text(stringResource(R.string.local_song_folders), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
    folders.forEach { folder ->
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(songFolderLabel(folder), modifier = Modifier.weight(1f))
            TextButton(onClick = { runImport { files.removeFolder(folder) } }, enabled = !busy) {
                Text(stringResource(R.string.local_song_remove_folder))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { pick.launchFilePicker(context, null) }, enabled = !busy) { Text(stringResource(R.string.local_song_add_folder)) }
        if (folders.isNotEmpty()) {
            TextButton(onClick = { runImport(files::rescan) }, enabled = !busy) { Text(stringResource(R.string.local_song_rescan)) }
        }
    }
    if (busy) Text(stringResource(R.string.local_song_scanning))
    else if (failed) Text(stringResource(R.string.local_song_scan_failed), color = MaterialTheme.colorScheme.error)
    else imported?.let { Text(stringResource(R.string.local_song_scan_count, it)) }
    if (folders.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.local_song_rescan_start), modifier = Modifier.weight(1f))
            Switch(checked = rescanOnStart, onCheckedChange = { scope.launch { files.setRescanOnStart(it) } })
        }
    }
}

internal fun songFolderLabel(folder: Uri): String = DocumentsContract.getTreeDocumentId(folder).substringAfterLast('/').substringAfterLast(':')
    .ifEmpty { folder.authority.orEmpty() }
