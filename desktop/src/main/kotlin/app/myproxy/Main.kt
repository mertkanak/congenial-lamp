package app.myproxy

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.myproxy.bridge.BridgeClient
import app.myproxy.data.FlowRepository
import app.myproxy.maplocal.MapLocalStore
import app.myproxy.ui.MapLocalScreen
import app.myproxy.ui.MapLocalStateHolder
import app.myproxy.ui.MyProxyTheme
import app.myproxy.runtime.ProxyRuntime
import app.myproxy.ui.TrafficScreen
import app.myproxy.ui.TrafficStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

private enum class Screen { Traffic, MapLocal }

fun main() = application {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repository = FlowRepository()
    val bridgeClient = BridgeClient(scope)
    val mapLocal = MapLocalStateHolder(MapLocalStore())
    val proxyRuntime = ProxyRuntime()
    val traffic = TrafficStateHolder(repository, bridgeClient, proxyRuntime.status, scope)
    Thread({ proxyRuntime.start() }, "myproxy-runtime").apply { isDaemon = true }.start()

    Window(
        onCloseRequest = {
            proxyRuntime.stop()
            bridgeClient.stop()
            scope.cancel()
            exitApplication()
        },
        title = "MyProxy",
        state = rememberWindowState(width = 1360.dp, height = 860.dp),
    ) {
        var screen by remember { mutableStateOf(Screen.Traffic) }
        val trafficState by traffic.uiState.collectAsState()
        val mapLocalState by mapLocal.uiState.collectAsState()
        MyProxyTheme {
            when (screen) {
                Screen.Traffic -> TrafficScreen(
                    state = trafficState,
                    onFilterChange = traffic::onFilterChange,
                    onClear = traffic::onClear,
                    onSelect = traffic::onSelect,
                    onOpenMapLocal = {
                        mapLocal.reload()
                        screen = Screen.MapLocal
                    },
                    onDetailTab = traffic::onDetailTab,
                    onSelectHost = traffic::onSelectHost,
                    onTogglePin = traffic::onTogglePin,
                    onDomainQueryChange = traffic::onDomainQueryChange,
                    onMapLocal = { id ->
                        val flow = trafficState.flows.firstOrNull { it.id == id }
                        if (flow != null) {
                            mapLocal.startFromFlow(flow)
                            screen = Screen.MapLocal
                        }
                    },
                )
                Screen.MapLocal -> MapLocalScreen(
                    state = mapLocalState,
                    onBack = { screen = Screen.Traffic },
                    onAdd = mapLocal::onAdd,
                    onEdit = mapLocal::onEdit,
                    onToggle = mapLocal::onToggle,
                    onDelete = mapLocal::onDelete,
                    onDraftChange = mapLocal::onDraftChange,
                    onSaveDraft = mapLocal::onSaveDraft,
                    onCancelEdit = mapLocal::onCancelEdit,
                )
            }
        }
    }
}
