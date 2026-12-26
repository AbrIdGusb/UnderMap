package com.example.undermap.data.repos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.undermap.data.repos.mappers.GraphMapper
import com.example.undermap.data.sources.local.MapManager
import com.example.undermap.domain.models.DataGraph
import com.example.undermap.domain.models.Graph
import com.example.undermap.domain.repos.GraphRepos
import com.example.undermap.ui.models.MapGraph

class GraphReposImpl: GraphRepos {

    override fun getGraph(db: SQLiteDatabase): Graph{
        return GraphMapper().mapGraph(MapManager(db).getGraph())
    }

    override fun getMapGraph(db: SQLiteDatabase): MapGraph{
        return GraphMapper().mapMapGraph(MapManager(db).getLines(), MapManager(db).getGraph())
    }

    override fun getDataGraph(db: SQLiteDatabase): DataGraph{
        return GraphMapper().mapDataGraph(MapManager(db).getGraph())
    }
}