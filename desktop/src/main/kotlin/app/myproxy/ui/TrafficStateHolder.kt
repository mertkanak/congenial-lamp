package app.myproxy.ui

import app.myproxy.bridge.BridgeClient
import app.myproxy.data.FlowRepository
import app.myproxy.model.ConnectionState
import app.myproxy.runtime.ProxyRuntimeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrafficStateHolder(
    private val repository: FlowRepository,
    private val bridgeClient: BridgeClient,
    private val proxyStatus: StateFlow<ProxyRuntimeStatus>,
    scope: CoroutineScope,
) {
    private val filter = MutableStateFlow("")
    private val selectedId = MutableStateFlow<String?>(null)
    private val detailTab = MutableStateFlow(0)
    private val pinnedHost = MutableStateFlow<String?>(null)

    private val baseState = combine(
        repository.flows,
        bridgeClient.connection,
        filter,
        selectedId,
        detailTab,
    ) { flows, connection, query, selected, tab ->
        TrafficUiState(
            connection = connection,
            filter = query,
            flows = flows,
            visibleFlows = flows.filter { it.matches(query) },
            selectedId = selected?.takeIf { id -> flows.any { it.id == id } },
            detailTab = tab,
            hosts = flows
                .map { it.host }
                .filter { it.isNotBlank() }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedBy { it.key.lowercase() }
                .map { HostCount(it.key, it.value) },
        )
    }

    val uiState: StateFlow<TrafficUiState> = combine(baseState, proxyStatus, pinnedHost) { state, proxy, pinned ->
        val visible = state.flows.filter { flow ->
            flow.matches(state.filter) && (pinned == null || flow.host.equals(pinned, ignoreCase = true))
        }
        state.copy(
            proxyMessage = proxy.message,
            pinnedHost = pinned,
            visibleFlows = visible,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = TrafficUiState(connection = ConnectionState.Disconnected),
    )

    init {
        scope.launch {
            bridgeClient.events.collect { repository.apply(it) }
        }
        bridgeClient.start()
    }

    fun onFilterChange(value: String) {
        filter.value = value
    }

    fun onClear() {
        repository.clear()
        selectedId.value = null
        detailTab.value = 0
    }

    fun onSelect(id: String) {
        if (selectedId.value != id) detailTab.value = 0
        selectedId.value = id
    }

    fun onDetailTab(tab: Int) {
        detailTab.value = tab
    }

    fun onPinHost(host: String?) {
        val pinned = host?.takeIf { it.isNotBlank() }
        pinnedHost.value = pinned
        val selected = repository.flows.value.firstOrNull { it.id == selectedId.value }
        if (pinned != null && selected != null && !selected.host.equals(pinned, ignoreCase = true)) {
            selectedId.value = null
        }
    }
}
