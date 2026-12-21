package app.myproxy.ui

import app.myproxy.bridge.BridgeClient
import app.myproxy.data.FlowRepository
import app.myproxy.model.ConnectionState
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
    scope: CoroutineScope,
) {
    private val filter = MutableStateFlow("")
    private val selectedId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TrafficUiState> = combine(
        repository.flows,
        bridgeClient.connection,
        filter,
        selectedId,
    ) { flows, connection, query, selected ->
        val visible = flows.filter { it.matches(query) }
        val selectedStillVisible = selected != null && flows.any { it.id == selected }
        TrafficUiState(
            connection = connection,
            filter = query,
            flows = flows,
            visibleFlows = visible,
            selectedId = if (selectedStillVisible) selected else null,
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
    }

    fun onSelect(id: String) {
        selectedId.value = id
    }
}
