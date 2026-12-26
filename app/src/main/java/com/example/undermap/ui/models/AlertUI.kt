package com.example.undermap.ui.screens.menu

import androidx.compose.ui.graphics.Color
import com.example.undermap.domain.models.Alert
import com.example.undermap.ui.models.MapLine
import java.time.LocalDateTime
import kotlin.Int
import kotlin.collections.List

/**
 * UI-модель одного алерта. Пока почти зеркалит домен, но отделена от
 * него намеренно: DateTime уже приведён к паре start/end без Pair-обёртки
 * с неймингом first/second, и это единственное место, которое нужно
 * будет поменять, если формат алерта в UI разойдётся с доменным
 * (например, появится locale-форматированная строка периода).
 */
data class AlertUiModel(
    val id: Int,
    val route: Int,
    val stopEnds: Pair<Int, Int>,
    val type: Int,
    val header: String,
    val content: String,
    val activeFrom: LocalDateTime,
    val activeTo: LocalDateTime,
)

fun Alert.toUiModel(): AlertUiModel = AlertUiModel(
    id = id,
    route = route,
    stopEnds = stopEnds,
    type = type,
    header = header,
    content = content,
    activeFrom = activePeriod.first,
    activeTo = activePeriod.second,
)

/**
 * Сводка по одной линии внутри блока определённого типа: сама линия
 * (число + название берутся прямо из MapLine) и алерты этого типа на
 * ней. Строится только для линий, у которых есть хотя бы один алерт —
 * см. buildAlertSections.
 */
data class LineAlertsUiModel(
    val line: Int,
    val lineColor: Color,
    val lineLabel: String,
    val alerts: List<AlertUiModel>,
) {
    val count: Int get() = alerts.size
}

/**
 * Один блок в списке: тип алерта (заголовок секции) + сводки по линиям,
 * у которых есть алерты этого типа, в порядке allLines.
 */
data class AlertTypeSectionUiModel(
    val type: Int,
    val typeLabel: String,
    val lines: List<LineAlertsUiModel>,
)

/**
 * Строит итоговую структуру для LazyColumn: группировка по type,
 * внутри — по route (сопоставляется с MapLine.number), линии без
 * алертов данного типа опускаются. Секции без единой линии тоже
 * опускаются.
 *
 * [allLines] — линии графа метро (MapGraphCache.mapGraph.lines.values),
 * порядок отображения — порядок элементов коллекции.
 */
fun buildAlertSections(
    alerts: List<Alert>,
    allLines: Collection<MapLine>,
    typeLabel: (Int) -> String,
): List<AlertTypeSectionUiModel> {
    return alerts
        .map { it.toUiModel() }
        .groupBy { it.type }
        .toSortedMap()
        .mapNotNull { (type, alertsOfType) ->
            val byRoute = alertsOfType.groupBy { it.route }
            val lines = allLines.mapNotNull { mapLine ->
                val alertsOnLine = byRoute[mapLine.number]
                if (alertsOnLine.isNullOrEmpty()) {
                    null
                } else {
                    val label: String = "Line ${mapLine.number}: ${mapLine.name.dropLast(5)}"
                    LineAlertsUiModel(line = mapLine.number, lineLabel = label, lineColor = mapLine.color, alerts = alertsOnLine)
                }
            }
            if (lines.isEmpty()) null else AlertTypeSectionUiModel(type, typeLabel(type), lines)
        }
}