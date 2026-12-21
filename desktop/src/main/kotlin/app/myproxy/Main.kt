package app.myproxy

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.myproxy.bridge.BridgeClient
import app.myproxy.data.FlowRepository
import app.myproxy.ui.MyProxyTheme
import app.myproxy.ui.TrafficScreen
import app.myproxy.ui.TrafficStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

fun main() = application {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repository = FlowRepository()
    val bridgeClient = BridgeClient(scope)
    val stateHolder = TrafficStateHolder(repository, bridgeClient, scope)

    Window(
        onCloseRequest = {
            bridgeClient.stop()
            scope.cancel()
            exitApplication()
        },
        title = "MyProxy",
        state = rememberWindowState(width = 1180.dp, height = 760.dp),
    ) {
        val state by stateHolder.uiState.collectAsState()
        MyProxyTheme {
            TrafficScreen(
                state = state,
                onFilterChange = stateHolder::onFilterChange,
                onClear = stateHolder::onClear,
                onSelect = stateHolder::onSelect,
            )
        }
    }
}
