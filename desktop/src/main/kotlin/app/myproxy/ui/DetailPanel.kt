package app.myproxy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myproxy.model.BodyKind
import app.myproxy.model.BodySnapshot
import app.myproxy.model.Header
import app.myproxy.model.HttpFlowItem

@Composable
fun DetailPanel(
    flow: HttpFlowItem?,
    tab: Int,
    onTabChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (flow == null) {
        Column(
            modifier.fillMaxSize().background(MyProxyColors.panel).padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Select a request", color = MyProxyColors.text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            Text("Headers and body open here.", color = MyProxyColors.muted, fontSize = 13.sp)
        }
        return
    }

    Column(modifier.fillMaxSize().background(MyProxyColors.panel)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                flow.url.ifBlank { flow.path },
                color = MyProxyColors.text,
                fontFamily = Mono,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                MetaChip(flow.method.ifBlank { "—" }, methodColor(flow.method))
                MetaChip(flow.statusLabel, statusTone(flow))
                MetaChip(flow.durationLabel, MyProxyColors.muted)
                if (flow.contentType.isNotBlank()) MetaChip(flow.contentType, MyProxyColors.muted)
                if (flow.mapped) MetaChip("MAPPED", MyProxyColors.accent)
            }
            if (flow.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(flow.error, color = MyProxyColors.danger, fontSize = 12.sp)
            }
        }
        HorizontalDivider(color = MyProxyColors.line)
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DetailTab("Request", selected = tab == REQUEST_TAB) { onTabChange(REQUEST_TAB) }
            DetailTab("Response", selected = tab != REQUEST_TAB) { onTabChange(RESPONSE_TAB) }
        }
        HorizontalDivider(color = MyProxyColors.line)
        // Keyed so that a new request or tab starts at the top instead of the old scroll position.
        key(flow.id, tab) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
                if (tab == REQUEST_TAB) {
                    MessagePane(flow.requestHeaders, flow.requestBody, "No request body.")
                } else {
                    val empty = when {
                        flow.status == null && flow.error == null -> "Waiting for the response."
                        flow.error != null && flow.status == null -> flow.error
                        else -> "No response body."
                    }
                    MessagePane(flow.responseHeaders, flow.responseBody, empty)
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = Mono,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MyProxyColors.panelRaised)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun DetailTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(
            label,
            color = if (selected) MyProxyColors.text else MyProxyColors.muted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .width(if (selected) 28.dp else 0.dp)
                .height(2.dp)
                .background(if (selected) MyProxyColors.accent else MyProxyColors.panel),
        )
    }
}

@Composable
private fun MessagePane(headers: List<Header>, body: BodySnapshot, emptyBody: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val clipboard = LocalClipboardManager.current
        val rendered = remember(body, emptyBody) {
            if (body.kind == BodyKind.Empty) emptyBody else BodyFormatter.display(body)
        }
        SectionTitle("BODY", onCopy = body.text?.let { raw -> { clipboard.setText(AnnotatedString(raw)) } })
        SelectionContainer {
            Text(
                rendered,
                color = if (body.kind == BodyKind.Empty) MyProxyColors.muted else MyProxyColors.text,
                fontFamily = Mono,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MyProxyColors.bg)
                    .padding(10.dp),
            )
        }
        SectionTitle(
            "HEADERS",
            onCopy = if (headers.isEmpty()) null else {
                { clipboard.setText(AnnotatedString(headers.joinToString("\n") { "${it.name}: ${it.value}" })) }
            },
        )
        if (headers.isEmpty()) {
            Text("No headers.", color = MyProxyColors.muted, fontSize = 13.sp)
        } else {
            SelectionContainer {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MyProxyColors.bg),
                ) {
                    headers.forEachIndexed { index, header ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                header.name,
                                modifier = Modifier.width(200.dp),
                                color = MyProxyColors.accent,
                                fontFamily = Mono,
                                fontSize = 12.sp,
                            )
                            Text(header.value, modifier = Modifier.weight(1f), color = MyProxyColors.text, fontFamily = Mono, fontSize = 12.sp)
                        }
                        if (index != headers.lastIndex) HorizontalDivider(color = MyProxyColors.line)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, onCopy: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            modifier = Modifier.weight(1f),
            color = MyProxyColors.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        )
        if (onCopy != null) {
            Text(
                "Copy",
                color = MyProxyColors.accent,
                fontSize = 11.sp,
                modifier = Modifier.clickable(onClick = onCopy).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

const val REQUEST_TAB = 0
const val RESPONSE_TAB = 1

private fun statusTone(flow: HttpFlowItem) = when {
    flow.error != null -> MyProxyColors.danger
    flow.status == null -> MyProxyColors.muted
    flow.status in 200..299 -> MyProxyColors.ok
    flow.status in 400..599 -> MyProxyColors.danger
    else -> MyProxyColors.warn
}
