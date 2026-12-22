package app.myproxy.ui

import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myproxy.model.ConnectionState
import app.myproxy.model.HttpFlowItem
import app.myproxy.model.toCurl

@Composable
fun TrafficScreen(
    state: TrafficUiState,
    onFilterChange: (String) -> Unit,
    onClear: () -> Unit,
    onSelect: (String) -> Unit,
    onOpenMapLocal: () -> Unit,
    onOpenSetup: () -> Unit,
    onMapLocal: (String) -> Unit,
    onDetailTab: (Int) -> Unit,
    onSelectHost: (String?) -> Unit,
    onTogglePin: (String) -> Unit,
    onDomainQueryChange: (String) -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        ConfirmDialog(
            title = "Clear traffic?",
            message = "This removes all ${state.flows.size} captured requests. It cannot be undone.",
            confirmLabel = "Clear",
            onConfirm = onClear,
            onDismiss = { confirmClear = false },
        )
    }
    Column(Modifier.fillMaxSize().background(MyProxyColors.bg)) {
        Toolbar(state, onFilterChange, { if (state.flows.isNotEmpty()) confirmClear = true }, onOpenMapLocal, onOpenSetup)
        HorizontalDivider(color = MyProxyColors.line)
        Row(Modifier.weight(1f).fillMaxWidth()) {
            DomainSidebar(
                state = state,
                onSelectHost = onSelectHost,
                onTogglePin = onTogglePin,
                onDomainQueryChange = onDomainQueryChange,
                modifier = Modifier.width(240.dp).fillMaxHeight(),
            )
            VerticalDivider(color = MyProxyColors.line)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                FlowTable(
                    flows = state.visibleFlows,
                    selectedId = state.selectedId,
                    pinnedHosts = state.pinnedHosts,
                    emptyTitle = emptyTitle(state),
                    emptyHint = emptyHint(state),
                    onSelect = onSelect,
                    onMapLocal = onMapLocal,
                    onSelectHost = onSelectHost,
                    onTogglePin = onTogglePin,
                    modifier = Modifier.weight(0.45f).fillMaxWidth(),
                )
                HorizontalDivider(color = MyProxyColors.line)
                DetailPanel(
                    flow = state.selected,
                    tab = state.detailTab,
                    onTabChange = onDetailTab,
                    modifier = Modifier.weight(0.55f).fillMaxWidth(),
                )
            }
        }
        HorizontalDivider(color = MyProxyColors.line)
        StatusBar(state)
    }
}

@Composable
private fun Toolbar(
    state: TrafficUiState,
    onFilterChange: (String) -> Unit,
    onClear: () -> Unit,
    onOpenMapLocal: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(MyProxyColors.panel).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("MyProxy", color = MyProxyColors.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        StatusPill(state.connection)
        SearchField(
            value = state.filter,
            onValueChange = onFilterChange,
            modifier = Modifier.weight(1f),
        )
        ToolbarButton("HTTPS & Android", onOpenSetup)
        ToolbarButton("Map Local", onOpenMapLocal)
        ToolbarButton("Clear", onClear, emphasis = true)
    }
}

@Composable
private fun StatusPill(connection: ConnectionState) {
    val (label, color) = when (connection) {
        ConnectionState.Connected -> "Live" to MyProxyColors.ok
        ConnectionState.Connecting -> "Starting" to MyProxyColors.warn
        ConnectionState.Disconnected -> "Offline" to MyProxyColors.danger
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.width(7.dp).height(7.dp).clip(RoundedCornerShape(99.dp)).background(color))
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Filter host, path, method, status",
) {
    val textStyle = TextStyle(
        color = MyProxyColors.text,
        fontSize = 13.sp,
        lineHeight = 16.sp,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        cursorBrush = SolidColor(MyProxyColors.accent),
        textStyle = textStyle,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MyProxyColors.bg)
            .border(1.dp, MyProxyColors.line, RoundedCornerShape(8.dp)),
        decorationBox = { inner ->
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        color = MyProxyColors.muted,
                        style = textStyle.copy(color = MyProxyColors.muted),
                    )
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    inner()
                }
            }
        },
    )
}

@Composable
private fun ToolbarButton(label: String, onClick: () -> Unit, emphasis: Boolean = false) {
    val bg = if (emphasis) MyProxyColors.accent else MyProxyColors.panelRaised
    val fg = if (emphasis) Color(0xFF06201C) else MyProxyColors.text
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DomainSidebar(
    state: TrafficUiState,
    onSelectHost: (String?) -> Unit,
    onTogglePin: (String) -> Unit,
    onDomainQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val query = state.domainQuery.trim()
    val counts = state.hosts.associate { it.host.lowercase() to it.count }
    val pinned = state.pinnedHosts.filter { query.isEmpty() || it.contains(query, ignoreCase = true) }
    val others = state.hosts.filter { host ->
        state.pinnedHosts.none { it.equals(host.host, ignoreCase = true) } &&
            (query.isEmpty() || host.host.contains(query, ignoreCase = true))
    }
    Column(modifier.background(MyProxyColors.panel)) {
        Text(
            "DOMAINS",
            color = MyProxyColors.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
        )
        SearchField(
            value = state.domainQuery,
            onValueChange = onDomainQueryChange,
            placeholder = "Find a domain",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
        )
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                DomainRow(
                    label = "All Requests",
                    count = state.flows.size,
                    selected = state.selectedHost == null,
                    pinned = false,
                    showPin = false,
                    onClick = { onSelectHost(null) },
                    onTogglePin = {},
                )
            }
            if (pinned.isNotEmpty()) {
                item { SidebarLabel("PINNED") }
                items(pinned, key = { "pin-$it" }) { host ->
                    DomainRow(
                        label = host,
                        count = counts[host.lowercase()] ?: 0,
                        selected = state.selectedHost.equals(host, ignoreCase = true),
                        pinned = true,
                        showPin = true,
                        onClick = { onSelectHost(host) },
                        onTogglePin = { onTogglePin(host) },
                    )
                }
            }
            if (others.isNotEmpty()) {
                item { SidebarLabel("ALL DOMAINS") }
            }
            items(others, key = { it.host }) { host ->
                DomainRow(
                    label = host.host,
                    count = host.count,
                    selected = state.selectedHost.equals(host.host, ignoreCase = true),
                    pinned = false,
                    showPin = true,
                    onClick = { onSelectHost(host.host) },
                    onTogglePin = { onTogglePin(host.host) },
                )
            }
        }
    }
}

@Composable
private fun SidebarLabel(text: String) {
    Text(
        text,
        color = MyProxyColors.muted,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
    )
}

@Composable
private fun DomainRow(
    label: String,
    count: Int,
    selected: Boolean,
    pinned: Boolean,
    showPin: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MyProxyColors.accentDim else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = if (selected) MyProxyColors.accent else MyProxyColors.text,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(count.toString(), color = MyProxyColors.muted, fontSize = 11.sp, fontFamily = Mono)
        if (showPin) {
            Text(
                if (pinned) "Unpin" else "Pin",
                color = if (pinned) MyProxyColors.accent else MyProxyColors.muted,
                fontSize = 11.sp,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clickable(onClick = onTogglePin),
            )
        }
    }
}

@Composable
private fun FlowTable(
    flows: List<HttpFlowItem>,
    selectedId: String?,
    pinnedHosts: List<String>,
    emptyTitle: String,
    emptyHint: String,
    onSelect: (String) -> Unit,
    onMapLocal: (String) -> Unit,
    onSelectHost: (String?) -> Unit,
    onTogglePin: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    Column(modifier.background(MyProxyColors.bg)) {
        Row(
            Modifier.fillMaxWidth().background(MyProxyColors.panel).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderLabel("Method", 78.dp)
            HeaderLabel("Status", 64.dp)
            Text("Request", modifier = Modifier.weight(1f), color = MyProxyColors.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            HeaderLabel("Size", 64.dp)
            HeaderLabel("Time", 64.dp)
        }
        HorizontalDivider(color = MyProxyColors.line)
        if (flows.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(emptyTitle, color = MyProxyColors.text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(emptyHint, color = MyProxyColors.muted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(flows, key = { it.id }) { flow ->
                    ContextMenuArea(
                        items = {
                            buildList {
                                add(ContextMenuItem("Copy URL") { clipboard.setText(AnnotatedString(flow.url)) })
                                add(ContextMenuItem("Copy as cURL") { clipboard.setText(AnnotatedString(flow.toCurl())) })
                                add(
                                    ContextMenuItem("Map Local") {
                                        onSelect(flow.id)
                                        onMapLocal(flow.id)
                                    },
                                )
                                if (flow.host.isNotBlank()) {
                                    val pinned = pinnedHosts.any { it.equals(flow.host, ignoreCase = true) }
                                    add(
                                        ContextMenuItem(if (pinned) "Unpin host" else "Pin host") {
                                            onTogglePin(flow.host)
                                        },
                                    )
                                    add(
                                        ContextMenuItem("Show only this host") {
                                            onSelectHost(flow.host)
                                        },
                                    )
                                }
                            }
                        },
                    ) {
                        FlowRow(flow, selected = flow.id == selectedId, onSelect = onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderLabel(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(text, modifier = Modifier.width(width), color = MyProxyColors.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun FlowRow(flow: HttpFlowItem, selected: Boolean, onSelect: (String) -> Unit) {
    val background = if (selected) MyProxyColors.accentDim else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .clickable { onSelect(flow.id) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(78.dp)) {
            Text(
                flow.method.ifBlank { "—" },
                color = methodColor(flow.method),
                fontFamily = Mono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
            )
            if (flow.mapped) {
                Text("MAPPED", color = MyProxyColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            flow.statusLabel,
            modifier = Modifier.width(64.dp),
            color = statusColor(flow),
            fontFamily = Mono,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
        )
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(flow.host.ifBlank { "—" }, color = MyProxyColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
            Text(
                flow.path.ifBlank { "—" },
                color = MyProxyColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = Mono,
                fontSize = 12.sp,
            )
        }
        Text(flow.sizeLabel, modifier = Modifier.width(64.dp), color = MyProxyColors.muted, fontFamily = Mono, fontSize = 12.sp)
        Text(flow.durationLabel, modifier = Modifier.width(64.dp), color = MyProxyColors.muted, fontFamily = Mono, fontSize = 12.sp)
    }
    HorizontalDivider(color = MyProxyColors.line.copy(alpha = 0.7f))
}

@Composable
private fun StatusBar(state: TrafficUiState) {
    Row(
        Modifier.fillMaxWidth().background(MyProxyColors.panel).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("${state.visibleFlows.size} shown", color = MyProxyColors.muted, fontSize = 12.sp)
        Text("${state.flows.size} captured", color = MyProxyColors.muted, fontSize = 12.sp)
        state.selectedHost?.let { Text("Showing $it", color = MyProxyColors.accent, fontSize = 12.sp) }
        Text(state.proxyMessage, color = MyProxyColors.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun statusColor(flow: HttpFlowItem): Color = when {
    flow.error != null -> MyProxyColors.danger
    flow.status == null -> MyProxyColors.muted
    flow.status in 200..299 -> MyProxyColors.ok
    flow.status in 300..399 -> MyProxyColors.warn
    flow.status in 400..599 -> MyProxyColors.danger
    else -> MyProxyColors.text
}

private fun emptyTitle(state: TrafficUiState): String = when {
    state.flows.isEmpty() && state.connection != ConnectionState.Connected -> "Waiting for traffic"
    state.flows.isEmpty() -> "No requests yet"
    state.selectedHost != null -> "No requests for ${state.selectedHost}"
    else -> "No matches"
}

private fun emptyHint(state: TrafficUiState): String = when {
    state.flows.isEmpty() && state.connection != ConnectionState.Connected -> state.proxyMessage
    state.flows.isEmpty() -> "Open a browser, or connect an emulator from HTTPS & Android."
    state.selectedHost != null -> "Choose All Requests to see the rest of the capture."
    else -> "Try a shorter host, path, or status."
}
