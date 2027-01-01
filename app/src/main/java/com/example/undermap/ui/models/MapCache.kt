package com.example.undermap.ui.models

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.example.undermap.data.repos.DecorReposImpl
import com.example.undermap.data.repos.GraphReposImpl
import com.example.undermap.domain.models.Graph
import com.example.undermap.domain.repos.GraphRepos
import android.graphics.Color as AndroidColor

object MapGraphCache {
    lateinit var mapGraph: MapGraph

    fun load(repos: GraphRepos) {
        mapGraph = repos.getMapGraph()
    }
}

object MapDecorationDataCache {
    lateinit var mapDecor: MapDecor

    fun load(jsonString: String) {
        mapDecor = DecorReposImpl().getDecorData(jsonString)
    }
}

private fun parseHexColor(hex: String): Color = Color(AndroidColor.parseColor(hex))

private fun List<Pair<Int, Int>>.toOffsets(): List<Offset> =
    map { (x, y) -> Offset(x.toFloat(), y.toFloat()) }

private fun polylinePath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
}

class MapDecorationCache(decor: MapDecor) {

    // --- borders ---
    val bordersVertices: List<Offset> = decor.borders.verticesStraight.toOffsets()
    val bordersPath: Path = polylinePath(bordersVertices)
    val bordersColor: Color = parseHexColor(decor.borders.color)
    val bordersWidth: Float = decor.borders.width.toFloat()
    val bordersRounded: MapBorderLineRounded = decor.borders.verticesRounded // для шейдера

    // --- border lake ---
    val bordersLakeVertices: List<Offset> = decor.bordersLake.verticesStraight.toOffsets()
    val bordersLakePath: Path = polylinePath(bordersLakeVertices)
    val bordersLakeColor: Color = parseHexColor(decor.bordersLake.color)
    val bordersLakeWidth: Float = decor.bordersLake.width.toFloat()
    val bordersLakeRounded: MapBorderLineRounded = decor.bordersLake.verticesRounded // для шейдера

    // --- lake ---
    val lakeVertices: List<Offset> = decor.lake.verticesStraight.toOffsets()
    val lakePath: Path = polylinePath(lakeVertices)
    val lakeColor: Color = parseHexColor(decor.lake.color)
    val lakeWidth: Float = decor.lake.width.toFloat()
    val lakeRounded: MapBorderLineRounded = decor.lake.verticesRounded // для шейдера

    // --- islands ---
    val islandPaths: Map<Int, Path> = decor.islands.associate { isle ->
        isle.id to polylinePath(isle.vertices.toOffsets())
    }

    // --- airports ---
    val airportBusPaths: Map<Int, List<Path>> = decor.airports.associate { airport ->
        airport.id to airport.buses.map { route -> polylinePath(route.toOffsets()) }
    }
    val airportCenters: Map<Int, Offset> = decor.airports.associate { airport ->
        airport.id to Offset(airport.pos.first.toFloat(), airport.pos.second.toFloat())
    }
    val airportRadii: Map<Int, Float> = decor.airports.associate { it.id to it.radius }

    // --- sights ---
    val sightPositions: Map<Int, Offset> = decor.sights.associate { sight ->
        sight.id to Offset(sight.pos.first.toFloat(), sight.pos.second.toFloat())
    }
    val sightDrawableIds: Map<Int, Int> = decor.sights.associate { it.id to it.path }
}



enum class LineDirection { Up, Down }

object RouteLineSpec {
    val rowHeight = 32.dp
    val iconWidth = 12.dp
    val gap = 12.dp
    val circleRadius = 6.dp
    val circleStrokeWidth = 2.6.dp
    val lineStrokeWidth = 8.dp
}