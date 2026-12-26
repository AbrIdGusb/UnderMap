package com.example.undermap.data.models

import kotlinx.serialization.Serializable

@Serializable
data class AlertDTO (
    val id: Int,
    val stopIDList: List<String>,
    val route: Int,
    val activePeriod: List<String>,
    val childAlerts: List<List<String>>,
    val headerText: String,
    val severity: String,
    val effect: String,
    val direction: String,
    val stopStart: String ?= null,
    val stopEnd: String ?= null,
)

@Serializable
data class RawActivePeriod(
    val startTime: String,
    val endTime: String
)

@Serializable
data class RawRouteAlert(
    val id: String,
    val route: String,
    val childAlerts: List<RawActivePeriod>,
    val routeType: String,
    val headerText: String,
    val severityOrder: Int,
    val effectDesc: String,
    val direction: String? = null,
    val stopIDList: List<String> = emptyList(),
    val stopStart: String? = null,
    val stopEnd: String? = null
)

@Serializable
data class RawAlertsResponse(
    val routeAlerts: List<RawRouteAlert> = emptyList()
)