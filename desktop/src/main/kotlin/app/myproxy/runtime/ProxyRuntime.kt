package app.myproxy.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile

data class ProxyRuntimeStatus(
    val message: String,
    val ready: Boolean = false,
)

class ProxyRuntime(
    private val proxyPort: Int = 8080,
    private val bridgePort: Int = 9999,
    private val certificateTrusted: () -> Boolean = { true },
) {
    private val _status = MutableStateFlow(ProxyRuntimeStatus("Starting proxy…"))
    val status: StateFlow<ProxyRuntimeStatus> = _status.asStateFlow()

    private var process: Process? = null
    private var macProxy: MacSystemProxy? = null
    private var stopped = false

    fun start() {
        try {
            if (!portOpen(bridgePort)) {
                startMitmdump()
                waitForPort(bridgePort, 20_000)
            }
            // Sending browsers through an untrusted CA makes every HTTPS site show a warning.
            if (isMac() && certificateTrusted()) {
                enableSystemProxy()
            } else {
                val paused = if (isMac()) ". Mac capture is paused until the certificate is trusted" else ""
                _status.value = ProxyRuntimeStatus("Proxy listening on port $proxyPort$paused", ready = true)
            }
        } catch (error: Exception) {
            _status.value = ProxyRuntimeStatus(error.message ?: "Could not start the proxy")
        }
    }

    @Synchronized
    fun enableSystemProxy() {
        if (!isMac() || macProxy != null || stopped) return
        _status.value = try {
            macProxy = MacSystemProxy.enable(proxyPort)
            ProxyRuntimeStatus("Capturing this Mac on port $proxyPort", ready = true)
        } catch (error: Exception) {
            ProxyRuntimeStatus("Could not set the Mac proxy: ${error.message}", ready = true)
        }
    }

    @Synchronized
    fun stop() {
        stopped = true
        macProxy?.restore()
        macProxy = null
        process?.destroy()
        if (process?.waitFor(2, TimeUnit.SECONDS) == false) {
            process?.destroyForcibly()
        }
        process = null
    }

    private fun startMitmdump() {
        val mitmdump = findMitmdump()
            ?: throw IllegalStateException("mitmdump not found. Install mitmproxy, then reopen MyProxy.")
        val script = findBridgeScript()
            ?: throw IllegalStateException("bridge/bridge.py not found. Start MyProxy from the cloned repository.")
        val log = Path.of(System.getProperty("user.home"), ".myproxy", "mitmdump.log")
        Files.createDirectories(log.parent)
        process = ProcessBuilder(
            mitmdump,
            "-s",
            script.toString(),
            "--listen-host",
            "0.0.0.0",
            "--listen-port",
            proxyPort.toString(),
            "--set",
            "block_global=false",
            "--set",
            "flow_detail=0",
        )
            .redirectErrorStream(true)
            .redirectOutput(log.toFile())
            .start()
    }

    private fun waitForPort(port: Int, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (process?.isAlive == false) {
                throw IllegalStateException("mitmdump exited. See ~/.myproxy/mitmdump.log")
            }
            if (portOpen(port)) return
            Thread.sleep(150)
        }
        throw IllegalStateException("Proxy did not open port $port. See ~/.myproxy/mitmdump.log")
    }

    companion object {
        fun portOpen(port: Int): Boolean {
            return try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 200)
                    true
                }
            } catch (_: Exception) {
                false
            }
        }

        fun findBridgeScript(start: Path = Path.of(System.getProperty("user.dir"))): Path? {
            var dir: Path? = start.toAbsolutePath()
            repeat(5) {
                val candidate = dir?.resolve("bridge")?.resolve("bridge.py")
                if (candidate != null && candidate.isRegularFile()) return candidate
                dir = dir?.parent
            }
            return null
        }

        fun findMitmdump(): String? {
            val names = if (isWindows()) listOf("mitmdump.exe", "mitmdump") else listOf("mitmdump")
            val pathDirs = System.getenv("PATH").orEmpty().split(System.getProperty("path.separator"))
            val extras = listOf(
                "/opt/homebrew/bin",
                "/usr/local/bin",
                Path.of(System.getProperty("user.home"), ".local", "bin").toString(),
            )
            for (dir in pathDirs + extras) {
                for (name in names) {
                    val candidate = Path.of(dir, name)
                    if (candidate.exists()) return candidate.toString()
                }
            }
            return null
        }

        private fun isMac(): Boolean =
            System.getProperty("os.name").contains("mac", ignoreCase = true)

        private fun isWindows(): Boolean =
            System.getProperty("os.name").contains("windows", ignoreCase = true)
    }
}
