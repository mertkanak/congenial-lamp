package app.myproxy.maplocal

import app.myproxy.model.BodyKind
import app.myproxy.model.HttpFlowItem
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class MapLocalStore(
    private val root: Path = Path.of(System.getProperty("user.home"), ".myproxy"),
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val rulesFile: Path = root.resolve("maplocal.json")
    private val bodiesDir: Path = root.resolve("maplocal")

    fun load(): List<MapLocalRule> {
        if (!rulesFile.exists()) return emptyList()
        val text = rulesFile.readText()
        if (text.isBlank()) return emptyList()
        return json.decodeFromString(ListSerializer(MapLocalRule.serializer()), text)
    }

    fun save(rules: List<MapLocalRule>) {
        root.createDirectories()
        val payload = json.encodeToString(ListSerializer(MapLocalRule.serializer()), rules)
        val temp = root.resolve("maplocal.json.tmp")
        temp.writeText(payload)
        try {
            Files.move(temp, rulesFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp, rulesFile, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun readBody(rule: MapLocalRule): String {
        val path = Path.of(rule.filePath)
        if (!path.exists()) return ""
        return path.readText()
    }

    fun writeBody(ruleId: String, body: String): Path {
        bodiesDir.createDirectories()
        val bodyFile = bodiesDir.resolve("$ruleId.body")
        bodyFile.writeText(body)
        return bodyFile
    }

    fun createFromFlow(flow: HttpFlowItem): MapLocalRule {
        bodiesDir.createDirectories()
        val id = UUID.randomUUID().toString()
        val bodyFile = bodiesDir.resolve("$id.body")
        val text = when (flow.responseBody.kind) {
            BodyKind.Text -> flow.responseBody.text.orEmpty()
            else -> ""
        }
        bodyFile.writeText(text)
        return MapLocalRule(
            id = id,
            enabled = true,
            method = flow.method.ifBlank { null },
            urlPattern = flow.url,
            status = flow.status ?: 200,
            headers = defaultHeaders(flow),
            filePath = bodyFile.toAbsolutePath().toString(),
        )
    }

    private fun defaultHeaders(flow: HttpFlowItem): Map<String, String> {
        val contentType = flow.responseHeaders.firstOrNull { it.name.equals("Content-Type", ignoreCase = true) }
        return if (contentType != null) mapOf("Content-Type" to contentType.value) else emptyMap()
    }
}
