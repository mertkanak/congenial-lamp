package app.myproxy.data

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class PinnedHostStore(
    private val file: Path = Path.of(System.getProperty("user.home"), ".myproxy", "pinned-hosts.json"),
) {
    private val json = Json { prettyPrint = true }

    fun load(): List<String> {
        if (!file.exists()) return emptyList()
        val text = file.readText()
        if (text.isBlank()) return emptyList()
        return json.decodeFromString(ListSerializer(String.serializer()), text)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    fun save(hosts: List<String>) {
        file.parent.createDirectories()
        file.writeText(json.encodeToString(ListSerializer(String.serializer()), hosts))
    }
}
