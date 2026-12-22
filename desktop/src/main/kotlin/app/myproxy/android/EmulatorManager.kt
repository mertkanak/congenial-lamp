package app.myproxy.android

import app.myproxy.cert.CaCertificate
import app.myproxy.runtime.CommandResult
import app.myproxy.runtime.CommandRunner
import app.myproxy.runtime.SystemCommandRunner
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText

data class Emulator(
    val serial: String,
    val name: String,
    val apiLevel: Int?,
    val proxied: Boolean,
    val certificateInstalled: Boolean,
) {
    val connected: Boolean get() = proxied && certificateInstalled
}

sealed interface ConnectResult {
    data object Connected : ConnectResult

    /** Google Play images refuse root, so Android makes the user install the CA by hand. */
    data object NeedsManualCertificate : ConnectResult
    data class Failed(val message: String) : ConnectResult
}

/** Drives running Android Studio emulators through adb. Physical devices are ignored. */
class EmulatorManager(
    private val runner: CommandRunner = SystemCommandRunner,
    private val proxyPort: Int = 8080,
    private val findAdb: () -> String? = { findAdbBinary() },
) {
    /** 10.0.2.2 is the emulator's alias for the host's loopback, so no LAN listener is needed. */
    private val proxyAddress get() = "10.0.2.2:$proxyPort"
    private val previousProxies = ConcurrentHashMap<String, String>()

    val adbAvailable: Boolean get() = findAdb() != null

    fun list(ca: CaCertificate?): List<Emulator> {
        val output = adb(null, "devices").takeIf { it.ok }?.output ?: return emptyList()
        return parseEmulatorSerials(output).map { serial ->
            val name = shell(serial, "getprop ro.boot.qemu.avd_name").output
                .ifBlank { shell(serial, "getprop ro.kernel.qemu.avd_name").output }
            Emulator(
                serial = serial,
                name = name.replace('_', ' ').ifBlank { serial },
                apiLevel = shell(serial, "getprop ro.build.version.sdk").output.toIntOrNull(),
                proxied = currentProxy(serial) == proxyAddress,
                certificateInstalled = ca != null && hasCertificate(serial, ca),
            )
        }
    }

    fun connect(serial: String, ca: CaCertificate): ConnectResult {
        if (!becomeRoot(serial)) {
            adb(serial, "push", ca.file.toString(), "/sdcard/Download/myproxy-ca.crt")
                .takeUnless { it.ok }?.let { return ConnectResult.Failed(it.output) }
            shell(serial, "am start -a android.settings.SECURITY_SETTINGS")
            return ConnectResult.NeedsManualCertificate
        }
        val installed = installSystemCertificate(serial, ca)
        if (!installed.output.lines().any { it.trim() == "MYPROXY_OK" }) {
            val reason = installed.output.substringAfter("MYPROXY_FAILED ", installed.output)
            return ConnectResult.Failed("Certificate was not installed: ${reason.ifBlank { "no answer from the emulator" }}")
        }
        allowInChrome(serial, ca)
        // The proxy goes last: with it on and no CA, every HTTPS request in the emulator would fail.
        return enableProxy(serial)
    }

    fun enableProxy(serial: String): ConnectResult {
        val before = currentProxy(serial)
        val result = shell(serial, "settings put global http_proxy $proxyAddress")
        if (!result.ok || currentProxy(serial) != proxyAddress) {
            return ConnectResult.Failed("Could not set the emulator proxy. ${result.output}".trim())
        }
        if (before != proxyAddress) previousProxies[serial] = before
        else previousProxies.putIfAbsent(serial, NO_PROXY)
        return ConnectResult.Connected
    }

    /** The CA stays until the emulator reboots; without the proxy nothing uses it. */
    fun disconnect(serial: String): Boolean {
        val restored = previousProxies[serial] ?: NO_PROXY
        val ok = shell(serial, "settings put global http_proxy '$restored'").ok
        if (ok) previousProxies.remove(serial)
        shell(
            serial,
            "for f in $CHROME_FLAG_FILES; do grep -q $CHROME_FLAG \$f 2>/dev/null && rm \$f; done; am force-stop com.android.chrome",
        )
        return ok
    }

    fun disconnectAll() {
        previousProxies.keys.toList().forEach { disconnect(it) }
    }

    private fun becomeRoot(serial: String): Boolean {
        if (shell(serial, "id -u").output == "0") return true
        adb(serial, "root")
        // adbd restarts, so the device drops off for a moment.
        repeat(20) {
            val id = shell(serial, "id -u")
            if (id.ok && id.output == "0") return true
            if (it >= 3 && id.ok) return false
            Thread.sleep(ROOT_RETRY_MS)
        }
        return false
    }

    private fun installSystemCertificate(serial: String, ca: CaCertificate): CommandResult {
        val script = Files.createTempFile("myproxy-install-ca", ".sh")
        try {
            script.writeText(installScript())
            val pushed = listOf(script to REMOTE_SCRIPT, ca.file to REMOTE_CERT).firstNotNullOfOrNull { (local, remote) ->
                adb(serial, "push", local.toString(), remote).takeUnless { it.ok }
            }
            if (pushed != null) return pushed
            return shell(serial, "sh $REMOTE_SCRIPT $REMOTE_CERT ${ca.androidFileName}", 60)
        } finally {
            script.deleteIfExists()
            shell(serial, "rm -f $REMOTE_SCRIPT $REMOTE_CERT")
        }
    }

    /** Chrome demands certificate transparency from system CAs, so it must be told about this key. */
    private fun allowInChrome(serial: String, ca: CaCertificate) {
        val flags = "_ $CHROME_FLAG=${ca.publicKeyPin}"
        shell(
            serial,
            "for f in $CHROME_FLAG_FILES; do " +
                "if [ ! -e \$f ] || grep -q $CHROME_FLAG \$f; then echo '$flags' > \$f; chmod 644 \$f; fi; done; " +
                "am force-stop com.android.chrome",
        )
    }

    private fun hasCertificate(serial: String, ca: CaCertificate): Boolean {
        val installed = shell(serial, "cat /system/etc/security/cacerts/${ca.androidFileName}")
        return installed.ok && installed.output.normalized() == ca.file.readText().normalized()
    }

    private fun currentProxy(serial: String): String {
        val value = shell(serial, "settings get global http_proxy").output.trim()
        return if (PROXY_PATTERN.matches(value)) value else NO_PROXY
    }

    private fun shell(serial: String, command: String, timeoutSeconds: Long = 15) =
        adb(serial, "shell", command, timeoutSeconds = timeoutSeconds)

    private fun adb(serial: String?, vararg args: String, timeoutSeconds: Long = 15): CommandResult {
        val adb = findAdb() ?: return CommandResult(-1, "adb not found")
        val target = if (serial == null) emptyList() else listOf("-s", serial)
        return runner.run(listOf(adb) + target + args, timeoutSeconds)
    }

    private fun String.normalized() = replace("\r", "").trim()

    companion object {
        private const val NO_PROXY = ":0"
        private const val ROOT_RETRY_MS = 500L
        private const val REMOTE_SCRIPT = "/data/local/tmp/myproxy-install-ca.sh"
        private const val REMOTE_CERT = "/data/local/tmp/myproxy-ca.pem"
        private const val CHROME_FLAG = "ignore-certificate-errors-spki-list"
        private const val CHROME_FLAG_FILES = "/data/local/chrome-command-line /data/local/tmp/chrome-command-line"
        private val PROXY_PATTERN = Regex("[A-Za-z0-9._-]+:[0-9]+")

        internal fun parseEmulatorSerials(output: String): List<String> = output.lineSequence()
            .map { it.trim().split(Regex("\\s+")) }
            .filter { it.size >= 2 && it[0].startsWith("emulator-") && it[1] == "device" }
            .map { it[0] }
            .toList()

        internal fun installScript(): String =
            checkNotNull(EmulatorManager::class.java.getResource("/install-ca.sh")) { "install-ca.sh is missing" }
                .readText()
                .replace("\r", "")

        fun findAdbBinary(): String? {
            val home = System.getProperty("user.home")
            val name = if (System.getProperty("os.name").contains("windows", ignoreCase = true)) "adb.exe" else "adb"
            val sdks = listOfNotNull(
                System.getenv("ANDROID_HOME"),
                System.getenv("ANDROID_SDK_ROOT"),
                "$home/Library/Android/sdk",
                System.getenv("LOCALAPPDATA")?.let { "$it/Android/Sdk" },
                "$home/Android/Sdk",
            ).filter { it.isNotBlank() }.map { Path.of(it, "platform-tools", name) }
            val onPath = System.getenv("PATH").orEmpty()
                .split(System.getProperty("path.separator"))
                .filter { it.isNotBlank() }
                .mapNotNull { runCatching { Path.of(it, name) }.getOrNull() }
            return (sdks + onPath).firstOrNull { it.isRegularFile() }?.toString()
        }
    }
}
