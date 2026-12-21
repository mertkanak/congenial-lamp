package app.myproxy.data

import app.myproxy.model.BridgeEvent
import app.myproxy.model.HttpFlowItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FlowRepository {
    private val _flows = MutableStateFlow<List<HttpFlowItem>>(emptyList())
    val flows: StateFlow<List<HttpFlowItem>> = _flows.asStateFlow()

    fun apply(event: BridgeEvent) {
        _flows.update { current ->
            val index = current.indexOfFirst { it.id == event.flowId }
            val existing = current.getOrNull(index) ?: HttpFlowItem(id = event.flowId)
            val updated = when (event) {
                is BridgeEvent.Request -> existing.copy(
                    method = event.method,
                    url = event.url,
                    host = event.host,
                    path = event.path,
                    mapped = existing.mapped || event.mapped,
                    requestHeaders = event.headers,
                    requestBody = event.body,
                )
                is BridgeEvent.Response -> existing.copy(
                    status = event.status,
                    durationMs = event.durationMs ?: existing.durationMs,
                    mapped = existing.mapped || event.mapped,
                    responseHeaders = event.headers,
                    responseBody = event.body,
                    responseReason = event.reason,
                    error = null,
                )
                is BridgeEvent.Failure -> existing.copy(
                    durationMs = event.durationMs ?: existing.durationMs,
                    mapped = existing.mapped || event.mapped,
                    error = event.message,
                )
            }
            if (index >= 0) {
                current.toMutableList().also { it[index] = updated }
            } else {
                listOf(updated) + current
            }
        }
    }

    fun clear() {
        _flows.value = emptyList()
    }
}
