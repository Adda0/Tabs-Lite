package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.utilities.parseTags
import com.gbros.tabslite.utilities.tagKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTagsDialog(tags: List<String>, allTags: List<String>, onConfirm: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var edited by remember { mutableStateOf(tags) }
    var typed by remember { mutableStateOf("") }
    val add: () -> Unit = { edited = parseTags((edited + typed).joinToString(",")); typed = "" }
    val editedKeys = edited.map { tagKey(it) }.toSet()
    val suggestions = allTags.filter { tagKey(it) !in editedKeys && tagKey(it).contains(tagKey(typed)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.title_edit_tags_dialog)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (tag in edited) InputChip(selected = false, onClick = { edited -= tag }, label = { Text(tag) }, trailingIcon = {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.tab_remove_tag, tag), modifier = Modifier.size(InputChipDefaults.IconSize))
                    })
                }
                TextField(
                    value = typed,
                    onValueChange = { typed = it },
                    placeholder = { Text(stringResource(R.string.placeholder_new_tag)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    trailingIcon = { IconButton(onClick = add) { Icon(Icons.Default.Add, contentDescription = stringResource(R.string.tab_add_tag)) } },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (tag in suggestions) SuggestionChip(onClick = { edited = parseTags((edited + tag).joinToString(",")) }, label = { Text(tag) })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(edited); onDismiss() }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
