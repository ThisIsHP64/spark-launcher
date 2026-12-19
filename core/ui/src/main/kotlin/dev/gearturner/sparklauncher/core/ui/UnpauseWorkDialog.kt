package dev.gearturner.sparklauncher.core.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.gearturner.sparklauncher.core.design.SparkTokens

/** asked when a paused work app is tapped, since opening it cannot work until the profile is back */
@Composable
fun UnpauseWorkDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // the same color as the choice dialogs, so every launcher dialog reads as one family
        containerColor = SparkTokens.PageColor,
        title = { Text(stringResource(R.string.ui_unpause_title)) },
        text = { Text(stringResource(R.string.ui_unpause_body)) },
        // dialog actions are text buttons, with the confirming one at the trailing edge
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.ui_unpause)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}
