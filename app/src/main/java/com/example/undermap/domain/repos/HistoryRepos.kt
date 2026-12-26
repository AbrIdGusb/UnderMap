package com.example.undermap.domain.repos

import kotlinx.coroutines.flow.StateFlow

interface StationHistoryRepos {
    val frequentStations: StateFlow<List<Int>>
    suspend fun trackStationSearch(stationId: Int): List<Int>
}

interface RouteHistoryRepos {
    val frequentRoutes: StateFlow<List<Pair<Int, Int>>>
    suspend fun trackRouteBuilt(fromStationId: Int, toStationId: Int)
}