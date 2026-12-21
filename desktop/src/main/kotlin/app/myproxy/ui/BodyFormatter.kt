package app.myproxy.ui

import app.myproxy.model.BodyKind
import app.myproxy.model.BodySnapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

object BodyFormatter {
    private val prettyJson = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    fun display(body: BodySnapshot): String {
        return when (body.kind) {
            BodyKind.Empty -> "Empty body"
            BodyKind.Binary -> "Binary body, ${body.size} bytes. The bridge does not send binary payloads as text."
            BodyKind.Text -> {
                val raw = body.text.orEmpty()
                val pretty = prettyJsonOrNull(raw) ?: raw
                if (body.truncated) {
                    "$pretty\n\n[truncated: showing the first part of ${body.size} bytes]"
                } else {
                    pretty
                }
            }
        }
    }

    fun prettyJsonOrNull(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) return null
        return runCatching {
            val element = Json.parseToJsonElement(trimmed)
            prettyJson.encodeToString(JsonElement.serializer(), element)
        }.getOrNull()
    }
}
