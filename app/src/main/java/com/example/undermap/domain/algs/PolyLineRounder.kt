package com.example.undermap.domain.algs

import com.example.undermap.domain.models.Point
import kotlin.math.*
import com.example.undermap.domain.models.RoundedCorner
import com.example.undermap.domain.models.RoundedPolylineResult
import com.example.undermap.domain.models.StraightEdge

/**
 * Строит скругление углов ломаной [points] окружностями радиуса [radius].
 *
 * Для каждой внутренней вершины находится окружность, вписанная в угол
 * и касающаяся обоих смежных рёбер. Если запрошенный радиус не помещается
 * (рёбра слишком короткие или угол слишком острый), радиус в этой вершине
 * локально уменьшается — см. RoundedCorner.radius.
 *
 * Вершины, лежащие почти на прямой (угол ~180°), скруглением не затрагиваются.
 *
 * [windingSign] — направление обхода всей фигуры (+1 или -1), нужно чтобы отличить
 * выпуклые вершины от вогнутых. Для вогнутых вершин центр скругления
 * дополнительно смещается внутрь фигуры на [concaveInwardShift] пикселей —
 * так глоу-эффект в шейдере не "проваливается" внутрь острого вогнутого угла.
 */
fun roundPolyline(
    points: List<Point>,
    radius: Double,
    windingSign: Double = 1.0,
    concaveInwardShift: Double = 60.0
): RoundedPolylineResult {
    require(radius >= 0.0) { "Радиус не может быть отрицательным" }

    if (points.size < 2) return RoundedPolylineResult(emptyList(), emptyList(), emptyList())
    if (points.size == 2 || radius == 0.0) {
        return RoundedPolylineResult(emptyList(), emptyList(), listOf(
            StraightEdge(
                points.first(),
                points.last()
            )
        ))
    }

    val n = points.size
    val cornerByVertex = HashMap<Int, RoundedCorner>()

    for (i in 1 until n - 1) {
        val prev = points[i - 1]
        val curr = points[i]
        val next = points[i + 1]

        val toPrevVec = prev - curr
        val toNextVec = next - curr
        val len1 = toPrevVec.length()
        val len2 = toNextVec.length()
        if (len1 < 1e-9 || len2 < 1e-9) continue // совпадающие точки

        val v1 = toPrevVec.normalized()
        val v2 = toNextVec.normalized()

        val cosAngle = (v1 dot v2).coerceIn(-1.0, 1.0)
        val angle = acos(cosAngle) // угол между рёбрами, 0..π

        if (angle > PI - 1e-6) continue   // почти прямая линия — скруглять нечего
        val halfAngle = angle / 2.0
        if (halfAngle < 1e-9) continue     // вырожденный разворот на месте

        var d = radius / tan(halfAngle)              // отступ от вершины до точки касания
        var effectiveRadius = radius

        // не даём скруглению "съесть" больше половины любого из смежных рёбер
        val maxD = 0.5 * min(len1, len2)
        if (d > maxD) {
            d = maxD
            effectiveRadius = d * tan(halfAngle)      // пересчитываем фактический радиус под урезанный отступ
        }

        val distToCenter = d / cos(halfAngle)
        val bisector = (v1 + v2).normalized()
        var center = curr + bisector * distToCenter

        val tangentIn = curr + v1 * d
        val tangentOut = curr + v2 * d

        // определяем вогнутость вершины и смещаем центр дальше внутрь фигуры
        val edgeIn = curr - prev
        val edgeOut = next - curr
        val cross = edgeIn.x * edgeOut.y - edgeIn.y * edgeOut.x
        val isConcave = (cross * windingSign) < 0.0

        if (isConcave) {
            val inwardDir = (center - curr).normalized()
            center += inwardDir * concaveInwardShift
            effectiveRadius = (
                    (center - tangentIn).length() +
                            (center - tangentOut).length()
                    ) / 2.0
        }

        cornerByVertex[i] = RoundedCorner(i, center, effectiveRadius, tangentIn, tangentOut)
    }

    val edges = (0 until n - 1).map { i ->
        val segStart = cornerByVertex[i]?.tangentOut ?: points[i]
        val segEnd = cornerByVertex[i + 1]?.tangentIn ?: points[i + 1]
        StraightEdge(segStart, segEnd)
    }

    val cornersList = (1 until n - 1).mapNotNull { cornerByVertex[it] }
    val centers = cornersList.map { it.center }

    return RoundedPolylineResult(centers, cornersList, edges)
}

/** Направление обхода ломаной/полигона: >0 — против часовой, <0 — по часовой. */
fun computeWindingSign(points: List<Point>): Double {
    var sum = 0.0
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        sum += a.x * b.y - b.x * a.y
    }
    return if (sum >= 0.0) 1.0 else -1.0
}