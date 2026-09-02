package com.example.undermap.data.repos

import android.content.Context
import com.example.undermap.data.models.BorderLine
import com.example.undermap.data.models.MapDataDTO
import com.example.undermap.data.repos.mappers.toMapDecor
import com.example.undermap.data.sources.local.MapDecorManager
import com.example.undermap.domain.algs.computeWindingSign
import com.example.undermap.domain.algs.roundPolyline
import com.example.undermap.domain.models.BackgroundLines
import com.example.undermap.domain.models.Point
import com.example.undermap.domain.models.RoundedBorder
import com.example.undermap.domain.repos.DecorRepos
import com.example.undermap.ui.models.MapDecor
import com.example.undermap.ui.models.MapDecorationDataCache.mapDecor

class DecorReposImpl(
    private val manager: MapDecorManager = MapDecorManager(),
    private val context: Context
) : DecorRepos {

    override fun getDecorData(context: Context): MapDecor {
        val mapData: MapDataDTO = manager.parse(context)
        val borders = mapData.borders

        return toMapDecor(
            border = borders.border,
            borderRounded = borders.border.toRoundedBorder(),
            borderLake = borders.borderLake,
            borderLakeRounded = borders.borderLake.toRoundedBorder(),
            lake = borders.lake,
            lakeRounded = borders.lake.toRoundedBorder(),
            airports = mapData.airports,
            isles = mapData.isles,
            sights = mapData.sights
        )
    }

    private fun BorderLine.toRoundedBorder(): RoundedBorder {
        val straight = vertices.map { it.x to it.y }
        val points = vertices.map { (x, y) -> Point(x.toDouble(), y.toDouble()) }
        val winding = computeWindingSign(points)
        return RoundedBorder(
            lineStraight = straight,
            lineRounded = roundPolyline(points, radius = borderRadius.toDouble(), windingSign = winding)
        )
    }
}