package com.example.undermap.data.models

data class MapDataDTO(
    val borders: Borders,
    val airports: List<Airport>,
    val isles: List<Isle>,
    val sights: List<Sight>
)

data class Borders(
    val border: BorderLine,
    val borderLake: BorderLine,
    val lake: BorderLine
)

data class BorderLine(
    val color: String,
    val width: Int,
    val borderRadius: Int,
    val vertices: List<Point>
)

data class Airport(
    val id: Int,
    val radius: Float,
    val pos: Point,
    val buses: List<List<Point>>
)

data class Isle(
    val id: Int,
    val vertices: List<Point>
)

data class Sight(
    val id: Int,
    val name: String,
    val pos: Point,
    val path: Int
)

data class Point(
    val x: Int,
    val y: Int
)