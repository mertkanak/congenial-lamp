package app.myproxy.model

sealed interface BridgeEvent {
    val flowId: String

    data class Request(
        override val flowId: String,
        val method: String,
        val url: String,
        val host: String,
        val path: String,
        val headers: List<Header>,
        val body: BodySnapshot,
        val mapped: Boolean,
        val timestamp: Double?,
    ) : BridgeEvent

    data class Response(
        override val flowId: String,
        val status: Int,
        val reason: String,
        val headers: List<Header>,
        val body: BodySnapshot,
        val durationMs: Long?,
        val mapped: Boolean,
    ) : BridgeEvent

    data class Failure(
        override val flowId: String,
        val message: String,
        val durationMs: Long?,
        val mapped: Boolean,
    ) : BridgeEvent
}

data class Header(
    val name: String,
    val value: String,
)

data class BodySnapshot(
    val text: String?,
    val size: Long,
    val kind: BodyKind,
    val truncated: Boolean,
) {
    companion object {
        val Empty = BodySnapshot(text = null, size = 0, kind = BodyKind.Empty, truncated = false)
    }
}

enum class BodyKind {
    Text,
    Binary,
    Empty,
}

enum class ConnectionState {
    Disconnected,
    Connecting,
    Connected,
}
