package com.example.undermap.domain.usecases

import android.content.Context
import android.util.Log
import com.example.undermap.data.repos.AlertReposImpl
import com.example.undermap.data.repos.GraphReposImpl
import com.example.undermap.domain.models.Alert
import com.example.undermap.domain.models.GraphCache
import com.example.undermap.domain.repos.AlertsRepos

class ProcessAlertsUseCase(
    val repos: AlertsRepos
) {

    suspend operator fun invoke(): Result<List<Alert>> {
        return runCatching {
            val alerts = repos.getAlerts(GraphCache.dataGraph)
            alerts.forEach { Log.w("Alert", it.toString()) }

            alerts // 2. Возвращаем список из блока runCatching
        }
    }
}