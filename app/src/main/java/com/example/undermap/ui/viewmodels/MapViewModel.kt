package com.example.undermap.ui.viewmodels

import android.util.Log
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.undermap.domain.usecases.FindRouteUseCase
import com.example.undermap.domain.usecases.GetNextTrainsUseCase
import com.example.undermap.domain.usecases.ProcessAlertsUseCase
import com.example.undermap.ui.models.CurrentStation
import com.example.undermap.ui.models.MapConnection
import com.example.undermap.ui.models.MapGraphCache
import com.example.undermap.ui.models.MapRoute
import com.example.undermap.ui.models.MapStation
import com.example.undermap.ui.models.PopupData
import com.example.undermap.ui.models.RouteState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MapViewModel : ViewModel() {

    private val _curtainState = mutableStateOf(Pair<Boolean, Boolean>(false, false))
    val curtainState: MutableState<Pair<Boolean, Boolean>> = _curtainState

    private val _routeState = mutableStateOf(RouteState(-1, -1, null))
    val routeState: MutableState<RouteState> = _routeState

    private val _popupData = mutableStateOf(PopupData(false, 0, null))
    val popupData: MutableState<PopupData> = _popupData

    private val _currentStation = mutableStateOf(CurrentStation(-1, true))
    val currentStation: MutableState<CurrentStation> = _currentStation

    private var trainUpdateJob: Job? = null

    suspend fun updateNextTrainTime(){
        val times = _popupData.value.activeStation?.id?.let { GetNextTrainsUseCase().getNextTrainTime(it) }
        _popupData.value = PopupData(true, _popupData.value.numStations, _popupData.value.stations, _popupData.value.activeStation, times?.first?:-1, times?.second?:-1)
        Log.d("timesUpd", "updated times: ${times?.first} ${times?.second}")
    }

    fun callDialog(station: MapStation?){
        if (station != null) {
            Log.d("tap", "tapped station: ${station.label.text} ${station.transitGroup}")
            val stations = if (station.transitGroup == null || station.transitGroup == 0) {
                listOf(station)
            } else {
                MapGraphCache.mapGraph.transitGroups[station.transitGroup]!!.stations
                    .mapNotNull { stationId -> MapGraphCache.mapGraph.stations[stationId] }
            }
            _popupData.value = PopupData(true, stations.size, stations, station)
            startTrainUpdates()
        }
        else{
            _popupData.value = PopupData(false, _popupData.value.numStations, _popupData.value.stations, _popupData.value.activeStation)
            stopTrainUpdates()
            _currentStation.value = CurrentStation(-1, true)
        }
    }

    private fun startTrainUpdates() {
        stopTrainUpdates() // на случай если попап переоткрылся для другой станции
        trainUpdateJob = viewModelScope.launch {
            while (isActive) {
                updateNextTrainTime()
                delay(15_000)
            }
        }
    }

    private fun stopTrainUpdates() {
        trainUpdateJob?.cancel()
        trainUpdateJob = null
    }

    fun callRoute(s1: Int, s2: Int): MapRoute{
        val route = FindRouteUseCase().findRoute(s1, s2)
        val stations: MutableList<MapStation> = mutableListOf()
        route?.first?.forEach { id ->
            stations.add(MapGraphCache.mapGraph.stations[id]!!)
        }
        val conns: MutableList<MapConnection> = mutableListOf()
        MapGraphCache.mapGraph.connections.forEach { con ->
            if (route?.first?.contains(con.from)!! and route.first.contains(con.to)){
                conns.add(con)
            }
        }
        return MapRoute(stations, conns, route?.second?: 0)
    }

    fun setRouteEnd(stationId: Int, isStart: Boolean){
        _routeState.value = RouteState(if (isStart) stationId else _routeState.value.firstSelectedId, if (isStart) _routeState.value.secondSelectedId else stationId)
        if (_routeState.value.firstSelectedId != -1 && _routeState.value.secondSelectedId != -1) {
            val route = callRoute(_routeState.value.firstSelectedId, _routeState.value.secondSelectedId)
            _routeState.value = RouteState(_routeState.value.firstSelectedId, _routeState.value.secondSelectedId, route)
        }
    }

    fun nullifyRouteEnd(isStart: Boolean){
        _routeState.value = RouteState(if (isStart) -1 else _routeState.value.firstSelectedId, if (isStart) _routeState.value.secondSelectedId else -1, null)
    }

    fun handleTap(x: Float, y: Float) {
        var tappedStation: MapStation? = null;
        for (s in MapGraphCache.mapGraph.stations.values) {
            if (x - s.x in s.hitbox.x1..s.hitbox.x2
                && y - s.y in s.hitbox.y1..s.hitbox.y2){
                tappedStation = s
                break
            }
        }
        _currentStation.value = CurrentStation(tappedStation?.id ?: -1, true)
        callDialog(tappedStation)
    }

    fun setActiveStation(id: Int){
        Log.w("swap", "setActiveStation: $id")
        _currentStation.value = CurrentStation(id, true)
        val newActiveStation = MapGraphCache.mapGraph.stations[id]
        _popupData.value.activeStation = newActiveStation
        viewModelScope.launch {
            updateNextTrainTime()
                updateAlerts()
        }
    }

    suspend fun updateAlerts(){
        ProcessAlertsUseCase().execute()
    }

    fun openCurtain(isFirst: Boolean) {
        _curtainState.value = Pair(true, isFirst)
        Log.d("VM", "curtain opened")
    }

    fun closeCurtain() {
        _curtainState.value = Pair(false, _curtainState.value.second)
        Log.d("VM", "curtain closed")
    }
}