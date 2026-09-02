package com.example.undermap.ui.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.undermap.domain.usecases.SearchStationsUseCase
import com.example.undermap.ui.models.MapStation
import com.example.undermap.ui.models.StationSearchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.collections.emptyList

// ===== SearchViewModel =====

// ===== SearchViewModel =====

class SearchViewModel: ViewModel() {

    private val searchStationsUseCase: SearchStationsUseCase = SearchStationsUseCase()


    private val examples = Pair<StationSearchResult, StationSearchResult> (
        StationSearchResult(1, "Vaughan", 1),
        StationSearchResult(2, "Kipling", 2)
    )
    private val exampleStations = listOf(examples.first, examples.second)
    private val exampleRoutes = listOf(examples, examples, examples, examples)


//    private val recentSearchesRepository: RecentSearchesRepository
//    private val stationsRepository: StationsRepository // резолв id -> DataStation

    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private val _runningSearch = MutableStateFlow(false)
    val runningSearch: StateFlow<Boolean> = _runningSearch.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<List<StationSearchResult>>(emptyList())
    val results: StateFlow<List<StationSearchResult>> = _results.asStateFlow()

    private val _recents = MutableStateFlow<List<StationSearchResult>>(exampleStations)
    val recents: StateFlow<List<StationSearchResult>> = _recents.asStateFlow()

    private val _favRoutes = MutableStateFlow<List<Pair<StationSearchResult, StationSearchResult>>>(exampleRoutes)
    val favRoutes: StateFlow<List<Pair<StationSearchResult, StationSearchResult>>> = _favRoutes.asStateFlow()

//    val recentStations: StateFlow<List<StationSearchResult>> = recentSearchesRepository.recentIds
//        .map { ids ->
//            val graph = stationsRepository.getGraph() // <-- подставь реальный метод
//            ids.mapNotNull { id -> graph.stationsById[id] }
//        }
//        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var searchJob: Job? = null

    fun open() {
        _isOpen.value = true
    }

    fun close() {
        _isOpen.value = false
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
            _results.value = searchStationsUseCase(newQuery)
        }
    }

//    fun onStationSelected(station: DataStation) {
//        viewModelScope.launch {
//            recentSearchesRepository.addRecent(station.id)
//        }
//        close()
//    }

    fun onSearchStart(query: String) {
        if (!query.isEmpty() || !_runningSearch.value) _runningSearch.value = true
        if (query.isEmpty()) onSearchEnd()
    }
    fun onSearchEnd(){ _runningSearch.value = false }
}