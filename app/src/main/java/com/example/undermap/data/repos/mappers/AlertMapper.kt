package com.example.undermap.data.repos.mappers

import com.example.undermap.data.models.AlertDTO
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
        return AlertDTO(
            id = raw.id.toIntOrNull() ?: -1,
            stopIDList = raw.stopIDList,
            route = raw.route.substringBefore(",").toIntOrNull() ?: -1,
            activePeriod = listOf(raw.activePeriod.start, raw.activePeriod.end),
            headerText = raw.headerText,
            severity = raw.severityOrder.toString(),
            effect = raw.effectDesc,
            direction = raw.direction ?: ""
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
        val timeStart = LocalDateTime.ofInstant(Instant.parse(dto.activePeriod[0]), ZoneId.systemDefault())
        val timeEnd = LocalDateTime.ofInstant(Instant.parse(dto.activePeriod[1]), ZoneId.systemDefault())

        return Alert(
            id = dto.id,
            stopIds = dto.stopIDList.map { s -> graph.stationsByName[s]?.id ?: -1 },
            type = 0,
            activePeriod = Pair(timeStart, timeEnd),
            content = dto.headerText
        )
    }

    // Теперь принимает единый JSON ответа, а не список строк-алертов
    fun mapAlerts(responseJson: String, graph: DataGraph): List<Alert> {
        return extractSubwayAlerts(responseJson).map { dto -> parseAlert(dto, graph) }
    }
}