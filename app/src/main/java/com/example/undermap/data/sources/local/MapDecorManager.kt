package com.example.undermap.data.sources.local

import android.content.Context
import com.example.undermap.ui.models.MapAirport
import com.example.undermap.ui.models.MapBorderLine
import com.example.undermap.ui.models.MapDecor
import com.example.undermap.ui.models.MapIsle
import com.example.undermap.ui.models.MapSight
import org.json.JSONArray
import org.json.JSONObject

class MapDecorManager {

    fun parse(context: Context): MapDecor {

        val jsonString = context.assets.open("subway/decor.json").bufferedReader().use { it.readText() }

        val root = JSONObject(jsonString)

        val bordersObj = root.getJSONObject("borders")
        val border = parseBorderLine(bordersObj.getJSONObject("border"))
        val borderLake = parseBorderLine(bordersObj.getJSONObject("borderLake"))
        val lake = parseBorderLine(bordersObj.getJSONObject("lake"))

        val islands = parseArray(root.getJSONArray("isles")) { parseIsle(it) }
        val airports = parseArray(root.getJSONArray("airports")) { parseAirport(it) }
        val sights = parseArray(root.getJSONArray("sights")) { parseSight(it) }

        return MapDecor(
            borders = border,
            bordersLake = borderLake,
            lake = lake,
            islands = islands,
            airports = airports,
            sights = sights
        )
    }

    private fun parseBorderLine(obj: JSONObject): MapBorderLine {
        return MapBorderLine(
            color = obj.getString("color"),
            width = obj.getInt("width"),
            vertices = parseVertices(obj.getJSONArray("vertices"))
        )
    }

    private fun parseIsle(obj: JSONObject): MapIsle {
        return MapIsle(
            id = obj.getInt("id"),
            vertices = parseVertices(obj.getJSONArray("vertices"))
        )
    }

    private fun parseAirport(obj: JSONObject): MapAirport {
        val posArr = obj.getJSONArray("pos")
        val busesArr = obj.getJSONArray("buses")

        val buses = mutableListOf<List<Pair<Int, Int>>>()
        for (i in 0 until busesArr.length()) {
            buses.add(parseVertices(busesArr.getJSONArray(i)))
        }

        return MapAirport(
            id = obj.getInt("id"),
            radius = obj.getDouble("radius").toFloat(),
            pos = posArr.getInt(0) to posArr.getInt(1),
            buses = buses
        )
    }

    private fun parseSight(obj: JSONObject): MapSight {
        return MapSight(
            id = obj.getInt("id"),
            name = obj.getString("name"),
            path = obj.getInt("path"),
            pos = obj.getJSONArray("pos").let { it.getInt(0) to it.getInt(1) }
        )
    }

    private fun parseVertices(arr: JSONArray): List<Pair<Int, Int>> {
        val result = mutableListOf<Pair<Int, Int>>()
        for (i in 0 until arr.length()) {
            val pair = arr.getJSONArray(i)
            result.add(pair.getInt(0) to pair.getInt(1))
        }
        return result
    }

    private inline fun <T> parseArray(arr: JSONArray, transform: (JSONObject) -> T): List<T> {
        val result = mutableListOf<T>()
        for (i in 0 until arr.length()) {
            result.add(transform(arr.getJSONObject(i)))
        }
        return result
    }
}