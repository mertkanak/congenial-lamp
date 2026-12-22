package app.myproxy.android

import app.myproxy.cert.CaCertificate
import app.myproxy.runtime.CommandResult
import app.myproxy.runtime.CommandRunner
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EmulatorManagerTest {
    private val ca = assertNotNull(CaCertificate.load(Path.of("src/test/resources/test-ca.crt")))

    private class FakeDevice(val rootable: Boolean, val installOutput: String = "MYPROXY_OK") : CommandRunner {
        var proxy = "null"
        var root = false
        val commands = mutableListOf<String>()

        override fun run(command: List<String>, timeoutSeconds: Long): CommandResult {
            val line = command.drop(3).joinToString(" ")
            commands += line
            val output = when {
                line == "root" -> "".also { root = rootable }
                line == "shell id -u" -> if (root) "0" else "2000"
                line.startsWith("shell settings put") -> "".also { proxy = line.substringAfterLast(' ').trim('\'') }
                line.startsWith("shell settings get") -> proxy
                line.startsWith("shell sh ") -> installOutput
                else -> ""
            }
            return CommandResult(0, output)
        }
    }

    private fun manager(device: FakeDevice) = EmulatorManager(device, 8080) { "adb" }

    @Test
    fun listsOnlyReadyEmulators() {
        val output = "List of devices attached\nemulator-5554\tdevice\nemulator-5556\toffline\nR58M123\tdevice\n"
        assertEquals(listOf("emulator-5554"), EmulatorManager.parseEmulatorSerials(output))
    }

    @Test
    fun installsCertificateThenSetsAndRestoresProxy() {
        val device = FakeDevice(rootable = true).apply { proxy = "old.test:3128" }
        val manager = manager(device)

        assertEquals(ConnectResult.Connected, manager.connect("emulator-5554", ca))
        assertEquals("10.0.2.2:8080", device.proxy)
        val install = device.commands.indexOfFirst { it.startsWith("shell sh ") }
        assertTrue(install in 0 until device.commands.indexOfFirst { it.startsWith("shell settings put") })

        manager.disconnectAll()
        assertEquals("old.test:3128", device.proxy)
    }

    @Test
    fun leavesProxyOffWhenCertificateFails() {
        val device = FakeDevice(rootable = true, installOutput = "MYPROXY_FAILED no space")
        val result = assertIs<ConnectResult.Failed>(manager(device).connect("emulator-5554", ca))
        assertTrue(result.message.endsWith("no space"))
        assertEquals("null", device.proxy)
    }

    @Test
    fun playImageNeedsManualCertificate() {
        val device = FakeDevice(rootable = false)
        assertEquals(ConnectResult.NeedsManualCertificate, manager(device).connect("emulator-5554", ca))
        assertEquals("null", device.proxy)
        assertFalse(device.commands.any { it.startsWith("shell sh ") })
    }
}
