package com.example.undermap.domain.usecases

import com.example.undermap.domain.models.DataStation
import com.example.undermap.domain.models.GraphCache
import kotlin.comparisons.compareBy

class SearchStationsUseCase(
) {

    private val stations: Map<Int, DataStation> = GraphCache.dataGraph.stationsById

    operator fun invoke(query: String): List<DataStation> {
        val normalizedQuery = query.trim().lowercase()
        if (normalizedQuery.isEmpty()) return emptyList()

        return stations.values
            .filter { it.name.lowercase().contains(normalizedQuery) }
            .sortedWith(
                compareBy(
                    { station -> if (station.name.lowercase().startsWith(normalizedQuery)) 0 else 1 },
                    { station -> station.name },
                ),
            )
            .map { it } // <-- маппинг на выходе UseCase
    }
}