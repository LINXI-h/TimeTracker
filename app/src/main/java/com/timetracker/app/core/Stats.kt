package com.timetracker.app.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** 统计聚合：只统计已确认记录；未确认单独展示、不混入 */
object Stats {

    data class Summary(
        val todaySec: Double,
        val weekSec: Double,
        val monthSec: Double,
        val totalSec: Double,
        val unconfirmedCount: Int,
        val unconfirmedSec: Double
    )

    data class ProjectStat(
        val project: Project,
        val todaySec: Double,
        val weekSec: Double,
        val monthSec: Double,
        val totalSec: Double,
        val unconfirmedCount: Int,
        val unconfirmedSec: Double,
        val share: Double
    )

    fun dayStartMs(nowMs: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()

    /** 周一为一周起点 */
    fun weekStartMs(nowMs: Long, zone: ZoneId): Long {
        val monday = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun monthStartMs(nowMs: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().withDayOfMonth(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun dayEndMs(nowMs: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().plusDays(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun weekEndMs(nowMs: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(weekStartMs(nowMs, zone)).atZone(zone).toLocalDate().plusDays(7)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun monthEndMs(nowMs: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().withDayOfMonth(1).plusMonths(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun inRange(rec: TimeRecord, start: Long, end: Long): Boolean =
        rec.startMs >= start && rec.startMs < end

    fun summary(records: List<TimeRecord>, nowMs: Long, zone: ZoneId): Summary {
        val dayS = dayStartMs(nowMs, zone)
        val dayE = dayEndMs(nowMs, zone)
        val weekS = weekStartMs(nowMs, zone)
        val weekE = weekEndMs(nowMs, zone)
        val monthS = monthStartMs(nowMs, zone)
        val monthE = monthEndMs(nowMs, zone)

        var today = 0.0
        var week = 0.0
        var month = 0.0
        var total = 0.0
        var unCount = 0
        var unSec = 0.0

        for (r in records) {
            if (r.status == RecordStatus.CONFIRMED) {
                total += r.effectiveSec
                if (inRange(r, dayS, dayE)) today += r.effectiveSec
                if (inRange(r, weekS, weekE)) week += r.effectiveSec
                if (inRange(r, monthS, monthE)) month += r.effectiveSec
            } else {
                unCount++
                unSec += r.effectiveSec
            }
        }
        return Summary(today, week, month, total, unCount, unSec)
    }

    fun projectStats(
        projects: List<Project>,
        records: List<TimeRecord>,
        nowMs: Long,
        zone: ZoneId
    ): List<ProjectStat> {
        val s = summary(records, nowMs, zone)
        val dayS = dayStartMs(nowMs, zone)
        val dayE = dayEndMs(nowMs, zone)
        val weekS = weekStartMs(nowMs, zone)
        val weekE = weekEndMs(nowMs, zone)
        val monthS = monthStartMs(nowMs, zone)
        val monthE = monthEndMs(nowMs, zone)

        return projects.map { p ->
            var today = 0.0
            var week = 0.0
            var month = 0.0
            var total = 0.0
            var unCount = 0
            var unSec = 0.0
            for (r in records) {
                if (r.projectId != p.id) continue
                if (r.status == RecordStatus.CONFIRMED) {
                    total += r.effectiveSec
                    if (inRange(r, dayS, dayE)) today += r.effectiveSec
                    if (inRange(r, weekS, weekE)) week += r.effectiveSec
                    if (inRange(r, monthS, monthE)) month += r.effectiveSec
                } else {
                    unCount++
                    unSec += r.effectiveSec
                }
            }
            ProjectStat(
                project = p,
                todaySec = today,
                weekSec = week,
                monthSec = month,
                totalSec = total,
                unconfirmedCount = unCount,
                unconfirmedSec = unSec,
                share = if (s.totalSec > 0.0) total / s.totalSec else 0.0
            )
        }.sortedByDescending { it.totalSec }
    }
}