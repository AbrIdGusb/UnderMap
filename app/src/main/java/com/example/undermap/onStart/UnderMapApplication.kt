package com.example.undermap.onStart

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import com.example.undermap.data.repos.RouteHistoryReposImpl
import com.example.undermap.data.repos.StationHistoryReposImpl
import com.example.undermap.data.sources.local.SearchHistoryManager
import com.example.undermap.domain.models.GraphCache
import com.example.undermap.domain.usecases.SearchHistoryUseCase
import com.example.undermap.ui.models.MapDecorationDataCache
import com.example.undermap.ui.models.MapGraphCache

class UnderMapApplication : Application() {

    lateinit var searchHistoryUseCase: SearchHistoryUseCase
        private set

    override fun onCreate() {
        super.onCreate()

        val db = openDatabase()
        val jsonString = assets.open("subway/decor.json").bufferedReader().use { it.readText() }

        GraphCache.load(db)
        MapGraphCache.load(db)
        MapDecorationDataCache.load(jsonString)

        val historyManager = SearchHistoryManager(db)

        searchHistoryUseCase = SearchHistoryUseCase(
            StationHistoryReposImpl(historyManager),
            RouteHistoryReposImpl(historyManager)
        )
    }

    fun openDatabase(
        dbName: String = "mapDataTwisted.db"
    ): SQLiteDatabase {
        MapDbUpdater.sync(this, dbName)

        return SQLiteDatabase.openDatabase(
            getDatabasePath(dbName).path,
            null,
            SQLiteDatabase.OPEN_READWRITE
        )
    }
}