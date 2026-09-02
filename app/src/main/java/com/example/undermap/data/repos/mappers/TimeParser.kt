package com.example.undermap.data.repos.mappers

import android.util.Log
import kotlin.collections.map
import org.json.JSONArray


class TimeParser {

    fun parseNextTrains(json: String): Int {
        return try {
            val jsonArray = JSONArray(json)
            val firstObject = jsonArray.getJSONObject(0)
            val nextTrainsString = firstObject.getString("nextTrains")

            nextTrainsString
                .split(",")
                .map { it.trim().toInt() }[0]
        } catch (e: Exception) {
            Log.e("TimeParser", "Failed to parse next trains: $json", e)
            -1
        }
    }
}