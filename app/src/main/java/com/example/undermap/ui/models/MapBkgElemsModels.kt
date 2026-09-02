package com.example.undermap.ui.models

import androidx.compose.ui.geometry.Offset

data class MapBorderLine(
    val color: String,
    val width: Int,
    val verticesStraight: List<Pair<Int, Int>>,
    val verticesRounded: MapBorderLineRounded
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

data class MapRadiusCorner(
    val vertexIndex: Int,   // индекс исходной вершины в списке points
    val center: Offset,      // центр окружности скругления
    val radius: Double,     // фактический радиус (может быть меньше запрошенного, если не хватило места на соседних рёбрах)
    val tangentIn: Offset,   // точка касания на входящем ребре
    val tangentOut: Offset   // точка касания на исходящем ребре
)

data class MapBorderLineRounded(
    val centers: List<Offset>,          // только центры окружностей, в порядке прохождения вершин
    val corners: List<MapRadiusCorner>,  // подробности по каждому скруглению (радиус, точки касания)
    val edges: List<Pair<Offset, Offset>>      // прямые участки между скруглениями
)