package com.example.undermap.ui.models

data class RouteState(
    val firstSelectedId: Int = -1,
    val secondSelectedId: Int = -1,
    val route: MapRoute? = null
)

data class PopupData(
    val isActive: Boolean,
    val numStations: Int = 0,
    val stations: List<MapStation?>?,
    var activeStation: MapStation? = stations?.first(),
    var timeLeft: Int = -1,
    var timeRight: Int = -1,
)

data class CurrentStation(
    var id: Int,
    val isFirst: Boolean
)