package app.myproxy.ui

import app.myproxy.maplocal.MapLocalRule

data class MapLocalDraft(
    val id: String? = null,
    val enabled: Boolean = true,
    val method: String = "",
    val urlPattern: String = "",
    val status: String = "200",
    val headers: String = "Content-Type: application/json",
    val body: String = "",
    val filePath: String = "",
)

data class MapLocalUiState(
    val rules: List<MapLocalRule> = emptyList(),
    val draft: MapLocalDraft? = null,
    val error: String? = null,
    val notice: String? = null,
)
