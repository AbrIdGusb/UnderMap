package com.example.undermap.data.sources.local

import android.content.Context
import com.example.undermap.data.models.Airport
import com.example.undermap.data.models.BorderLine
import com.example.undermap.data.models.Borders
import com.example.undermap.data.models.Isle
import com.example.undermap.data.models.MapDataDTO
import com.example.undermap.data.models.Point
import com.example.undermap.data.models.Sight
import org.json.JSONArray
import org.json.JSONObject

class MapDecorManager {

    fun parse(context: Context): MapDataDTO {
        val jsonString = context.assets.open("subway/decor.json").bufferedReader().use { it.readText() }
        return parseMapData(JSONObject(jsonString))
    }

    private fun parseMapData(root: JSONObject): MapDataDTO {
        val bordersObj = root.getJSONObject("borders")

        val borders = Borders(
            border = parseBorderLine(bordersObj.getJSONObject("border")),
            borderLake = parseBorderLine(bordersObj.getJSONObject("borderLake")),
            lake = parseBorderLine(bordersObj.getJSONObject("lake"))
        )

        return MapDataDTO(
            borders = borders,
            airports = parseArray(root.getJSONArray("airports")) { parseAirport(it) },
            isles = parseArray(root.getJSONArray("isles")) { parseIsle(it) },
            sights = parseArray(root.getJSONArray("sights")) { parseSight(it) }
        )
    }

    private fun parseBorderLine(obj: JSONObject): BorderLine {
        return BorderLine(
            color = obj.getString("color"),
            width = obj.getInt("width"),
            borderRadius = obj.getInt("borderRadius"),
            vertices = parseVertices(obj.getJSONArray("vertices"))
        )
    }

    private fun parseIsle(obj: JSONObject): Isle {
        return Isle(
            id = obj.getInt("id"),
            vertices = parseVertices(obj.getJSONArray("vertices"))
        )
    }

    private fun parseAirport(obj: JSONObject): Airport {
        val busesArr = obj.getJSONArray("buses")
        val buses = mutableListOf<List<Point>>()
        for (i in 0 until busesArr.length()) {
            buses.add(parseVertices(busesArr.getJSONArray(i)))
        }

        return Airport(
            id = obj.getInt("id"),
            radius = obj.getDouble("radius").toFloat(),
            pos = parsePoint(obj.getJSONArray("pos")),
            buses = buses
        )
    }

    private fun parseSight(obj: JSONObject): Sight {
        return Sight(
            id = obj.getInt("id"),
            name = obj.getString("name"),
            path = obj.getInt("path"),
            pos = parsePoint(obj.getJSONArray("pos"))
        )
    }

    private fun parsePoint(arr: JSONArray): Point {
        return Point(arr.getInt(0), arr.getInt(1))
    }

    private fun parseVertices(arr: JSONArray): List<Point> {
        val result = mutableListOf<Point>()
        for (i in 0 until arr.length()) {
            result.add(parsePoint(arr.getJSONArray(i)))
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