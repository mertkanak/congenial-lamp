package app.myproxy.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BodyFormatterTest {
    @Test
    fun prettyPrintsJsonObject() {
        val pretty = BodyFormatter.prettyJsonOrNull("""{"ok":true,"n":1}""")
        assertTrue(pretty!!.contains("\n"))
        assertTrue(pretty.contains("\"ok\""))
    }

    @Test
    fun leavesPlainTextAlone() {
        assertNull(BodyFormatter.prettyJsonOrNull("not json"))
        assertEquals("not json", BodyFormatter.display(
            app.myproxy.model.BodySnapshot(
                text = "not json",
                size = 8,
                kind = app.myproxy.model.BodyKind.Text,
                truncated = false,
            ),
        ))
    }
}
