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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DetailTab("Request", selected = tab == 0) { onTabChange(0) }
            DetailTab("Response", selected = tab == 1) { onTabChange(1) }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MyProxyColors.line)
        if (tab == 0) {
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionTitle("HEADERS")
        if (headers.isEmpty()) {
            Text("No headers.", color = MyProxyColors.muted, fontSize = 13.sp)
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MyProxyColors.bg),
            ) {
                headers.forEachIndexed { index, header ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            header.name,
                            modifier = Modifier.width(150.dp),
                            color = MyProxyColors.accent,
                            fontFamily = Mono,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(header.value, color = MyProxyColors.text, fontFamily = Mono, fontSize = 12.sp)
                    }
                    if (index != headers.lastIndex) HorizontalDivider(color = MyProxyColors.line)
                }
            }
        }
        SectionTitle("BODY")
        val rendered = if (body.kind == BodyKind.Empty) emptyBody else BodyFormatter.display(body)
        Text(
            rendered,
            color = if (body.kind == BodyKind.Empty) MyProxyColors.muted else MyProxyColors.text,
            fontFamily = Mono,
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MyProxyColors.bg)
                .padding(12.dp),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = MyProxyColors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
}

private fun statusTone(flow: HttpFlowItem) = when {
    flow.error != null -> MyProxyColors.danger
    flow.status == null -> MyProxyColors.muted
    flow.status in 200..299 -> MyProxyColors.ok
    flow.status in 400..599 -> MyProxyColors.danger
    else -> MyProxyColors.warn
}
