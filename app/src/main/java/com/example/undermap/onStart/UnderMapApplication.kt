package com.example.undermap.onStart

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import com.example.undermap.data.repos.AlertReposImpl
import com.example.undermap.data.repos.GraphReposImpl
import com.example.undermap.data.repos.NextTrainTimeReposImpl
import com.example.undermap.data.repos.RouteHistoryReposImpl
import com.example.undermap.data.repos.StationHistoryReposImpl
import com.example.undermap.data.sources.local.SearchHistoryManager
import com.example.undermap.domain.models.GraphCache
import com.example.undermap.domain.usecases.FindRouteUseCase
import com.example.undermap.domain.usecases.GetNextTrainsUseCase
import com.example.undermap.domain.usecases.ProcessAlertsUseCase
import com.example.undermap.domain.usecases.SearchHistoryUseCase
import com.example.undermap.domain.usecases.SearchStationsUseCase
import com.example.undermap.ui.models.MapDecorationDataCache
import com.example.undermap.ui.models.MapGraphCache

class AppContainer(db: SQLiteDatabase) {

    // repos
    val graphRepos = GraphReposImpl(db)
    val alertRepos = AlertReposImpl()
    val nextTrainRepos = NextTrainTimeReposImpl()
    val historyManager = SearchHistoryManager(db)
    val stationHistoryRepos = StationHistoryReposImpl(historyManager)
    val routeHistoryRepos = RouteHistoryReposImpl(historyManager)

    // use cases
    val findRouteUseCase by lazy { FindRouteUseCase() }
    val searchStationsUseCase by lazy { SearchStationsUseCase() }
    val getNextTrainsUseCase by lazy { GetNextTrainsUseCase(nextTrainRepos) }
    val processAlertsUseCase by lazy { ProcessAlertsUseCase(alertRepos) }
    val searchHistoryUseCase by lazy {
        SearchHistoryUseCase(stationHistoryRepos, routeHistoryRepos)
    }

    // временно, пока MapGraph строится в data
    fun loadGraph() = GraphCache.load(graphRepos)
    fun loadMapGraph() = MapGraphCache.load(graphRepos)
}

class UnderMapApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()

        val db = openDatabase()
        val decorJson = assets.open("subway/decor.json").bufferedReader().use { it.readText() }

        container = AppContainer(db)

        container.loadGraph()
        container.loadMapGraph()
        MapDecorationDataCache.load(decorJson)
    }

    private fun openDatabase(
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