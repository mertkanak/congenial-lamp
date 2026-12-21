package app.myproxy.ui

import app.myproxy.maplocal.MapLocalRule
import app.myproxy.maplocal.MapLocalStore
import app.myproxy.model.HttpFlowItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class MapLocalStateHolder(
    private val store: MapLocalStore,
) {
    private val _uiState = MutableStateFlow(MapLocalUiState())
    val uiState: StateFlow<MapLocalUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        runCatching { store.load() }
            .onSuccess { rules -> _uiState.update { it.copy(rules = rules, error = null) } }
            .onFailure { error -> _uiState.update { it.copy(error = error.message ?: "Could not read Map Local rules") } }
    }

    fun onAdd() {
        _uiState.update {
            it.copy(
                draft = MapLocalDraft(id = UUID.randomUUID().toString()),
                notice = null,
                error = null,
            )
        }
    }

    fun onEdit(rule: MapLocalRule) {
        val body = runCatching { store.readBody(rule) }.getOrDefault("")
        _uiState.update {
            it.copy(
                draft = MapLocalDraft(
                    id = rule.id,
                    enabled = rule.enabled,
                    method = rule.method.orEmpty(),
                    urlPattern = rule.urlPattern,
                    status = rule.status.toString(),
                    headers = rule.headers.entries.joinToString("\n") { entry -> "${entry.key}: ${entry.value}" },
                    body = body,
                    filePath = rule.filePath,
                ),
                notice = null,
                error = null,
            )
        }
    }

    fun startFromFlow(flow: HttpFlowItem) {
        val body = when (flow.responseBody.kind) {
            app.myproxy.model.BodyKind.Text -> BodyFormatter.prettyJsonOrNull(flow.responseBody.text.orEmpty())
                ?: flow.responseBody.text.orEmpty()
            else -> ""
        }
        val headers = flow.responseHeaders
            .filterNot { it.name.equals("Content-Length", ignoreCase = true) }
            .joinToString("\n") { "${it.name}: ${it.value}" }
            .ifBlank { "Content-Type: application/json" }
        _uiState.update {
            it.copy(
                draft = MapLocalDraft(
                    id = UUID.randomUUID().toString(),
                    enabled = true,
                    method = flow.method,
                    urlPattern = flow.url,
                    status = (flow.status ?: 200).toString(),
                    headers = headers,
                    body = body,
                ),
                notice = if (flow.responseBody.kind == app.myproxy.model.BodyKind.Binary) {
                    "Binary body was not copied. Type the response you want to return."
                } else {
                    "Edit the response, then save. Matching requests will get this body."
                },
                error = null,
            )
        }
    }

    fun onDraftChange(draft: MapLocalDraft) {
        _uiState.update { it.copy(draft = draft) }
    }

    fun onCancelEdit() {
        _uiState.update { it.copy(draft = null, notice = null, error = null) }
    }

    fun onSaveDraft() {
        val draft = _uiState.value.draft ?: return
        val status = draft.status.toIntOrNull()
        if (draft.urlPattern.isBlank() || status == null) {
            _uiState.update { it.copy(error = "URL pattern and status are required.") }
            return
        }
        val id = draft.id ?: UUID.randomUUID().toString()
        val bodyFile = runCatching { store.writeBody(id, draft.body) }.getOrElse { error ->
            _uiState.update { it.copy(error = error.message ?: "Could not save the response body") }
            return
        }
        val rule = MapLocalRule(
            id = id,
            enabled = draft.enabled,
            method = draft.method.trim().ifBlank { null },
            urlPattern = draft.urlPattern.trim(),
            status = status,
            headers = parseHeaders(draft.headers),
            filePath = bodyFile.toAbsolutePath().toString(),
        )
        val next = _uiState.value.rules.filterNot { it.id == rule.id } + rule
        persist(next, notice = "Saved Map Local rule.")
        _uiState.update { it.copy(draft = null) }
    }

    fun onToggle(id: String, enabled: Boolean) {
        persist(_uiState.value.rules.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun onDelete(id: String) {
        persist(_uiState.value.rules.filterNot { it.id == id }, notice = "Deleted Map Local rule.")
    }

    fun createFromFlow(flow: HttpFlowItem): String? {
        return runCatching {
            val rule = store.createFromFlow(flow)
            val next = store.load() + rule
            store.save(next)
            _uiState.update {
                it.copy(
                    rules = next,
                    notice = if (flow.responseBody.kind == app.myproxy.model.BodyKind.Binary) {
                        "Rule saved. Binary response bodies are not copied; edit the file path if needed."
                    } else {
                        "Saved response body and opened Map Local."
                    },
                    error = null,
                )
            }
            rule.id
        }.getOrElse { error ->
            _uiState.update { it.copy(error = error.message ?: "Could not create Map Local rule") }
            null
        }
    }

    private fun persist(rules: List<MapLocalRule>, notice: String? = null) {
        runCatching { store.save(rules) }
            .onSuccess { _uiState.update { it.copy(rules = rules, error = null, notice = notice) } }
            .onFailure { error -> _uiState.update { it.copy(error = error.message ?: "Could not write Map Local rules") } }
    }

    private fun parseHeaders(raw: String): Map<String, String> {
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains(":") }
            .associate { line ->
                val index = line.indexOf(':')
                line.substring(0, index).trim() to line.substring(index + 1).trim()
            }
    }
}
