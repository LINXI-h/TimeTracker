package com.timetracker.app.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 纯 Kotlin 的格式化工具（不依赖 Android，可单元测试） */
object TimeFmt {
    private val DT_FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val DT_SHORT = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    private val TIME_ONLY = DateTimeFormatter.ofPattern("HH:mm")

    fun num(sec: Double): String =
        BigDecimal.valueOf(sec).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    /** 大时钟：不足 1 小时显示 MM:SS，否则 H:MM:SS */
    fun clock(sec: Double): String {
        val t = sec.coerceAtLeast(0.0).toLong()
        val h = t / 3600
        val m = (t % 3600) / 60
        val s = t % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    /** 人类可读时长：x 小时 y 分 / y 分 z 秒 / z 秒 */
    fun human(sec: Double): String {
        val v = sec.coerceAtLeast(0.0)
        if (v < 60.0) return "${num(v)} 秒"
        val t = v.toLong()
        val h = t / 3600
        val m = (t % 3600) / 60
        val s = t % 60
        return when {
            h > 0 && m > 0 -> "${h} 小时 ${m} 分"
            h > 0 -> "${h} 小时"
            s > 0 -> "${m} 分 ${s} 秒"
            else -> "${m} 分"
        }
    }

    fun dateTime(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(ms).atZone(zone).format(DT_FULL)

    fun shortDateTime(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(ms).atZone(zone).format(DT_SHORT)

    fun timeOnly(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(ms).atZone(zone).format(TIME_ONLY)

    fun parseDateTime(text: String, zone: ZoneId): Long? = try {
        LocalDateTime.parse(text.trim(), DT_FULL).atZone(zone).toInstant().toEpochMilli()
    } catch (_: Exception) {
        null
    }
}