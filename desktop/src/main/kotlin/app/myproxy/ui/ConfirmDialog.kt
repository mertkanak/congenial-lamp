package app.myproxy.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MyProxyColors.panelRaised,
        title = { Text(title, color = MyProxyColors.text) },
        text = { Text(message, color = MyProxyColors.muted) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirmLabel, color = MyProxyColors.danger) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MyProxyColors.text) } },
    )
}
