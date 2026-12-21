package app.myproxy.bridge

import app.myproxy.model.BodyKind
import app.myproxy.model.BodySnapshot
import app.myproxy.model.BridgeEvent
import app.myproxy.model.Header
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object BridgeMessageParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(line: String): BridgeEvent? {
        val root = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: return null
        val flowId = root["flow"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull ?: return null
        return when (root.string("type")) {
            "request" -> BridgeEvent.Request(
                flowId = flowId,
                method = root.string("method").orEmpty(),
                url = root.string("url").orEmpty(),
                host = root.string("host").orEmpty(),
                path = root.string("path").orEmpty(),
                headers = root.headers(),
                body = root.body(),
                mapped = root.boolean("mapped"),
                timestamp = root["timestamp"]?.jsonPrimitive?.doubleOrNull,
            )
            "response" -> BridgeEvent.Response(
                flowId = flowId,
                status = root["status"]?.jsonPrimitive?.intOrNull ?: 0,
                reason = root.string("reason").orEmpty(),
                headers = root.headers(),
                body = root.body(),
                durationMs = root["durationMs"]?.jsonPrimitive?.longOrNull,
                mapped = root.boolean("mapped"),
            )
            "error" -> BridgeEvent.Failure(
                flowId = flowId,
                message = root.string("message") ?: "Unknown error",
                durationMs = root["durationMs"]?.jsonPrimitive?.longOrNull,
                mapped = root.boolean("mapped"),
            )
            else -> null
        }
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.boolean(key: String): Boolean =
        this[key]?.jsonPrimitive?.booleanOrNull ?: false

    private fun JsonObject.headers(): List<Header> {
        val array = this["headers"] as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val pair = element as? JsonArray ?: return@mapNotNull null
            if (pair.size < 2) return@mapNotNull null
            Header(
                name = pair[0].jsonPrimitive.contentOrNull.orEmpty(),
                value = pair[1].jsonPrimitive.contentOrNull.orEmpty(),
            )
        }
    }

    private fun JsonObject.body(): BodySnapshot {
        val kind = when (string("bodyKind")) {
            "binary" -> BodyKind.Binary
            "empty" -> BodyKind.Empty
            else -> if (string("body") == null) BodyKind.Empty else BodyKind.Text
        }
        return BodySnapshot(
            text = string("body"),
            size = this["bodySize"]?.jsonPrimitive?.longOrNull ?: 0L,
            kind = kind,
            truncated = boolean("truncated"),
        )
    }
}
