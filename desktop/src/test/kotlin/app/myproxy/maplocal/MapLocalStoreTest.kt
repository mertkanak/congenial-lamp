package app.myproxy.maplocal

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MapLocalStoreTest {
    @Test
    fun roundTripsRulesThroughJsonFile() {
        val root = createTempDirectory("myproxy-maplocal")
        val store = MapLocalStore(root)
        val rule = MapLocalRule(
            id = "rule-1",
            enabled = true,
            method = "GET",
            urlPattern = "http://example.test/*",
            status = 200,
            headers = mapOf("Content-Type" to "application/json"),
            filePath = root.resolve("body.json").toString(),
        )

        store.save(listOf(rule))
        val loaded = store.load()

        assertEquals(listOf(rule), loaded)
        assertTrue(store.rulesFile.toFile().readText().contains("urlPattern"))
    }
}
