package com.timetracker.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class TimeTrackerDb(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE projects(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL UNIQUE," +
                "note TEXT NOT NULL DEFAULT ''," +
                "color INTEGER NOT NULL," +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE records(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "project_id INTEGER NOT NULL DEFAULT 0," +
                "project_name TEXT NOT NULL," +
                "mode TEXT NOT NULL," +
                "start_ms INTEGER NOT NULL," +
                "end_ms INTEGER NOT NULL," +
                "effective_sec REAL NOT NULL," +
                "status TEXT NOT NULL," +
                "source TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL("CREATE TABLE settings(key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE INDEX idx_records_start ON records(start_ms)")
        db.execSQL("CREATE INDEX idx_records_status ON records(status)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 第一版，无升级逻辑
    }

    companion object {
        const val DB_NAME = "timetracker.db"
        const val DB_VERSION = 1
    }
}