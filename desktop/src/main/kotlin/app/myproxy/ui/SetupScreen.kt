package app.myproxy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myproxy.android.Emulator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Shown above every screen until this computer trusts the CA. */
@Composable
fun TrustBanner(state: SetupUiState, onTrust: () -> Unit, onCaptureAnyway: () -> Unit) {
    if (!state.showBanner) return
    Row(
        Modifier.fillMaxWidth().background(MyProxyColors.panelRaised).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Trust the MyProxy certificate once", color = MyProxyColors.warn, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                state.trustError ?: "Without it, browsers warn on every HTTPS site. Your system asks you to confirm.",
                color = if (state.trustError != null) MyProxyColors.danger else MyProxyColors.muted,
                fontSize = 12.sp,
            )
        }
        Action("Capture anyway", enabled = !state.trusting, onClick = onCaptureAnyway)
        Action(if (state.trusting) "Waiting…" else "Trust certificate", emphasis = true, enabled = !state.trusting, onClick = onTrust)
    }
    HorizontalDivider(color = MyProxyColors.line)
}

@Composable
fun SetupScreen(
    state: SetupUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTrust: () -> Unit,
    onConnect: (String) -> Unit,
    onManualCertificateDone: (String) -> Unit,
    onDisconnect: (String) -> Unit,
) {
    LaunchedEffect(Unit) {
        while (true) {
            withContext(Dispatchers.IO) { onRefresh() }
            delay(3_000)
        }
    }
    Column(Modifier.fillMaxSize().background(MyProxyColors.bg)) {
        Row(
            Modifier.fillMaxWidth().background(MyProxyColors.panel).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("HTTPS & Android", color = MyProxyColors.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("Set up this computer and your running emulators.", color = MyProxyColors.muted, fontSize = 12.sp)
            }
            Action("Traffic", onClick = onBack)
        }
        HorizontalDivider(color = MyProxyColors.line)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ComputerCard(state, onTrust)
            Text("ANDROID EMULATORS", color = MyProxyColors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            state.emulatorError?.let { Text(it, color = MyProxyColors.danger, fontSize = 13.sp) }
            when {
                !state.adbAvailable -> Hint("adb not found. Install Android SDK Platform-Tools from Android Studio's SDK Manager, or set ANDROID_HOME.")
                state.emulators.isEmpty() -> Hint("No running emulator. Start one from Android Studio's Device Manager and it appears here.")
                else -> state.emulators.forEach { emulator ->
                    EmulatorCard(emulator, state, onConnect, onManualCertificateDone, onDisconnect)
                }
            }
        }
    }
}

@Composable
private fun ComputerCard(state: SetupUiState, onTrust: () -> Unit) {
    val (label, color) = when (state.trust) {
        TrustState.Trusted -> "Certificate trusted" to MyProxyColors.ok
        TrustState.NotTrusted -> "Certificate not trusted. Browsers warn on every HTTPS site." to MyProxyColors.warn
        TrustState.Checking -> "Checking the certificate…" to MyProxyColors.muted
        TrustState.Unknown -> "Trust this file in your system or browser: ${state.certificatePath}" to MyProxyColors.muted
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("This computer", color = MyProxyColors.text, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(label, color = color, fontSize = 12.sp)
                state.trustError?.let { Text(it, color = MyProxyColors.danger, fontSize = 12.sp) }
            }
            if (state.canInstall && state.trust == TrustState.NotTrusted) {
                Action(if (state.trusting) "Waiting…" else "Trust certificate", emphasis = true, enabled = !state.trusting, onClick = onTrust)
            }
        }
    }
}

@Composable
private fun EmulatorCard(
    emulator: Emulator,
    state: SetupUiState,
    onConnect: (String) -> Unit,
    onManualCertificateDone: (String) -> Unit,
    onDisconnect: (String) -> Unit,
) {
    val idle = state.busySerial == null
    val (label, color) = when {
        state.busySerial == emulator.serial -> "Working…" to MyProxyColors.warn
        emulator.connected -> "Capturing. Proxy and system certificate are set." to MyProxyColors.ok
        emulator.proxied -> "Proxy is on, but the system certificate is missing. It is removed by a reboot." to MyProxyColors.warn
        else -> "Not connected" to MyProxyColors.muted
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(emulator.name, color = MyProxyColors.text, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(
                    listOfNotNull(emulator.serial, emulator.apiLevel?.let { "API $it" }).joinToString("  ·  "),
                    color = MyProxyColors.muted,
                    fontFamily = Mono,
                    fontSize = 12.sp,
                )
                Text(label, color = color, fontSize = 12.sp)
            }
            if (emulator.proxied) Action("Disconnect", enabled = idle) { onDisconnect(emulator.serial) }
            if (!emulator.connected) Action("Connect", emphasis = true, enabled = idle) { onConnect(emulator.serial) }
        }
        if (state.manualSerial == emulator.serial) {
            HorizontalDivider(color = MyProxyColors.line)
            Hint(
                "This is a Google Play image, which blocks system certificates. " +
                    "For one-click setup, create the emulator with a \"Google APIs\" image.\n" +
                    "To continue here: in the emulator's Settings, search for \"CA certificate\", choose Install anyway, " +
                    "and pick myproxy-ca.crt in Downloads. Your app must also trust user certificates in its debug build.",
            )
            Action("Certificate installed, turn on proxy", enabled = idle) { onManualCertificateDone(emulator.serial) }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MyProxyColors.panel).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, color = MyProxyColors.muted, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
private fun Action(label: String, emphasis: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val foreground = if (emphasis) Color(0xFF06201C) else MyProxyColors.text
    val background = if (emphasis) MyProxyColors.accent else MyProxyColors.panelRaised
    Text(
        label,
        color = if (enabled) foreground else MyProxyColors.muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) background else MyProxyColors.line)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}
