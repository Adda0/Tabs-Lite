package com.gbros.tabslite.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import com.gbros.tabslite.AppContainer
import com.gbros.tabslite.R
import com.gbros.tabslite.data.InstanceDataExport
import com.gbros.tabslite.utilities.ErrorReports
import com.gbros.tabslite.utilities.launchFilePicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Android's file picker and result dialog for the shared app-data snapshot. */
@Composable
fun appDataExport(appContainer: AppContainer): AppDataExport {
    val context = LocalContext.current
    var result by remember { mutableStateOf<Result<Unit>?>(null) }
    val scope = rememberCoroutineScope()
    val launcher = if (LocalInspectionMode.current) null else rememberLauncherForActivityResult(CreateAppDataFile()) { destination ->
        if (destination == null) return@rememberLauncherForActivityResult
        scope.launch {
            result = runCatching {
                val data = InstanceDataExport.fromDatabase(appContainer.database).encode()
                withContext(Dispatchers.IO) { appContainer.documents.write(destination.toString(), data.encodeToByteArray()) }
            }.onFailure { ex ->
                if (ex is CancellationException) throw ex
                ErrorReports.unexpected(TAG, "Unexpected error during app data export: ${ex.message}", ex, "app_data.export")
            }
        }
    }
    result?.let {
        val success = it.isSuccess
        AlertDialog(
            onDismissRequest = { result = null },
            text = { Text(stringResource(if (success) R.string.message_app_data_export_success else R.string.message_app_data_export_unexpected_error)) },
            confirmButton = {
                TextButton(onClick = { result = null }) {
                    Text(stringResource(R.string.generic_action_ok))
                }
            },
        )
    }
    return remember { AppDataExport { launcher?.launchFilePicker(context, InstanceDataExport.FILE_NAME) } }
}

fun interface AppDataExport {
    fun launch()
}

private class CreateAppDataFile : ActivityResultContracts.CreateDocument("application/json") {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).addCategory(Intent.CATEGORY_OPENABLE)
}

private const val TAG = "AppDataExport"
