package com.example.undermap.domain.usecases

import com.example.undermap.data.repos.RouteHistoryReposImpl
import com.example.undermap.data.repos.StationHistoryReposImpl
import com.example.undermap.data.sources.local.SearchHistoryManager
import com.example.undermap.domain.models.DataStation
import com.example.undermap.domain.models.GraphCache
import com.example.undermap.domain.repos.RouteHistoryRepos
import com.example.undermap.domain.repos.StationHistoryRepos
import com.example.undermap.ui.models.StationSearchResult
import com.example.undermap.ui.models.toSearchResult
import kotlinx.coroutines.CoroutineScope

class SearchHistoryUseCase(
    private val stationRepos: StationHistoryRepos,
    private val routeRepos: RouteHistoryRepos
) {
    private val stations: Map<Int, DataStation> = GraphCache.dataGraph.stationsById

    suspend fun syncSearchHistory(searchedStationId: Int = -1): List<StationSearchResult> {


        val rawIds = stationRepos.trackStationSearch(searchedStationId)

        return rawIds.mapNotNull { stations[it]?.toSearchResult() }
    }

    suspend fun syncFavRoutes(routeIds: Pair<Int, Int> = Pair(-1, -1)): List<Pair<StationSearchResult, StationSearchResult>> {

        routeRepos.trackRouteBuilt(routeIds.first, routeIds.second)
        val rawIds = routeRepos.frequentRoutes.value

        return rawIds.mapNotNull { (fromId, toId) ->
            Pair(
                stations[fromId]?.toSearchResult() ?: return@mapNotNull null,
                stations[toId]?.toSearchResult() ?: return@mapNotNull null
            )
        }
    }
}