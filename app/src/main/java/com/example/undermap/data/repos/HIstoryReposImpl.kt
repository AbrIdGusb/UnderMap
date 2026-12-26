package com.example.undermap.data.repos

import com.example.undermap.data.sources.local.SearchHistoryManager
import com.example.undermap.domain.repos.RouteHistoryRepos
import com.example.undermap.domain.repos.StationHistoryRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StationHistoryReposImpl(
    private val historyManager: SearchHistoryManager,
    private val externalScope: CoroutineScope
) : StationHistoryRepos {

    private val _frequentStations = MutableStateFlow<List<Int>>(emptyList())
    override val frequentStations: StateFlow<List<Int>> = _frequentStations.asStateFlow()

    init {
        externalScope.launch(Dispatchers.IO) {
            _frequentStations.value = historyManager.getFrequentStations(limit = 10)
        }
    }

    override suspend fun trackStationSearch(stationId: Int): List<Int> {
        withContext(Dispatchers.IO) {
            if (stationId != -1) historyManager.trackStationSearch(stationId, maxHistorySize = 20)
            _frequentStations.value = historyManager.getFrequentStations(limit = 10)
        }
        return frequentStations.value
    }
}



class RouteHistoryReposImpl(
    private val historyManager: SearchHistoryManager,
    private val externalScope: CoroutineScope
) : RouteHistoryRepos {

    private val _frequentRoutes = MutableStateFlow<List<Pair<Int, Int>>>(emptyList())
    override val frequentRoutes: StateFlow<List<Pair<Int, Int>>> = _frequentRoutes.asStateFlow()

    init {
        externalScope.launch(Dispatchers.IO) {
            _frequentRoutes.value = historyManager.getFrequentRoutes(limit = 4)
        }
    }

    override suspend fun trackRouteBuilt(fromStationId: Int, toStationId: Int) {
        withContext(Dispatchers.IO) {
            if (fromStationId != -1 && toStationId != -1) historyManager.trackRouteBuilt(fromStationId, toStationId, maxHistorySize = 100)
            _frequentRoutes.value = historyManager.getFrequentRoutes(limit = 4)
        }
    }
}