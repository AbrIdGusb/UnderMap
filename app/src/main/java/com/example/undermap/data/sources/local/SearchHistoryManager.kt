package com.example.undermap.data.sources.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

class SearchHistoryManager(
    private val db: SQLiteDatabase,
) {

    init {
        createTablesIfNotExist()
    }

    private fun createTablesIfNotExist() {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS station_search_history (
                station_id INTEGER PRIMARY KEY,
                searched_at INTEGER NOT NULL,
                search_count INTEGER NOT NULL DEFAULT 1
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS route_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                from_station_id INTEGER NOT NULL,
                to_station_id INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                use_count INTEGER NOT NULL DEFAULT 1,
                UNIQUE(from_station_id, to_station_id) ON CONFLICT REPLACE
            );
            """.trimIndent()
        )
    }

    // --- СТАНЦИИ ---

    fun trackStationSearch(stationId: Int, maxHistorySize: Int = 20) {
        val now = System.currentTimeMillis()

        db.beginTransaction()
        try {
            val upsertSql = """
                INSERT INTO station_search_history (station_id, searched_at, search_count)
                VALUES (?, ?, 1)
                ON CONFLICT(station_id) DO UPDATE SET
                    search_count = 1,
                    searched_at = excluded.searched_at
            """.trimIndent()

            db.execSQL(upsertSql, arrayOf(stationId, now))

            val trimSql = """
                DELETE FROM station_search_history
                WHERE station_id NOT IN (
                    SELECT station_id FROM station_search_history
                    ORDER BY searched_at DESC
                    LIMIT ?
                )
            """.trimIndent()

            db.execSQL(trimSql, arrayOf(maxHistorySize))

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getFrequentStations(limit: Int = 5): List<Int> {
        val stationIds = mutableListOf<Int>()
        val query = """
            SELECT station_id 
            FROM station_search_history
            ORDER BY search_count DESC, searched_at DESC
            LIMIT ?
        """.trimIndent()

        db.rawQuery(query, arrayOf(limit.toString())).use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow("station_id")
            while (cursor.moveToNext()) {
                stationIds.add(cursor.getInt(idIndex))
            }
        }

        return stationIds
    }

    // --- МАРШРУТЫ ---

    fun trackRouteBuilt(fromStationId: Int, toStationId: Int, maxHistorySize: Int = 100) {
        val now = System.currentTimeMillis()

        db.beginTransaction()
        try {
            val upsertSql = """
                INSERT INTO route_history (from_station_id, to_station_id, created_at, use_count)
                VALUES (?, ?, ?, 1)
                ON CONFLICT(from_station_id, to_station_id) DO UPDATE SET
                    use_count = use_count + 1,
                    created_at = excluded.created_at
            """.trimIndent()

            db.execSQL(upsertSql, arrayOf(fromStationId, toStationId, now))

            val trimSql = """
                DELETE FROM route_history
                WHERE id NOT IN (
                    SELECT id FROM route_history
                    ORDER BY created_at DESC
                    LIMIT ?
                )
            """.trimIndent()

            db.execSQL(trimSql, arrayOf(maxHistorySize))

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getFrequentRoutes(limit: Int = 5): List<Pair<Int, Int>> {
        val routes = mutableListOf<Pair<Int, Int>>()
        val query = """
            SELECT from_station_id, to_station_id
            FROM route_history
            ORDER BY use_count DESC, created_at DESC
            LIMIT ?
        """.trimIndent()

        db.rawQuery(query, arrayOf(limit.toString())).use { cursor ->
            val fromIndex = cursor.getColumnIndexOrThrow("from_station_id")
            val toIndex = cursor.getColumnIndexOrThrow("to_station_id")
            while (cursor.moveToNext()) {
                routes.add(
                    Pair(
                        cursor.getInt(fromIndex),
                        cursor.getInt(toIndex)
                    )
                )
            }
        }

        return routes
    }
}