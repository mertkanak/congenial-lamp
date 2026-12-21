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
        _uiState.update { it.copy(draft = MapLocalDraft(), notice = null, error = null) }
    }

    fun onEdit(rule: MapLocalRule) {
        _uiState.update {
            it.copy(
                draft = MapLocalDraft(
                    id = rule.id,
                    enabled = rule.enabled,
                    method = rule.method.orEmpty(),
                    urlPattern = rule.urlPattern,
                    status = rule.status.toString(),
                    headers = rule.headers.entries.joinToString("\n") { entry -> "${entry.key}: ${entry.value}" },
                    filePath = rule.filePath,
                ),
                notice = null,
                error = null,
            )
        }
    }

    fun onDraftChange(draft: MapLocalDraft) {
        _uiState.update { it.copy(draft = draft) }
    }

    fun onCancelEdit() {
        _uiState.update { it.copy(draft = null) }
    }

    fun onSaveDraft() {
        val draft = _uiState.value.draft ?: return
        val status = draft.status.toIntOrNull()
        if (draft.urlPattern.isBlank() || draft.filePath.isBlank() || status == null) {
            _uiState.update { it.copy(error = "URL pattern, status, and file path are required.") }
            return
        }
        val rule = MapLocalRule(
            id = draft.id ?: UUID.randomUUID().toString(),
            enabled = draft.enabled,
            method = draft.method.trim().ifBlank { null },
            urlPattern = draft.urlPattern.trim(),
            status = status,
            headers = parseHeaders(draft.headers),
            filePath = draft.filePath.trim(),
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
