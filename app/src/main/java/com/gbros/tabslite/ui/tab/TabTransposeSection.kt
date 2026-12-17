package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.ui.theme.AppTheme

@Composable
fun TabTransposeSection(currentTransposition: Int, onTransposeResetClick: () -> Unit, onTransposeDownClick: () -> Unit, onTransposeUpClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        TabStepper(
            value = stringResource(R.string.tab_transpose, currentTransposition),
            decrease = R.string.tab_transpose_decrease,
            increase = R.string.tab_transpose_increase,
            onDecrease = onTransposeDownClick,
            onIncrease = onTransposeUpClick,
        )
        IconButton(onClick = onTransposeResetClick, enabled = currentTransposition != 0, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.tab_transpose_reset))
        }
    }
}

@Composable @Preview
private fun TabTransposeSectionPreview() {
    AppTheme {
        TabTransposeSection(currentTransposition = 0, {}, {}, {})
    }
}