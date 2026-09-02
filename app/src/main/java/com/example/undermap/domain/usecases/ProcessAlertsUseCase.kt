package com.example.undermap.domain.usecases

import android.content.Context
import android.util.Log
import com.example.undermap.data.repos.AlertReposImpl
import com.example.undermap.data.repos.GraphReposImpl
import com.example.undermap.domain.models.GraphCache

class ProcessAlertsUseCase {


    suspend fun execute() {
        val repos: AlertReposImpl = AlertReposImpl();

        val alerts = repos.getAlerts(GraphCache.dataGraph)

        alerts.forEach { Log.w("Alert", it.toString()) }
    }
}