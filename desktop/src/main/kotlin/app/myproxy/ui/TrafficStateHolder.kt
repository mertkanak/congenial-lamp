package app.myproxy.ui

import app.myproxy.bridge.BridgeClient
import app.myproxy.data.FlowRepository
import app.myproxy.data.PinnedHostStore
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
    private val pinnedHostStore: PinnedHostStore = PinnedHostStore(),
) {
    private val filter = MutableStateFlow("")
    private val selectedId = MutableStateFlow<String?>(null)
    private val detailTab = MutableStateFlow(0)
    private val selectedHost = MutableStateFlow<String?>(null)
    private val pinnedHosts = MutableStateFlow(pinnedHostStore.load())
    private val domainQuery = MutableStateFlow("")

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

    private val hostSelection = combine(selectedHost, pinnedHosts, domainQuery) { selected, pinned, query ->
        HostSelection(selected, pinned, query)
    }

    val uiState: StateFlow<TrafficUiState> = combine(baseState, proxyStatus, hostSelection) { state, proxy, hosts ->
        val visible = state.flows.filter { flow ->
            flow.matches(state.filter) &&
                (hosts.selected == null || flow.host.equals(hosts.selected, ignoreCase = true))
        }
        state.copy(
            proxyMessage = proxy.message,
            selectedHost = hosts.selected,
            pinnedHosts = hosts.pinned,
            domainQuery = hosts.query,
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

    fun onSelectHost(host: String?) {
        val selected = host?.takeIf { it.isNotBlank() }
        selectedHost.value = selected
        val current = repository.flows.value.firstOrNull { it.id == selectedId.value }
        if (selected != null && current != null && !current.host.equals(selected, ignoreCase = true)) {
            selectedId.value = null
        }
    }

    fun onDomainQueryChange(value: String) {
        domainQuery.value = value
    }

    fun onTogglePin(host: String) {
        val trimmed = host.trim()
        if (trimmed.isEmpty()) return
        val current = pinnedHosts.value
        val next = if (current.any { it.equals(trimmed, ignoreCase = true) }) {
            current.filterNot { it.equals(trimmed, ignoreCase = true) }
        } else {
            current + trimmed
        }
        pinnedHosts.value = next
        pinnedHostStore.save(next)
    }
}

private data class HostSelection(
    val selected: String?,
    val pinned: List<String>,
    val query: String,
)
