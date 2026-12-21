package app.myproxy.runtime

data class ProxySnapshot(
    val service: String,
    val webEnabled: Boolean,
    val webHost: String,
    val webPort: String,
    val secureEnabled: Boolean,
    val secureHost: String,
    val securePort: String,
)

class MacSystemProxy(
    private val snapshots: List<ProxySnapshot>,
) {
    fun restore() {
        snapshots.forEach { snapshot ->
            setProxy(snapshot.service, secure = false, snapshot.webEnabled, snapshot.webHost, snapshot.webPort)
            setProxy(snapshot.service, secure = true, snapshot.secureEnabled, snapshot.secureHost, snapshot.securePort)
        }
    }

    companion object {
        fun enable(port: Int): MacSystemProxy {
            val services = networkServices()
            val snapshots = services.map { service ->
                val web = readProxy(service, secure = false)
                val secure = readProxy(service, secure = true)
                ProxySnapshot(
                    service = service,
                    webEnabled = web.enabled,
                    webHost = web.host,
                    webPort = web.port,
                    secureEnabled = secure.enabled,
                    secureHost = secure.host,
                    securePort = secure.port,
                )
            }
            services.forEach { service ->
                setProxy(service, secure = false, enabled = true, host = "127.0.0.1", port = port.toString())
                setProxy(service, secure = true, enabled = true, host = "127.0.0.1", port = port.toString())
            }
            return MacSystemProxy(snapshots)
        }

        internal fun networkServices(): List<String> {
            val output = run("networksetup", "-listallnetworkservices")
            return output.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("An asterisk") && !it.startsWith("*") }
                .toList()
        }

        private fun readProxy(service: String, secure: Boolean): ProxyFields {
            val flag = if (secure) "-getsecurewebproxy" else "-getwebproxy"
            val output = run("networksetup", flag, service)
            val values = output.lineSequence().mapNotNull { line ->
                val index = line.indexOf(':')
                if (index < 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
            }.toMap()
            return ProxyFields(
                enabled = values["Enabled"].equals("Yes", ignoreCase = true),
                host = values["Server"].orEmpty(),
                port = values["Port"].orEmpty().ifBlank { "0" },
            )
        }

        private fun setProxy(service: String, secure: Boolean, enabled: Boolean, host: String, port: String) {
            val setter = if (secure) "-setsecurewebproxy" else "-setwebproxy"
            val state = if (secure) "-setsecurewebproxystate" else "-setwebproxystate"
            if (enabled && host.isNotBlank() && port.isNotBlank() && port != "0") {
                run("networksetup", setter, service, host, port)
                run("networksetup", state, service, "on")
            } else {
                run("networksetup", state, service, "off")
            }
        }

        private fun run(vararg command: String): String {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            val code = process.waitFor()
            if (code != 0) {
                throw IllegalStateException(output.ifBlank { "${command.first()} failed" }.trim())
            }
            return output
        }
    }
}

private data class ProxyFields(
    val enabled: Boolean,
    val host: String,
    val port: String,
)
