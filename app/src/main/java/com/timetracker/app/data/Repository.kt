package com.timetracker.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.timetracker.app.core.Mode
import com.timetracker.app.core.Project
import com.timetracker.app.core.RecordStatus
import com.timetracker.app.core.SessionSnapshot
import com.timetracker.app.core.SessionState
import com.timetracker.app.core.Settings
import com.timetracker.app.core.ThemeMode
import com.timetracker.app.core.TimeRecord
import org.json.JSONObject

class Repository(context: Context) {

    private val helper = TimeTrackerDb(context.applicationContext)
    private val db get() = helper.writableDatabase

    // ---------------- 项目 ----------------

    fun listProjects(): List<Project> {
        val out = ArrayList<Project>()
        db.rawQuery("SELECT id,name,note,color,created_at FROM projects ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Project(
                        id = c.getLong(0),
                        name = c.getString(1),
                        note = c.getString(2),
                        color = c.getLong(3),
                        createdAt = c.getLong(4)
                    )
                )
            }
        }
        return out
    }

    fun addProject(project: Project): Long {
        val cv = ContentValues().apply {
            put("name", project.name)
            put("note", project.note)
            put("color", project.color)
            put("created_at", if (project.createdAt > 0) project.createdAt else System.currentTimeMillis())
        }
        return db.insertOrThrow("projects", null, cv)
    }

    fun updateProject(project: Project) {
        val cv = ContentValues().apply {
            put("name", project.name)
            put("note", project.note)
            put("color", project.color)
        }
        db.update("projects", cv, "id=?", arrayOf(project.id.toString()))
    }

    /** 删除项目；keepHistory=true 保留历史记录（记录脱离项目，仍计入总统计） */
    fun deleteProject(id: Long, keepHistory: Boolean) {
        db.beginTransaction()
        try {
            if (keepHistory) {
                val cv = ContentValues().apply { put("project_id", 0L) }
                db.update("records", cv, "project_id=?", arrayOf(id.toString()))
            } else {
                db.delete("records", "project_id=?", arrayOf(id.toString()))
            }
            db.delete("projects", "id=?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------------- 记录 ----------------

    private fun cursorToRecord(c: Cursor): TimeRecord = TimeRecord(
        id = c.getLong(0),
        projectId = c.getLong(1),
        projectName = c.getString(2),
        mode = Mode.valueOf(c.getString(3)),
        startMs = c.getLong(4),
        endMs = c.getLong(5),
        effectiveSec = c.getDouble(6),
        status = RecordStatus.valueOf(c.getString(7)),
        source = c.getString(8)
    )

    fun listRecords(): List<TimeRecord> {
        val out = ArrayList<TimeRecord>()
        db.rawQuery(
            "SELECT id,project_id,project_name,mode,start_ms,end_ms,effective_sec,status,source FROM records ORDER BY start_ms DESC, id DESC",
            null
        ).use { c -> while (c.moveToNext()) out.add(cursorToRecord(c)) }
        return out
    }

    fun insertRecord(r: TimeRecord): Long {
        val cv = ContentValues().apply {
            put("project_id", r.projectId)
            put("project_name", r.projectName)
            put("mode", r.mode.name)
            put("start_ms", r.startMs)
            put("end_ms", r.endMs)
            put("effective_sec", r.effectiveSec)
            put("status", r.status.name)
            put("source", r.source)
        }
        return db.insertOrThrow("records", null, cv)
    }

    fun setRecordStatus(id: Long, status: RecordStatus) {
        val cv = ContentValues().apply { put("status", status.name) }
        db.update("records", cv, "id=?", arrayOf(id.toString()))
    }

    fun deleteRecord(id: Long) {
        db.delete("records", "id=?", arrayOf(id.toString()))
    }

    // ---------------- 设置 ----------------

    private fun getSetting(key: String): String? {
        db.rawQuery("SELECT value FROM settings WHERE key=?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun setSetting(key: String, value: String) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("settings", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadSettings(): Settings {
        val d = Settings()
        return Settings(
            confirmIntervalMin = getSetting("confirm_interval_min")?.toIntOrNull() ?: d.confirmIntervalMin,
            confirmTimeoutSec = getSetting("confirm_timeout_sec")?.toIntOrNull() ?: d.confirmTimeoutSec,
            ringEnabled = getSetting("ring_enabled")?.toBooleanStrictOrNull() ?: d.ringEnabled,
            ringVolume = getSetting("ring_volume")?.toIntOrNull() ?: d.ringVolume,
            themeMode = ThemeMode.fromName(getSetting("theme_mode")) ?: d.themeMode
        )
    }

    // ---------------- 活动会话快照 ----------------

    fun saveSession(s: SessionSnapshot?) {
        if (s == null) {
            setSetting(KEY_SESSION, "")
            return
        }
        val o = JSONObject()
        o.put("projectId", s.projectId)
        o.put("projectName", s.projectName)
        o.put("mode", s.mode.name)
        o.put("targetSec", s.targetSec)
        o.put("state", s.state.name)
        o.put("segmentAccumSec", s.segmentAccumSec)
        o.put("runStartWallMs", s.runStartWallMs ?: JSONObject.NULL)
        o.put("segmentStartWallMs", s.segmentStartWallMs)
        o.put("confirmedSec", s.confirmedSec)
        o.put("waitingSinceWallMs", s.waitingSinceWallMs ?: JSONObject.NULL)
        setSetting(KEY_SESSION, o.toString())
    }

    fun loadSession(): SessionSnapshot? {
        val str = getSetting(KEY_SESSION) ?: return null
        if (str.isBlank()) return null
        return try {
            val o = JSONObject(str)
            fun optLongOrNull(key: String): Long? =
                if (o.isNull(key)) null else o.optLong(key)
            SessionSnapshot(
                projectId = o.getLong("projectId"),
                projectName = o.getString("projectName"),
                mode = Mode.valueOf(o.getString("mode")),
                targetSec = o.optDouble("targetSec", 0.0),
                state = SessionState.valueOf(o.getString("state")),
                segmentAccumSec = o.optDouble("segmentAccumSec", 0.0),
                runStartWallMs = optLongOrNull("runStartWallMs"),
                segmentStartWallMs = o.optLong("segmentStartWallMs", 0L),
                confirmedSec = o.optDouble("confirmedSec", 0.0),
                waitingSinceWallMs = optLongOrNull("waitingSinceWallMs")
            )
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val KEY_SESSION = "active_session"
    }
}