package app.myproxy.runtime

import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ProxyRuntimeTest {
    @Test
    fun findsBridgeScriptFromDesktopDirectory() {
        val root = Files.createTempDirectory("myproxy-root")
        val desktop = root.resolve("desktop").createDirectories()
        root.resolve("bridge").createDirectories().resolve("bridge.py").writeText("# bridge")

        val found = ProxyRuntime.findBridgeScript(desktop)

        assertNotNull(found)
        assertEquals(root.resolve("bridge").resolve("bridge.py").toAbsolutePath(), found.toAbsolutePath())
    }
}
