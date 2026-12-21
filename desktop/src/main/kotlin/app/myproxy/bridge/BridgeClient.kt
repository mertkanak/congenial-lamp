package app.myproxy.bridge

import app.myproxy.model.BridgeEvent
import app.myproxy.model.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.min

class BridgeClient(
    private val scope: CoroutineScope,
    private val host: String = "127.0.0.1",
    private val port: Int = 9999,
) {
    private val _events = MutableSharedFlow<BridgeEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<BridgeEvent> = _events.asSharedFlow()

    private val _connection = MutableStateFlow(ConnectionState.Disconnected)
    val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            var backoffMs = 500L
            while (isActive) {
                _connection.value = ConnectionState.Connecting
                val connected = readUntilClosed()
                _connection.value = ConnectionState.Disconnected
                if (!isActive) break
                if (connected) backoffMs = 500L
                delay(backoffMs)
                backoffMs = min(backoffMs * 2, 8_000L)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _connection.value = ConnectionState.Disconnected
    }

    private suspend fun readUntilClosed(): Boolean = withContext(Dispatchers.IO) {
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(host, port), 1_500)
            socket.soTimeout = 0
            _connection.value = ConnectionState.Connected
            BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8)).use { reader ->
                while (scope.isActive) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    BridgeMessageParser.parse(line)?.let { _events.emit(it) }
                }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { socket.close() }
        }
    }
}
