package com.gbros.tabslite.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gbros.tabslite.R
import java.text.DateFormat
import java.util.Date

/** Android's device-owned song library and the songs played on it tonight. */
@Composable
fun LocalFilesHomePage(
    state: HomeUiState,
    tonight: Boolean,
    onNavigateToTab: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onSaveTonight: (String) -> Unit,
) {
    val list = if (tonight) state.tonight else state.localFiles
    Column {
        if (tonight) {
            val title = stringResource(R.string.title_tonight_playlist, DateFormat.getDateInstance(DateFormat.SHORT).format(Date()))
            Button(
                onClick = { onSaveTonight(title) },
                enabled = list.songs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary),
            ) { Text(stringResource(R.string.action_save_tonight_as_playlist)) }
        }
        SongListView(
            songs = list.songs,
            isLoading = list.isLoading,
            emptyListText = stringResource(if (tonight) R.string.empty_tonight else R.string.empty_local_files),
            onNavigateToTab = onNavigateToTab,
            playCounts = state.playCounts,
            lastPlayed = state.lastPlayed,
            tags = state.availableTags,
            selectedTags = state.selectedTags,
            onToggleTag = onToggleTag,
        )
    }
}
