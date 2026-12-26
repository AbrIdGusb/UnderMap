package com.example.undermap.data.repos.mappers

import android.util.Log
import com.example.undermap.data.models.AlertDTO
import com.example.undermap.data.models.RawActivePeriod
import com.example.undermap.data.models.RawAlertsResponse
import com.example.undermap.data.models.RawRouteAlert
import com.example.undermap.domain.models.Alert
import com.example.undermap.domain.models.DataGraph
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class AlertMapper {

    private val json = Json { ignoreUnknownKeys = true }

    private fun toAlertDTO(raw: RawRouteAlert): AlertDTO {
        val startTime = raw.childAlerts.firstOrNull()?.startTime ?: "1970-01-01T00:00:00Z"
        val endTime = raw.childAlerts.lastOrNull()?.endTime ?: "1970-01-01T00:00:00Z"

        return AlertDTO(
            id = raw.id.toIntOrNull() ?: -1,
            stopIDList = raw.stopIDList,
            route = raw.route.substringBefore(",").toIntOrNull() ?: -1,
            activePeriod = listOf(startTime, endTime),
            childAlerts = raw.childAlerts.map { listOf(it.startTime, it.endTime) },
            headerText = raw.headerText,
            severity = raw.severityOrder.toString(),
            effect = raw.effectDesc,
            direction = raw.direction ?: "",
            stopStart = raw.stopStart,
            stopEnd = raw.stopEnd
        )
    }

    // Фильтрует только Subway-алерты из полного ответа и мапит их в AlertDTO
    fun extractSubwayAlerts(responseJson: String): List<AlertDTO> {
        val response = json.decodeFromString<RawAlertsResponse>(responseJson)
        return response.routeAlerts
            .filter { it.routeType == "Subway" }
            .map { toAlertDTO(it) }
    }

    private fun parseAlert(dto: AlertDTO, graph: DataGraph): Alert {
        val zeroZone = ZoneId.of("UTC")
        val timeStart = LocalDateTime.ofInstant(
            Instant.parse(dto.activePeriod[0]),
            zeroZone
        )
        val timeEnd = LocalDateTime.ofInstant(
            Instant.parse(dto.activePeriod[1]),
            zeroZone
        )
        Log.w("AlertMapper", "Parsed alert: ${(timeStart) to timeEnd}")
        Log.w("AlertMapper", "Parsed alert: ${(dto.stopStart) to dto.stopEnd}")

        return Alert(
            id = dto.id,
            stopIds = dto.stopIDList.map { s -> graph.stationsByName[s]?.id ?: -1 },
            stopEnds = (graph.stationsByName[dto.stopStart]?.id ?: -1)
                    to (graph.stationsByName[dto.stopEnd]?.id ?: -1),
            type = dto.severity.toIntOrNull() ?: -1,
            activePeriod = Pair(timeStart, timeEnd),
            content = dto.headerText,
            route = dto.route,
            header = dto.effect,
        )
    }

    // Теперь принимает единый JSON ответа, а не список строк-алертов
    fun mapAlerts(responseJson: String, graph: DataGraph): List<Alert> {
        return extractSubwayAlerts(responseJson).map { dto -> parseAlert(dto, graph) }
    }
}