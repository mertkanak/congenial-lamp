package app.myproxy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var deleting by remember { mutableStateOf<MapLocalRule?>(null) }
    deleting?.let { rule ->
        ConfirmDialog(
            title = "Delete rule?",
            message = "Requests to ${rule.urlPattern} will reach the real server again.",
            confirmLabel = "Delete",
            onConfirm = { onDelete(rule.id) },
            onDismiss = { deleting = null },
        )
    }
    Column(Modifier.fillMaxSize().background(MyProxyColors.bg)) {
        Row(
            Modifier.fillMaxWidth().background(MyProxyColors.panel).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Map Local", color = MyProxyColors.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("Edit the response here. Matching requests get this status, headers, and body.", color = MyProxyColors.muted, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction("Traffic", onClick = onBack)
                SmallAction("Add rule", emphasis = true, onClick = onAdd)
            }
        }
        HorizontalDivider(color = MyProxyColors.line)
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.error?.let { Text(it, color = MyProxyColors.danger, fontSize = 13.sp) }
            state.notice?.let { Text(it, color = MyProxyColors.accent, fontSize = 13.sp) }
            val draft = state.draft
            when {
                draft != null -> RuleEditor(draft, onDraftChange, onSaveDraft, onCancelEdit)
                state.rules.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No rules yet", color = MyProxyColors.text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    Text(
                        "Create one here, or right-click a request and choose Map Local.",
                        color = MyProxyColors.muted,
                        fontSize = 13.sp,
                    )
                    SmallAction("Create rule", emphasis = true, onClick = onAdd)
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.rules, key = { it.id }) { rule ->
                        RuleCard(rule, onEdit, onToggle, onDelete = { deleting = rule })
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleCard(
    rule: MapLocalRule,
    onEdit: (MapLocalRule) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MyProxyColors.panel)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Switch(checked = rule.enabled, onCheckedChange = { onToggle(rule.id, it) })
        Column(Modifier.weight(1f)) {
            Text(
                "${rule.method ?: "ANY"}   ${rule.urlPattern}",
                color = MyProxyColors.text,
                fontFamily = Mono,
                fontSize = 13.sp,
            )
            Text(
                "Returns ${rule.status}",
                color = MyProxyColors.muted,
                fontSize = 12.sp,
            )
        }
        SmallAction("Edit") { onEdit(rule) }
        SmallAction("Delete", onClick = onDelete)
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
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MyProxyColors.panel)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = draft.enabled, onCheckedChange = { onDraftChange(draft.copy(enabled = it)) })
            Text("Enabled", color = MyProxyColors.text)
        }
        Field("Method, optional", draft.method) { onDraftChange(draft.copy(method = it)) }
        Field("URL pattern", draft.urlPattern) { onDraftChange(draft.copy(urlPattern = it)) }
        Field("Status", draft.status) { onDraftChange(draft.copy(status = it)) }
        Field("Headers, one Name: value per line", draft.headers, singleLine = false) { onDraftChange(draft.copy(headers = it)) }
        Field("Response body", draft.body, singleLine = false, minLines = 10) { onDraftChange(draft.copy(body = it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallAction("Save", emphasis = true, onClick = onSave)
            SmallAction("Cancel", onClick = onCancel)
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    singleLine: Boolean = true,
    minLines: Int = 1,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
    )
}

@Composable
private fun SmallAction(label: String, emphasis: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        color = if (emphasis) ColorAccentOn else MyProxyColors.text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (emphasis) MyProxyColors.accent else MyProxyColors.panelRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

private val ColorAccentOn = androidx.compose.ui.graphics.Color(0xFF06201C)
