package com.example.undermap.ui.models

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.undermap.data.repos.DecorReposImpl
import com.example.undermap.data.repos.GraphReposImpl
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Rect
import com.example.undermap.ui.models.POINTS_MAX

object MapGraphCache {
    lateinit var mapGraph: MapGraph

    fun load(context: Context){
        mapGraph = GraphReposImpl().getMapGraph(context)
    }
}

object MapDecorationDataCache {
    lateinit var mapDecor: MapDecor

    fun load(context: Context){
        mapDecor = DecorReposImpl().getDecorData(context)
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

    // --- внешняя граница суши ---
    val bordersPath: Path = polylinePath(decor.borders.vertices.toOffsets())
    val bordersColor: Color = parseHexColor(decor.borders.color)
    val bordersWidth: Float = decor.borders.width.toFloat()

    // --- граница озера ---
    val bordersLakePath: Path = polylinePath(decor.bordersLake.vertices.toOffsets())
    val bordersLakeColor: Color = parseHexColor(decor.bordersLake.color)
    val bordersLakeWidth: Float = decor.bordersLake.width.toFloat()

    // --- заливка озера ---
    val lakePath: Path = polylinePath(decor.lake.vertices.toOffsets())
    val lakeColor: Color = parseHexColor(decor.lake.color)

    // --- острова ---
    val islandPaths: Map<Int, Path> = decor.islands.associate { isle ->
        isle.id to polylinePath(isle.vertices.toOffsets())
    }

    // --- аэропорты ---
    val airportBusPaths: Map<Int, List<Path>> = decor.airports.associate { airport ->
        airport.id to airport.buses.map { route -> polylinePath(route.toOffsets()) }
    }
    val airportCenters: Map<Int, Offset> = decor.airports.associate { airport ->
        airport.id to Offset(airport.pos.first.toFloat(), airport.pos.second.toFloat())
    }
    val airportRadii: Map<Int, Float> = decor.airports.associate { it.id to it.radius }

    // --- достопримечательности ---
    val sightPositions: Map<Int, Offset> = decor.sights.associate { sight ->
        sight.id to Offset(sight.pos.first.toFloat(), sight.pos.second.toFloat())
    }
    val sightDrawableIds: Map<Int, Int> = decor.sights.associate { it.id to it.path }
}