package app.myproxy.ui

import app.myproxy.android.ConnectResult
import app.myproxy.android.Emulator
import app.myproxy.android.EmulatorManager
import app.myproxy.cert.CaCertificate
import app.myproxy.cert.CaTrust
import app.myproxy.runtime.ProxyRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TrustState { Checking, Trusted, NotTrusted, Unknown }

data class SetupUiState(
    val trust: TrustState = TrustState.Checking,
    val canInstall: Boolean = true,
    val certificatePath: String = CaCertificate.defaultFile.toString(),
    val trusting: Boolean = false,
    val trustError: String? = null,
    val bannerDismissed: Boolean = false,
    val adbAvailable: Boolean = true,
    val emulators: List<Emulator> = emptyList(),
    val busySerial: String? = null,
    val manualSerial: String? = null,
    val emulatorError: String? = null,
) {
    val showBanner: Boolean get() = trust == TrustState.NotTrusted && !bannerDismissed
}

class SetupStateHolder(
    private val runtime: ProxyRuntime,
    private val trust: CaTrust,
    private val emulators: EmulatorManager,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(SetupUiState(canInstall = trust.canInstall))
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            // mitmdump writes its CA on first start, so there is nothing to check before that.
            runtime.status.first { it.ready }
            refreshTrust()
        }
    }

    private fun refreshTrust() {
        val state = when (CaCertificate.load()?.let(trust::isTrusted)) {
            true -> TrustState.Trusted
            false -> TrustState.NotTrusted
            null -> TrustState.Unknown
        }
        _uiState.update { it.copy(trust = state) }
    }

    fun onTrust() {
        if (_uiState.value.trusting) return
        _uiState.update { it.copy(trusting = true, trustError = null) }
        scope.launch(Dispatchers.IO) {
            val result = CaCertificate.load()?.let(trust::install)
            if (result?.ok == true) {
                _uiState.update { it.copy(trusting = false, trust = TrustState.Trusted) }
                runtime.enableSystemProxy()
            } else {
                val reason = result?.output?.ifBlank { null } ?: "The proxy has not created its certificate yet."
                _uiState.update { it.copy(trusting = false, trustError = "Certificate was not trusted. $reason") }
            }
        }
    }

    fun onCaptureAnyway() {
        _uiState.update { it.copy(bannerDismissed = true) }
        scope.launch(Dispatchers.IO) { runtime.enableSystemProxy() }
    }

    /** Called repeatedly while the setup screen is open. */
    fun refreshEmulators() {
        if (_uiState.value.busySerial != null) return
        val available = emulators.adbAvailable
        val found = if (available) emulators.list(CaCertificate.load()) else emptyList()
        _uiState.update { it.copy(adbAvailable = available, emulators = found) }
    }

    fun onConnect(serial: String) = withEmulator(serial) {
        val ca = CaCertificate.load()
        when (val result = if (ca == null) ConnectResult.Failed("Start the proxy first.") else emulators.connect(serial, ca)) {
            ConnectResult.Connected -> _uiState.update { it.copy(manualSerial = null) }
            ConnectResult.NeedsManualCertificate -> _uiState.update { it.copy(manualSerial = serial) }
            is ConnectResult.Failed -> _uiState.update { it.copy(emulatorError = result.message) }
        }
    }

    fun onManualCertificateDone(serial: String) = withEmulator(serial) {
        val result = emulators.enableProxy(serial)
        _uiState.update {
            it.copy(manualSerial = null, emulatorError = (result as? ConnectResult.Failed)?.message)
        }
    }

    fun onDisconnect(serial: String) = withEmulator(serial) {
        if (!emulators.disconnect(serial)) {
            _uiState.update { it.copy(emulatorError = "Could not remove the proxy from $serial.") }
        }
    }

    private fun withEmulator(serial: String, action: () -> Unit) {
        if (_uiState.value.busySerial != null) return
        _uiState.update { it.copy(busySerial = serial, emulatorError = null) }
        scope.launch(Dispatchers.IO) {
            try {
                action()
            } catch (error: Exception) {
                _uiState.update { it.copy(emulatorError = error.message ?: "adb failed") }
            } finally {
                _uiState.update { it.copy(busySerial = null) }
                refreshEmulators()
            }
        }
    }
}
