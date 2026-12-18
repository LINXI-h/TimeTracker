package com.timetracker.app.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * CSV 编解码，格式与 Windows 版对齐：
 * 表头：项目,模式,开始,结束,有效秒数,状态,来源
 * 示例：操作系统,倒计时,2026-12-06 21:45:26,2026-12-06 21:45:27,1.1,已确认,倒计时完成
 * 编码 UTF-8（带 BOM），换行 \n。
 */
object CsvCodec {
    val HEADER = listOf("项目", "模式", "开始", "结束", "有效秒数", "状态", "来源")
    private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    data class ParseResult(val records: List<TimeRecord>, val invalidRows: Int)

    fun formatSec(v: Double): String =
        BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    private fun escape(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else s

    fun encode(records: List<TimeRecord>, zone: ZoneId): String {
        val sb = StringBuilder()
        sb.append(HEADER.joinToString(",")).append('\n')
        for (r in records) {
            val start = Instant.ofEpochMilli(r.startMs).atZone(zone).format(FMT)
            val end = Instant.ofEpochMilli(r.endMs).atZone(zone).format(FMT)
            val cols = listOf(
                r.projectName, r.mode.label, start, end,
                formatSec(r.effectiveSec), r.status.label, r.source
            )
            sb.append(cols.joinToString(",") { escape(it) }).append('\n')
        }
        return sb.toString()
    }

    /** 解析一行 CSV（支持双引号包裹与转义） */
    fun parseLine(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"'); i++
                    } else inQuotes = false
                } else sb.append(c)
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> { out.add(sb.toString()); sb.setLength(0) }
                    else -> sb.append(c)
                }
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    fun decode(text: String, zone: ZoneId): ParseResult {
        val clean = text.removePrefix("\uFEFF")
        val lines = clean.split("\r\n", "\n", "\r").filter { it.isNotBlank() }
        if (lines.isEmpty()) throw IllegalArgumentException("文件为空")

        val header = parseLine(lines[0]).map { it.trim() }
        val idx = HashMap<String, Int>()
        header.forEachIndexed { i, h -> idx[h] = i }
        val required = HEADER
        if (required.any { it !in idx }) {
            throw IllegalArgumentException("CSV 表头不匹配，应为：${HEADER.joinToString(",")}")
        }

        val records = ArrayList<TimeRecord>()
        var invalid = 0
        for (li in 1 until lines.size) {
            val cols = parseLine(lines[li])
            try {
                fun col(name: String): String {
                    val i = idx[name] ?: -1
                    if (i < 0 || i >= cols.size) throw IllegalArgumentException("缺少列")
                    return cols[i].trim()
                }
                val name = col("项目")
                if (name.isEmpty()) throw IllegalArgumentException("项目为空")
                val mode = Mode.fromLabel(col("模式")) ?: throw IllegalArgumentException("模式无效")
                val status = RecordStatus.fromLabel(col("状态")) ?: throw IllegalArgumentException("状态无效")
                val start = TimeFmt.parseDateTime(col("开始"), zone) ?: throw IllegalArgumentException("开始时间无效")
                val end = TimeFmt.parseDateTime(col("结束"), zone) ?: throw IllegalArgumentException("结束时间无效")
                val sec = col("有效秒数").toDoubleOrNull()?.takeIf { it >= 0.0 && !it.isNaN() }
                    ?: throw IllegalArgumentException("有效秒数无效")
                val source = col("来源").ifBlank { "导入" }
                records.add(
                    TimeRecord(
                        projectId = 0,
                        projectName = name,
                        mode = mode,
                        startMs = start,
                        endMs = end,
                        effectiveSec = sec,
                        status = status,
                        source = source
                    )
                )
            } catch (_: Exception) {
                invalid++
            }
        }
        return ParseResult(records, invalid)
    }

    /** 导入去重键：项目、模式、开始、结束、有效秒数(0.1s)、状态 */
    fun dedupeKey(projectName: String, mode: Mode, startMs: Long, endMs: Long, sec: Double, status: RecordStatus): String =
        listOf(projectName, mode.name, startMs.toString(), endMs.toString(), formatSec(sec), status.name).joinToString("|")

    fun dedupeKey(r: TimeRecord): String = dedupeKey(r.projectName, r.mode, r.startMs, r.endMs, r.effectiveSec, r.status)
}