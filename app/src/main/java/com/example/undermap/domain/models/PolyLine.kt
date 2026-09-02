package com.example.undermap.domain.models

import kotlin.math.hypot

data class Point(val x: Double, val y: Double) {
    operator fun plus(o: Point) = Point(x + o.x, y + o.y)
    operator fun minus(o: Point) = Point(x - o.x, y - o.y)
    operator fun times(k: Double) = Point(x * k, y * k)
    fun length() = hypot(x, y)
    fun normalized(): Point {
        val l = length()
        return if (l < 1e-12) Point(0.0, 0.0) else Point(x / l, y / l)
    }
    infix fun dot(o: Point) = x * o.x + y * o.y
}

/** Прямой участок ломаной, не затронутый скруглением */
data class StraightEdge(val start: Point, val end: Point)

/** Скругление одного угла */
data class RoundedCorner(
    val vertexIndex: Int,   // индекс исходной вершины в списке points
    val center: Point,      // центр окружности скругления
    val radius: Double,     // фактический радиус (может быть меньше запрошенного, если не хватило места на соседних рёбрах)
    val tangentIn: Point,   // точка касания на входящем ребре
    val tangentOut: Point   // точка касания на исходящем ребре
)

data class RoundedPolylineResult(
    val centers: List<Point>,          // только центры окружностей, в порядке прохождения вершин
    val corners: List<RoundedCorner>,  // подробности по каждому скруглению (радиус, точки касания)
    val edges: List<StraightEdge>      // прямые участки между скруглениями
)