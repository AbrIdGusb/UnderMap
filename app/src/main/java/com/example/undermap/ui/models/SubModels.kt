package com.example.undermap.ui.models

import com.example.undermap.domain.models.DataStation

data class MapRoute(
    val stations: List<MapStation>,
    val transits: List<MapTransitGroup>,
    val connections: List<MapConnection>,
    val timeMins: Int
)

// ===== domain: UI-модель результата поиска =====

data class StationSearchResult(
    val id: Int,
    val name: String,
    val lineNumber: Int,
)

sealed interface CurtainRequest {
    data object Closed : CurtainRequest
    data class Open(val isFirst: Boolean) : CurtainRequest
}

/** Маппер DataStation -> StationSearchResult. */
fun DataStation.toSearchResult(): StationSearchResult =
    StationSearchResult(id = id, name = name, lineNumber = lineNumber)
