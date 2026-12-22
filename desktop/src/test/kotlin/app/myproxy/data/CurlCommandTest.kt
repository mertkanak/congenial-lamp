package app.myproxy.data

import app.myproxy.model.BodyKind
import app.myproxy.model.BodySnapshot
import app.myproxy.model.Header
import app.myproxy.model.HttpFlowItem
import app.myproxy.model.toCurl
import kotlin.test.Test
import kotlin.test.assertEquals

class CurlCommandTest {
    @Test
    fun quotesShellCharacters() {
        val flow = HttpFlowItem(
            id = "1",
            method = "POST",
            url = "http://example.test/a?b=1&c=2",
            requestHeaders = listOf(Header("X-Name", "it's"), Header("Content-Length", "2")),
            requestBody = BodySnapshot("$(id)", 5, BodyKind.Text, truncated = false),
        )
        assertEquals(
            "curl -X 'POST' \\\n  'http://example.test/a?b=1&c=2' \\\n  -H 'X-Name: it'\\''s' \\\n  --data-raw '$(id)'",
            flow.toCurl(),
        )
    }
}
