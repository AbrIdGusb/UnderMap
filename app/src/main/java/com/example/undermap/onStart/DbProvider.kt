package com.example.undermap.onStart

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object MapDbUpdater {

    // родители первыми
    private val MAP_TABLES = listOf(
        "lines", "groups", "stops", "labels", "hitBoxes",
        "shaders", "connections", "flags"
    )

    /** Гарантирует, что локальная БД существует и содержит актуальные таблицы карты. */
    fun sync(context: Context, dbName: String) {
        val assetPath = "subway/$dbName"
        val dbFile = context.getDatabasePath(dbName)
        val prefs = context.getSharedPreferences("map_db", Context.MODE_PRIVATE)
        val assetHash = context.assets.open(assetPath).use { sha256(it) }

        if (!dbFile.exists()) {
            dbFile.parentFile?.mkdirs()
            context.assets.open(assetPath).use { i -> dbFile.outputStream().use { i.copyTo(it) } }
            prefs.edit().putString("hash", assetHash).apply()
        } else if (prefs.getString("hash", null) != assetHash) {
            replaceMapTables(context, dbFile, assetPath)
            prefs.edit().putString("hash", assetHash).apply()
        }
    }

    private fun replaceMapTables(context: Context, dbFile: File, assetPath: String) {
        val tmp = File(context.cacheDir, "fresh_map.db")
        context.assets.open(assetPath).use { i -> tmp.outputStream().use { i.copyTo(it) } }

        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            db.execSQL("PRAGMA foreign_keys = OFF")                      // вне транзакции
            db.execSQL("ATTACH DATABASE ? AS fresh", arrayOf(tmp.path))  // вне транзакции
            db.beginTransaction()
            try {
                for (t in MAP_TABLES.reversed()) db.execSQL("DELETE FROM main.\"$t\"")
                for (t in MAP_TABLES) db.execSQL("INSERT INTO main.\"$t\" SELECT * FROM fresh.\"$t\"")
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            db.execSQL("DETACH DATABASE fresh")
        } finally {
            db.close()
            tmp.delete()
        }
    }

    private fun sha256(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}