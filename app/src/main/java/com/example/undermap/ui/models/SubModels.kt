package com.example.undermap.ui.models

import com.example.undermap.domain.models.DataStation

data class MapRoute(
    val stations: List<MapStation>,
    val connections: List<MapConnection>,
    val timeMins: Int
)

// ===== domain: UI-модель результата поиска =====

data class StationSearchResult(
    val id: Int,
    val name: String,
    val lineNumber: Int,
)

/** Маппер DataStation -> StationSearchResult. */
fun DataStation.toSearchResult(): StationSearchResult =
    StationSearchResult(id = id, name = name, lineNumber = lineNumber)