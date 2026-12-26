package com.example.undermap.domain.models

import java.time.LocalDateTime

data class Alert (
    val id: Int,
    val stopIds: List<Int>,
    val stopEnds: Pair<Int, Int>,
    val type: Int,
    val activePeriod: Pair<LocalDateTime, LocalDateTime>,
    val content: String,
    val route: Int,
    val header: String
) {
    override fun toString(): String {
        return """
            Alert:
              ID: $id
              Остановки: $stopIds
              Тип: $type
              Период действия: с ${activePeriod.first} по ${activePeriod.second}
              Содержимое: $content
        """.trimIndent()
    }
}