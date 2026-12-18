package com.gbros.tabslite.platform

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbros.tabslite.R
import com.gbros.tabslite.appContainer
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.ui.settings.songFolderLabel
import com.gbros.tabslite.utilities.SongSources
import com.gbros.tabslite.utilities.launchFilePicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

sealed interface SaveRequest {
    data class Single(val tabId: String) : SaveRequest
    data class Many(val tabs: List<Tab>) : SaveRequest
}

/**
 * Hosts one screen's file/folder picker and its result dialog. Every caller is in the same screen
 * scope, so no global callback survives navigation or another screen's disposal.
 */
@Composable
fun SaveSongMenuHost(content: @Composable (save: (SaveRequest) -> Unit) -> Unit) {
    content(rememberSaveSong())
}

/** [SaveSongMenuHost] without a content slot: the picker and dialogs, and the function that saves */
@Composable
fun rememberSaveSong(): (SaveRequest) -> Unit {
    val context = LocalContext.current
    val app = context.appContainer
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<SaveRequest?>(null) }
    var pendingId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingFolder by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val folders by app.localSongFiles.folders.collectAsStateWithLifecycle(initialValue = emptyList())

    fun save(folder: Uri) {
        val selected = request
        if (selected == null || busy) return
        busy = true
        scope.launch {
            message = try {
                when (selected) {
                    is SaveRequest.Single -> {
                        val tab = app.tabs.load(selected.tabId)
                        app.localSongFiles.saveSong(folder, tab, source(tab))
                        resources.getString(R.string.saved_song_file)
                    }
                    is SaveRequest.Many -> {
                        val tabs = mutableListOf<Tab>()
                        var downloadsFailed = 0
                        selected.tabs.forEach { tab ->
                            try {
                                tabs += if (tab.content.isBlank()) app.tabs.load(tab.tabId) else tab
                            } catch (ex: CancellationException) {
                                throw ex
                            } catch (_: Exception) {
                                downloadsFailed++
                            }
                        }
                        val result = app.localSongFiles.saveSongs(folder, tabs, ::source)
                        resources.getString(R.string.saved_playlist_files, result.saved, result.skipped, result.failed + downloadsFailed)
                    }
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (_: Exception) {
                resources.getString(R.string.save_song_file_failed)
            } finally {
                busy = false
                request = null
                pendingId = null
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) {
            pendingId?.let { id -> request = SaveRequest.Single(id); pendingId = null }
            save(folder)
        } else {
            request = null
            pendingId = null
        }
    }
    val start: (SaveRequest) -> Unit = { next ->
        if (!busy) {
            if (next is SaveRequest.Single) pendingId = next.tabId
            request = next
            when (folders.size) {
                0 -> picker.launchFilePicker(context, null)
                1 -> save(folders.single())
                else -> choosingFolder = true
            }
        }
    }
    if (choosingFolder) {
        AlertDialog(
            onDismissRequest = { choosingFolder = false; request = null; pendingId = null },
            title = { Text(stringResource(R.string.choose_song_folder)) },
            text = {
                Column {
                    folders.forEach { folder ->
                        TextButton(onClick = { choosingFolder = false; save(folder) }, modifier = Modifier.fillMaxWidth()) {
                            Text(songFolderLabel(folder))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { choosingFolder = false; request = null; pendingId = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
    message?.let {
        AlertDialog(onDismissRequest = { message = null }, text = { Text(it) }, confirmButton = {
            TextButton(onClick = { message = null }) { Text(stringResource(android.R.string.ok)) }
        })
    }
    return start
}

private fun source(tab: Tab): String = SongSources.pageUrl(tab.tabId)
    ?: if (tab.tabId.startsWith(Tab.UG_ID_PREFIX)) "ultimate-guitar.com tab ${tab.tabId.removePrefix(Tab.UG_ID_PREFIX)}, version ${tab.version}"
    else tab.versionDescription
