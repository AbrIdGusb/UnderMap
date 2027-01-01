package com.example.undermap.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.undermap.domain.models.DataStation
import com.example.undermap.domain.usecases.SearchHistoryUseCase
import com.example.undermap.domain.usecases.SearchStationsUseCase
import com.example.undermap.ui.models.StationSearchResult
import com.example.undermap.ui.models.toSearchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// ===== SearchViewModel =====

class SearchViewModel(
    private val searchHistoryUseCase: SearchHistoryUseCase,
    private val searchStationsUseCase: SearchStationsUseCase
) : ViewModel() {

    private val _runningSearch = MutableStateFlow(false)
    val runningSearch: StateFlow<Boolean> = _runningSearch.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<List<StationSearchResult>>(emptyList())
    val results: StateFlow<List<StationSearchResult>> = _results.asStateFlow()

    private val _recents = MutableStateFlow<List<StationSearchResult>>(emptyList())
    val recents: StateFlow<List<StationSearchResult>> = _recents.asStateFlow()

    init {
        viewModelScope.launch {
            _recents.value = searchHistoryUseCase.syncSearchHistory().toSearchResults()
        }
    }

    private val _favRoutes = MutableStateFlow<List<Pair<StationSearchResult, StationSearchResult>>>(emptyList())
    val favRoutes: StateFlow<List<Pair<StationSearchResult, StationSearchResult>>> = _favRoutes.asStateFlow()

    init {
        viewModelScope.launch {
            _favRoutes.value = searchHistoryUseCase.syncFavRoutes().toRouteResults()
        }
    }

    private var searchJob: Job? = null

    fun close() {
        _query.value = ""
        _results.value = emptyList()
        searchJob?.cancel()
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        searchJob?.cancel()

        if (newQuery.isBlank()) {
            _results.value = emptyList()
            return
        }

        searchJob = viewModelScope.launch {
            delay(150)
            _results.value = searchStationsUseCase(newQuery).toSearchResults()
        }
    }

    fun updateRecents(stationId: Int) {
        viewModelScope.launch {
            _recents.value = searchHistoryUseCase.syncSearchHistory(stationId).toSearchResults()
        }
        close()
    }

    fun updateRoutes(startId: Int, endId: Int) {
        viewModelScope.launch {
            _favRoutes.value = searchHistoryUseCase.syncFavRoutes(Pair(startId, endId)).toRouteResults()
        }
        close()
    }

    fun onSearchStart(query: String) {
        if (!query.isEmpty() || !_runningSearch.value) _runningSearch.value = true
        if (query.isEmpty()) onSearchEnd()
    }

    fun onSearchEnd() { _runningSearch.value = false }

    private fun List<DataStation>.toSearchResults() = map { it.toSearchResult() }

    private fun List<Pair<DataStation, DataStation>>.toRouteResults() =
        map { (from, to) -> from.toSearchResult() to to.toSearchResult() }
}