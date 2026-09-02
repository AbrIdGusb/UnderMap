package com.example.undermap.data.models

import kotlinx.serialization.Serializable

@Serializable
data class AlertDTO (
    val id: Int,
    val stopIDList: List<String>,
    val route: Int,
    val activePeriod: List<String>,
    val headerText: String,
    val severity: String,
    val effect: String,
    val direction: String,
)

@Serializable
data class RawActivePeriod(
    val start: String,
    val end: String
)

@Serializable
data class RawRouteAlert(
    val id: String,
    val route: String,
    val activePeriod: RawActivePeriod,
    val routeType: String,
    val headerText: String,
    val severityOrder: Int,
    val effectDesc: String,
    val direction: String? = null,
    val stopIDList: List<String> = emptyList()
)

@Serializable
data class RawAlertsResponse(
    val routeAlerts: List<RawRouteAlert> = emptyList()
)