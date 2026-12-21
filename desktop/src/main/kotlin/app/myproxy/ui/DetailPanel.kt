package app.myproxy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.myproxy.model.BodySnapshot
import app.myproxy.model.Header
import app.myproxy.model.HttpFlowItem

@Composable
fun DetailPanel(flow: HttpFlowItem?, modifier: Modifier = Modifier) {
    if (flow == null) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "Select a flow to inspect the request and response.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    var tab by remember(flow.id) { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                "${flow.method} ${flow.url}",
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            )
            val summary = buildString {
                append(flow.statusLabel)
                if (flow.responseReason.isNotBlank()) append(" ${flow.responseReason}")
                append("  ·  ${flow.durationLabel}")
                if (flow.mapped) append("  ·  mapped")
                if (flow.error != null) append("  ·  ${flow.error}")
            }
            Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Request") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Response") })
        }
        if (tab == 0) {
            MessagePane(
                title = "Request headers",
                headers = flow.requestHeaders,
                body = flow.requestBody,
                emptyBody = "No request body.",
            )
        } else {
            MessagePane(
                title = "Response headers",
                headers = flow.responseHeaders,
                body = flow.responseBody,
                emptyBody = if (flow.status == null && flow.error == null) {
                    "Waiting for the response."
                } else if (flow.error != null && flow.status == null) {
                    flow.error
                } else {
                    "No response body."
                },
            )
        }
    }
}

@Composable
private fun MessagePane(
    title: String,
    headers: List<Header>,
    body: BodySnapshot,
    emptyBody: String,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (headers.isEmpty()) {
            Text("No headers.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            headers.forEach { header ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        header.name,
                        modifier = Modifier.weight(0.34f),
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        header.value,
                        modifier = Modifier.weight(0.66f),
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
        HorizontalDivider()
        Text("Body", style = MaterialTheme.typography.titleSmall)
        val rendered = if (body.kind == app.myproxy.model.BodyKind.Empty && headers.isEmpty() && emptyBody.isNotBlank()) {
            emptyBody
        } else if (body.kind == app.myproxy.model.BodyKind.Empty) {
            emptyBody
        } else {
            BodyFormatter.display(body)
        }
        Text(rendered, fontFamily = FontFamily.Monospace)
    }
}
