package com.example.undermap.domain.usecases

import com.example.undermap.domain.models.DataStation
import com.example.undermap.domain.models.GraphCache
import com.example.undermap.domain.repos.RouteHistoryRepos
import com.example.undermap.domain.repos.StationHistoryRepos

class SearchHistoryUseCase(
    private val stationRepos: StationHistoryRepos,
    private val routeRepos: RouteHistoryRepos
) {
    private val stations: Map<Int, DataStation> = GraphCache.dataGraph.stationsById

    suspend fun syncSearchHistory(searchedStationId: Int = -1): List<DataStation> {


        val rawIds = stationRepos.trackStationSearch(searchedStationId)

        return rawIds.mapNotNull { stations[it] }
    }

    suspend fun syncFavRoutes(routeIds: Pair<Int, Int> = Pair(-1, -1)): List<Pair<DataStation, DataStation>> {

        routeRepos.trackRouteBuilt(routeIds.first, routeIds.second)
        val rawIds = routeRepos.frequentRoutes.value

        return rawIds.mapNotNull { (fromId, toId) ->
            Pair(
                stations[fromId] ?: return@mapNotNull null,
                stations[toId] ?: return@mapNotNull null
            )
        }
    }
}