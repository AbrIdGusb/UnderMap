package com.example.undermap.data.repos.mappers

import androidx.compose.ui.geometry.Offset
import com.example.undermap.data.models.Airport
import com.example.undermap.data.models.BorderLine
import com.example.undermap.data.models.Isle
import com.example.undermap.data.models.Sight
import com.example.undermap.domain.models.Point
import com.example.undermap.domain.models.RoundedBorder
import com.example.undermap.domain.models.RoundedCorner
import com.example.undermap.domain.models.RoundedPolylineResult
import com.example.undermap.domain.models.StraightEdge
import com.example.undermap.ui.models.MapAirport
import com.example.undermap.ui.models.MapBorderLine
import com.example.undermap.ui.models.MapBorderLineRounded
import com.example.undermap.ui.models.MapDecor
import com.example.undermap.ui.models.MapIsle
import com.example.undermap.ui.models.MapRadiusCorner
import com.example.undermap.ui.models.MapSight

fun toMapDecor(
    border: BorderLine,
    borderRounded: RoundedBorder,
    borderLake: BorderLine,
    borderLakeRounded: RoundedBorder,
    lake: BorderLine,
    lakeRounded: RoundedBorder,
    airports: List<Airport>,
    isles: List<Isle>,
    sights: List<Sight>
): MapDecor {
    return MapDecor(
        borders = toUiBorderLine(border, borderRounded),
        bordersLake = toUiBorderLine(borderLake, borderLakeRounded),
        lake = toUiBorderLine(lake, lakeRounded),
        islands = isles.map { it.toUi() },
        airports = airports.map { it.toUi() },
        sights = sights.map { it.toUi() }
    )
}

private fun toUiBorderLine(dto: BorderLine, rounded: RoundedBorder): MapBorderLine = MapBorderLine(
    color = dto.color,
    width = dto.width,
    verticesStraight = rounded.lineStraight,
    verticesRounded = rounded.lineRounded.toUi()
)

private fun RoundedPolylineResult.toUi(): MapBorderLineRounded = MapBorderLineRounded(
    centers = centers.map { it.toOffset() },
    corners = corners.map { it.toUi() },
    edges = edges.map { it.toUi() }
)

private fun RoundedCorner.toUi(): MapRadiusCorner = MapRadiusCorner(
    vertexIndex = vertexIndex,
    center = center.toOffset(),
    radius = radius,
    tangentIn = tangentIn.toOffset(),
    tangentOut = tangentOut.toOffset()
)

private fun StraightEdge.toUi(): Pair<Offset, Offset> = start.toOffset() to end.toOffset()

private fun Point.toOffset(): Offset = Offset(x.toFloat(), y.toFloat())

private fun Isle.toUi(): MapIsle = MapIsle(
    id = id,
    vertices = vertices.map { it.x to it.y }
)

private fun Airport.toUi(): MapAirport = MapAirport(
    id = id,
    radius = radius,
    pos = pos.x to pos.y,
    buses = buses.map { bus -> bus.map { it.x to it.y } }
)

private fun Sight.toUi(): MapSight = MapSight(
    id = id,
    name = name,
    path = path,
    pos = pos.x to pos.y
)