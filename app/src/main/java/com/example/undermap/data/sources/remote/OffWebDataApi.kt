package com.example.undermap.data.sources.remote

import com.example.undermap.data.models.AlertDTO
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString


class AlertsGetter {

    val url = "https://www.ttc.ca/ttcapi/routedetail//getallroutesandstopsalerts"

    suspend fun getAlerts(): String {
        val getter = ByUrlGetter()
        return getter.fetchTextFromUrl(url)
    }
}


class NextTrainTimeGetter {

    val baseURL = "https://ntas.ttc.ca/api/ntas/get-next-train-time/"

    suspend fun getNextTrainTime(code: Int): String {
        val url = baseURL + code
        val getter = ByUrlGetter()
        return getter.fetchTextFromUrl(url)
    }
}