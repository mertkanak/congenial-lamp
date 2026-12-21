package app.myproxy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.myproxy.maplocal.MapLocalRule

@Composable
fun MapLocalScreen(
    state: MapLocalUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (MapLocalRule) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onDraftChange: (MapLocalDraft) -> Unit,
    onSaveDraft: () -> Unit,
    onCancelEdit: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Map Local", style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBack) { Text("Traffic") }
                Button(onClick = onAdd) { Text("Add rule") }
            }
        }
        Text(
            "Rules are written to ~/.myproxy/maplocal.json. The bridge reloads the file when its modification time changes.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        val draft = state.draft
        if (draft != null) {
            RuleEditor(draft, onDraftChange, onSaveDraft, onCancelEdit)
        } else if (state.rules.isEmpty()) {
            Text("No Map Local rules yet. Add one, or right-click a flow and choose Map Local.")
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.rules, key = { it.id }) { rule ->
                    RuleRow(rule, onEdit, onToggle, onDelete)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun RuleRow(
    rule: MapLocalRule,
    onEdit: (MapLocalRule) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Switch(checked = rule.enabled, onCheckedChange = { onToggle(rule.id, it) })
        Column(Modifier.weight(1f)) {
            Text(
                "${rule.method ?: "ANY"}  ${rule.urlPattern}",
                fontFamily = FontFamily.Monospace,
            )
            Text(
                "${rule.status}  ·  ${rule.filePath}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        OutlinedButton(onClick = { onEdit(rule) }) { Text("Edit") }
        OutlinedButton(onClick = { onDelete(rule.id) }) { Text("Delete") }
    }
}

@Composable
private fun RuleEditor(
    draft: MapLocalDraft,
    onDraftChange: (MapLocalDraft) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = draft.enabled, onCheckedChange = { onDraftChange(draft.copy(enabled = it)) })
            Text("Enabled")
        }
        OutlinedTextField(
            value = draft.method,
            onValueChange = { onDraftChange(draft.copy(method = it)) },
            label = { Text("Method (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = draft.urlPattern,
            onValueChange = { onDraftChange(draft.copy(urlPattern = it)) },
            label = { Text("URL pattern (glob)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = draft.status,
            onValueChange = { onDraftChange(draft.copy(status = it)) },
            label = { Text("Status") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = draft.headers,
            onValueChange = { onDraftChange(draft.copy(headers = it)) },
            label = { Text("Headers, one Name: value per line") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.filePath,
            onValueChange = { onDraftChange(draft.copy(filePath = it)) },
            label = { Text("File path") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSave) { Text("Save") }
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}
