package app.myproxy.data

import app.myproxy.bridge.BridgeMessageParser
import app.myproxy.model.BridgeEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FlowRepositoryTest {
    @Test
    fun joinsRequestAndResponseByFlowId() {
        val repository = FlowRepository()
        repository.apply(
            BridgeEvent.Request(
                flowId = "abc",
                method = "GET",
                url = "http://example.test/hello",
                host = "example.test",
                path = "/hello",
                headers = emptyList(),
                body = app.myproxy.model.BodySnapshot.Empty,
                mapped = false,
                timestamp = 1.0,
            ),
        )
        repository.apply(
            BridgeEvent.Response(
                flowId = "abc",
                status = 200,
                reason = "OK",
                headers = emptyList(),
                body = app.myproxy.model.BodySnapshot.Empty,
                durationMs = 12,
                mapped = false,
            ),
        )

        val item = repository.flows.value.single()
        assertEquals("GET", item.method)
        assertEquals(200, item.status)
        assertEquals(12, item.durationMs)
        assertNull(item.error)
    }

    @Test
    fun parsesNdjsonRequestLine() {
        val event = BridgeMessageParser.parse(
            """{"type":"request","flow":{"id":"flow-1"},"method":"POST","url":"http://example.test/v1","host":"example.test","path":"/v1","headers":[["Accept","application/json"]],"body":"{}","bodySize":2,"bodyKind":"text","truncated":false,"mapped":false}""",
        )
        val request = event as BridgeEvent.Request
        assertEquals("flow-1", request.flowId)
        assertEquals("POST", request.method)
        assertEquals("Accept", request.headers.single().name)
    }
}
