package app.myproxy.ui

import app.myproxy.model.ConnectionState
import app.myproxy.model.HttpFlowItem

data class TrafficUiState(
    val connection: ConnectionState = ConnectionState.Disconnected,
    val filter: String = "",
    val flows: List<HttpFlowItem> = emptyList(),
    val visibleFlows: List<HttpFlowItem> = emptyList(),
    val selectedId: String? = null,
    val detailTab: Int = 0,
    val proxyMessage: String = "Starting proxy…",
    val pinnedHost: String? = null,
    val hosts: List<HostCount> = emptyList(),
) {
    val selected: HttpFlowItem?
        get() = flows.firstOrNull { it.id == selectedId }
}

data class HostCount(
    val host: String,
    val count: Int,
)
