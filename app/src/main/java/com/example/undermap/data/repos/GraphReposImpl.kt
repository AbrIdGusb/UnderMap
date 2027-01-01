package com.example.undermap.data.repos

import android.database.sqlite.SQLiteDatabase
import com.example.undermap.data.repos.mappers.GraphMapper
import com.example.undermap.data.sources.local.MapManager
import com.example.undermap.domain.models.DataGraph
import com.example.undermap.domain.models.Graph
import com.example.undermap.domain.repos.GraphRepos
import com.example.undermap.ui.models.MapGraph

class GraphReposImpl(
    private val db: SQLiteDatabase
): GraphRepos {

    override fun getGraph(): Graph{
        return GraphMapper().mapGraph(MapManager(db).getGraph())
    }

    override fun getMapGraph(): MapGraph{
        return GraphMapper().mapMapGraph(MapManager(db).getLines(), MapManager(db).getGraph())
    }

    override fun getDataGraph(): DataGraph{
        return GraphMapper().mapDataGraph(MapManager(db).getGraph())
    }
}