package com.github.avbox.osc.ui.page

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal const val StatementVersion = 2

@Composable
internal fun DisclaimerDialog(required: Boolean = false, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!required) onDismiss() },
        title = { Text("L-HD 开源及使用声明 · v$StatementVersion") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                androidx.compose.ui.res.stringResource(com.github.avbox.osc.R.string.settings_about_disclaimer)
                    .split("\n\n").forEach { paragraph ->
                        Text(paragraph, style = if (paragraph.length < 16) MaterialTheme.typography.titleSmall
                            else MaterialTheme.typography.bodyMedium)
                    }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("确定") } }
    )
}
