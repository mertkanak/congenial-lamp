package app.myproxy.ui

import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.myproxy.model.ConnectionState
import app.myproxy.model.HttpFlowItem

@Composable
fun TrafficScreen(
    state: TrafficUiState,
    onFilterChange: (String) -> Unit,
    onClear: () -> Unit,
    onSelect: (String) -> Unit,
    onOpenMapLocal: () -> Unit,
    onMapLocal: (String) -> Unit,
    onDetailTab: (Int) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopBar(state, onFilterChange, onClear, onOpenMapLocal)
        HorizontalDivider()
        Row(Modifier.fillMaxSize()) {
            FlowList(
                flows = state.visibleFlows,
                selectedId = state.selectedId,
                emptyMessage = emptyMessage(state),
                onSelect = onSelect,
                onMapLocal = onMapLocal,
                modifier = Modifier.weight(0.46f).fillMaxHeight(),
            )
            VerticalDivider()
            DetailPanel(
                flow = state.selected,
                tab = state.detailTab,
                onTabChange = onDetailTab,
                modifier = Modifier.weight(0.54f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun TopBar(
    state: TrafficUiState,
    onFilterChange: (String) -> Unit,
    onClear: () -> Unit,
    onOpenMapLocal: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("MyProxy", fontWeight = FontWeight.SemiBold)
        ConnectionBadge(state.connection)
        Text(
            state.proxyMessage,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        OutlinedTextField(
            value = state.filter,
            onValueChange = onFilterChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("Filter by method, host, path, or status") },
        )
        OutlinedButton(onClick = onOpenMapLocal) { Text("Map Local") }
        Button(onClick = onClear) { Text("Clear") }
    }
}

@Composable
private fun ConnectionBadge(connection: ConnectionState) {
    val (label, color) = when (connection) {
        ConnectionState.Connected -> "Connected" to MaterialTheme.colorScheme.primary
        ConnectionState.Connecting -> "Connecting" to MaterialTheme.colorScheme.onSurfaceVariant
        ConnectionState.Disconnected -> "Disconnected" to MaterialTheme.colorScheme.error
    }
    Text(label, color = color, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun FlowList(
    flows: List<HttpFlowItem>,
    selectedId: String?,
    emptyMessage: String,
    onSelect: (String) -> Unit,
    onMapLocal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            HeaderCell("Method", 72.dp)
            HeaderCell("Status", 64.dp)
            Text("Host / path", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            HeaderCell("Time", 72.dp)
        }
        HorizontalDivider()
        if (flows.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(flows, key = { it.id }) { flow ->
                    ContextMenuArea(
                        items = {
                            listOf(
                                ContextMenuItem("Map Local") {
                                    onSelect(flow.id)
                                    onMapLocal(flow.id)
                                },
                            )
                        },
                    ) {
                        FlowRow(flow, selected = flow.id == selectedId, onSelect = onSelect)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(text, modifier = Modifier.width(width), style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun FlowRow(flow: HttpFlowItem, selected: Boolean, onSelect: (String) -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .clickable { onSelect(flow.id) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(72.dp)) {
            Text(
                flow.method.ifBlank { "—" },
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            if (flow.mapped) {
                Text("mapped", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(
            flow.statusLabel,
            modifier = Modifier.width(64.dp),
            fontFamily = FontFamily.Monospace,
            color = statusColor(flow),
            maxLines = 1,
        )
        Column(Modifier.weight(1f)) {
            Text(flow.host.ifBlank { "—" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                flow.path.ifBlank { "—" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            flow.durationLabel,
            modifier = Modifier.width(72.dp),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun statusColor(flow: HttpFlowItem) = when {
    flow.error != null -> MaterialTheme.colorScheme.error
    flow.status == null -> MaterialTheme.colorScheme.onSurfaceVariant
    flow.status in 200..299 -> MaterialTheme.colorScheme.primary
    flow.status in 400..599 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurface
}

private fun emptyMessage(state: TrafficUiState): String = when {
    state.flows.isEmpty() && state.connection != ConnectionState.Connected ->
        state.proxyMessage.ifBlank { "Starting proxy…" }
    state.flows.isEmpty() ->
        "No flows yet. Browse in Safari, or use the Android emulator proxy 10.0.2.2:8080."
    state.visibleFlows.isEmpty() ->
        "No flows match this filter."
    else -> ""
}
