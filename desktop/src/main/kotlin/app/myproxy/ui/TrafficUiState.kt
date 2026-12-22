package app.myproxy.ui

import app.myproxy.model.ConnectionState
import app.myproxy.model.HttpFlowItem

data class TrafficUiState(
    val connection: ConnectionState = ConnectionState.Disconnected,
    val filter: String = "",
    val flows: List<HttpFlowItem> = emptyList(),
    val visibleFlows: List<HttpFlowItem> = emptyList(),
    val selectedId: String? = null,
    val detailTab: Int = RESPONSE_TAB,
    val proxyMessage: String = "Starting proxy…",
    val selectedHost: String? = null,
    val pinnedHosts: List<String> = emptyList(),
    val hosts: List<HostCount> = emptyList(),
    val domainQuery: String = "",
) {
    val selected: HttpFlowItem?
        get() = flows.firstOrNull { it.id == selectedId }
}

data class HostCount(
    val host: String,
    val count: Int,
)
