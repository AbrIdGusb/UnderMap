package com.example.undermap.domain.repos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.undermap.domain.models.DataGraph
import com.example.undermap.domain.models.Graph
import com.example.undermap.ui.models.MapGraph

interface GraphRepos {

    fun getGraph(db: SQLiteDatabase): Graph

    fun getMapGraph(db: SQLiteDatabase): MapGraph

    fun getDataGraph(db: SQLiteDatabase): DataGraph
}