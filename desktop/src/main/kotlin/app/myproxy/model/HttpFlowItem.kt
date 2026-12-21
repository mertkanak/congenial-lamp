package app.myproxy.model

data class HttpFlowItem(
    val id: String,
    val method: String = "",
    val url: String = "",
    val host: String = "",
    val path: String = "",
    val status: Int? = null,
    val durationMs: Long? = null,
    val mapped: Boolean = false,
    val error: String? = null,
    val requestHeaders: List<Header> = emptyList(),
    val responseHeaders: List<Header> = emptyList(),
    val requestBody: BodySnapshot = BodySnapshot.Empty,
    val responseBody: BodySnapshot = BodySnapshot.Empty,
    val responseReason: String = "",
) {
    val statusLabel: String
        get() = when {
            error != null && status == null -> "ERR"
            status != null -> status.toString()
            else -> "…"
        }

    val durationLabel: String
        get() = durationMs?.let { "${it} ms" } ?: "—"

    fun matches(query: String): Boolean {
        if (query.isBlank()) return true
        val needle = query.trim().lowercase()
        return method.lowercase().contains(needle) ||
            host.lowercase().contains(needle) ||
            path.lowercase().contains(needle) ||
            url.lowercase().contains(needle) ||
            statusLabel.lowercase().contains(needle) ||
            (error?.lowercase()?.contains(needle) == true)
    }
}
