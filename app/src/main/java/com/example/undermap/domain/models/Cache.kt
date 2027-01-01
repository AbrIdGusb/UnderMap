package com.example.undermap.domain.models

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.undermap.data.repos.AlertReposImpl
import com.example.undermap.data.repos.GraphReposImpl
import com.example.undermap.domain.repos.AlertsRepos
import com.example.undermap.domain.repos.GraphRepos
import java.util.Collections.emptyList

object GraphCache {
    var graph: Graph = Graph(emptyList())
    var dataGraph: DataGraph = DataGraph(emptyMap(), emptyMap())

    fun load(repos: GraphRepos){
        graph = repos.getGraph()
        dataGraph = repos.getDataGraph()
    }
}

object LiveAlerts {
    var count: Int = 0
    var alerts: List<Alert> = emptyList()

    suspend fun update(){
        val repos = AlertReposImpl()
        alerts = repos.getAlerts(GraphCache.dataGraph)
        count = alerts.size
    }
}