package app.myproxy.maplocal

import kotlinx.serialization.Serializable

@Serializable
data class MapLocalRule(
    val id: String,
    val enabled: Boolean = true,
    val method: String? = null,
    val urlPattern: String,
    val status: Int = 200,
    val headers: Map<String, String> = emptyMap(),
    val filePath: String,
)
