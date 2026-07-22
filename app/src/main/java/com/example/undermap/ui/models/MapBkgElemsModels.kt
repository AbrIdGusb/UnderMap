package com.example.undermap.ui.models

import androidx.compose.ui.geometry.Offset

data class MapBorderLine(
    val color: String,
    val width: Int,
    val vertices: List<Pair<Int, Int>>
)

data class MapIsle(
    val id: Int,
    val vertices: List<Pair<Int, Int>>
)

data class MapAirport(
    val id: Int,
    val radius: Float,
    val pos: Pair<Int, Int>,
    val buses: List<List<Pair<Int, Int>>>,
)

data class MapSight(
    val id: Int,
    val name: String,
    val path: Int,
    val pos: Pair<Int, Int>,
)

data class MapDecor(
    val borders: MapBorderLine,
    val bordersLake: MapBorderLine,
    val lake: MapBorderLine,
    val islands: List<MapIsle>,
    val airports: List<MapAirport>,
    val sights: List<MapSight>
)