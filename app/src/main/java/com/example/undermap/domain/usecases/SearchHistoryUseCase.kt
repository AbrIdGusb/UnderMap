package com.example.undermap.domain.usecases

import com.example.undermap.data.repos.RouteHistoryReposImpl
import com.example.undermap.data.repos.StationHistoryReposImpl
import com.example.undermap.data.sources.local.SearchHistoryManager
import com.example.undermap.domain.models.DataStation
import com.example.undermap.domain.models.GraphCache
import com.example.undermap.ui.models.StationSearchResult
import com.example.undermap.ui.models.toSearchResult
import kotlinx.coroutines.CoroutineScope

class SearchHistoryUseCase(
    private val historyManager: SearchHistoryManager
) {
    private val stations: Map<Int, DataStation> = GraphCache.dataGraph.stationsById

    suspend fun syncSearchHistory(scope: CoroutineScope, searchedStationId: Int = -1): List<StationSearchResult> {

        val repos = StationHistoryReposImpl(
            historyManager = historyManager,
            externalScope = scope
        )

        val rawIds = repos.trackStationSearch(searchedStationId)

        return rawIds.mapNotNull { stations[it]?.toSearchResult() }
    }

    suspend fun syncFavRoutes(scope: CoroutineScope, routeIds: Pair<Int, Int> = Pair(-1, -1)): List<Pair<StationSearchResult, StationSearchResult>> {

        val repos = RouteHistoryReposImpl(
            historyManager = historyManager,
            externalScope = scope
        )
        repos.trackRouteBuilt(routeIds.first, routeIds.second)
        val rawIds = repos.frequentRoutes.value

        return rawIds.mapNotNull { (fromId, toId) ->
            Pair(
                stations[fromId]?.toSearchResult() ?: return@mapNotNull null,
                stations[toId]?.toSearchResult() ?: return@mapNotNull null
            )
        }
    }
}