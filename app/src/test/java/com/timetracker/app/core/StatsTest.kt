package com.timetracker.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StatsTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = LocalDateTime.of(2026, 12, 16, 10, 0, 0).atZone(zone).toInstant().toEpochMilli()

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Long =
        LocalDateTime.of(y, m, d, h, 0, 0).atZone(zone).toInstant().toEpochMilli()

    private fun rec(projectId: Long, name: String, startMs: Long, sec: Double, status: RecordStatus) = TimeRecord(
        projectId = projectId, projectName = name, mode = Mode.COUNT_UP,
        startMs = startMs, endMs = startMs + (sec * 1000).toLong(),
        effectiveSec = sec, status = status, source = "test"
    )

    @Test
    fun boundaries_mondayWeekStart_andConfirmedOnly() {
        val p1 = Project(id = 1, name = "A")
        val p2 = Project(id = 2, name = "B")
        val records = listOf(
            rec(1, "A", at(2026, 12, 16), 100.0, RecordStatus.CONFIRMED),   // 今天（周三）
            rec(1, "A", at(2026, 12, 15), 200.0, RecordStatus.CONFIRMED),   // 昨天（同周）
            rec(2, "B", at(2026, 12, 13), 400.0, RecordStatus.CONFIRMED),   // 上周日（本月、非本周）
            rec(2, "B", at(2026, 11, 30), 800.0, RecordStatus.CONFIRMED),   // 上月
            rec(1, "A", at(2026, 12, 16), 50.0, RecordStatus.UNCONFIRMED)   // 未确认
        )
        assertEquals(at(2026, 12, 16, 0), Stats.dayStartMs(now, zone))
        assertEquals(at(2026, 12, 14, 0), Stats.weekStartMs(now, zone)) // 周一
        assertEquals(at(2026, 12, 1, 0), Stats.monthStartMs(now, zone))

        val s = Stats.summary(records, now, zone)
        assertEquals(100.0, s.todaySec, 0.001)
        assertEquals(300.0, s.weekSec, 0.001)
        assertEquals(700.0, s.monthSec, 0.001)
        assertEquals(1500.0, s.totalSec, 0.001)
        assertEquals(1, s.unconfirmedCount)
        assertEquals(50.0, s.unconfirmedSec, 0.001)

        val ps = Stats.projectStats(listOf(p1, p2), records, now, zone)
        val a = ps.first { it.project.id == 1L }
        val b = ps.first { it.project.id == 2L }
        assertEquals(300.0, a.totalSec, 0.001)
        assertEquals(300.0, a.weekSec, 0.001)
        assertEquals(1, a.unconfirmedCount)
        assertEquals(50.0, a.unconfirmedSec, 0.001)
        assertEquals(1200.0, b.totalSec, 0.001)
        assertEquals(0.0, b.weekSec, 0.001)
        assertEquals(400.0, b.monthSec, 0.001)
        assertEquals(300.0 / 1500.0, a.share, 0.0001)
        assertEquals(1200.0 / 1500.0, b.share, 0.0001)
        // 按累计降序
        assertEquals(2L, ps[0].project.id)
        assertTrue(ps[1].share < ps[0].share)
    }

    @Test
    fun sundayRecord_belongsToThatWeek_notNextWeek() {
        // 2026-12-20 是周日；12-21 才是下周一
        val sundayNow = LocalDateTime.of(2026, 12, 20, 23, 0, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(at(2026, 12, 14, 0), Stats.weekStartMs(sundayNow, zone))
        val nextMonday = LocalDateTime.of(2026, 12, 21, 0, 0, 1).atZone(zone).toInstant().toEpochMilli()
        assertEquals(at(2026, 12, 21, 0), Stats.weekStartMs(nextMonday, zone))
    }
}