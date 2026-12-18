package com.timetracker.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CsvCodecTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val sample = "\uFEFF项目,模式,开始,结束,有效秒数,状态,来源\n" +
        "操作系统,倒计时,2026-12-06 21:45:26,2026-12-06 21:45:27,1.1,已确认,倒计时完成\n"

    @Test
    fun decode_windowsSample_matchesExactly() {
        val res = CsvCodec.decode(sample, zone)
        assertEquals(0, res.invalidRows)
        assertEquals(1, res.records.size)
        val r = res.records[0]
        assertEquals("操作系统", r.projectName)
        assertEquals(Mode.COUNT_DOWN, r.mode)
        assertEquals(LocalDateTime.of(2026, 12, 6, 21, 45, 26).atZone(zone).toInstant().toEpochMilli(), r.startMs)
        assertEquals(LocalDateTime.of(2026, 12, 6, 21, 45, 27).atZone(zone).toInstant().toEpochMilli(), r.endMs)
        assertEquals(1.1, r.effectiveSec, 0.0001)
        assertEquals(RecordStatus.CONFIRMED, r.status)
        assertEquals("倒计时完成", r.source)
    }

    @Test
    fun encode_matchesWindowsFormat() {
        val start = LocalDateTime.of(2026, 12, 6, 21, 45, 26).atZone(zone).toInstant().toEpochMilli()
        val end = LocalDateTime.of(2026, 12, 6, 21, 45, 27).atZone(zone).toInstant().toEpochMilli()
        val rec = TimeRecord(
            projectId = 1, projectName = "操作系统", mode = Mode.COUNT_DOWN,
            startMs = start, endMs = end, effectiveSec = 1.1,
            status = RecordStatus.CONFIRMED, source = "倒计时完成"
        )
        val expected = "项目,模式,开始,结束,有效秒数,状态,来源\n" +
            "操作系统,倒计时,2026-12-06 21:45:26,2026-12-06 21:45:27,1.1,已确认,倒计时完成\n"
        assertEquals(expected, CsvCodec.encode(listOf(rec), zone))
    }

    @Test
    fun formatSec_trimsTrailingZeros_andInvalidRowsAreCounted() {
        assertEquals("2400", CsvCodec.formatSec(2400.0))
        assertEquals("1.1", CsvCodec.formatSec(1.1))
        assertEquals("0.5", CsvCodec.formatSec(0.46))
        val text = "项目,模式,开始,结束,有效秒数,状态,来源\n" +
            "A,正计时,2026-12-06 10:00:00,2026-12-06 10:00:10,10,已确认,正计时确认\n" +
            "坏行,正计时,not-a-date,2026-12-06 10:00:10,10,已确认,x\n" +
            "缺列,正计时\n" +
            "B,倒计时,2026-12-06 10:00:00,2026-12-06 10:00:05,5,未确认,确认超时\n"
        val res = CsvCodec.decode(text, zone)
        assertEquals(2, res.records.size)
        assertEquals(2, res.invalidRows)
        assertEquals("A", res.records[0].projectName)
        assertEquals(RecordStatus.UNCONFIRMED, res.records[1].status)
    }

    @Test
    fun quotedFieldsWithCommas_roundTrip() {
        val start = LocalDateTime.of(2026, 12, 6, 10, 0, 0).atZone(zone).toInstant().toEpochMilli()
        val rec = TimeRecord(
            projectId = 1, projectName = "项目,带\"逗号\"", mode = Mode.COUNT_UP,
            startMs = start, endMs = start + 1000, effectiveSec = 1.0,
            status = RecordStatus.CONFIRMED, source = "来源,含逗号"
        )
        val text = CsvCodec.encode(listOf(rec), zone)
        val res = CsvCodec.decode(text, zone)
        assertEquals(1, res.records.size)
        assertEquals("项目,带\"逗号\"", res.records[0].projectName)
        assertEquals("来源,含逗号", res.records[0].source)
    }

    @Test
    fun badHeader_throws() {
        assertThrows(IllegalArgumentException::class.java) {
            CsvCodec.decode("a,b,c\n1,2,3\n", zone)
        }
    }

    @Test
    fun dedupeKey_sameLogicalRecord_isEqual() {
        val k1 = CsvCodec.dedupeKey("A", Mode.COUNT_UP, 1000L, 2000L, 1.0, RecordStatus.CONFIRMED)
        val k2 = CsvCodec.dedupeKey("A", Mode.COUNT_UP, 1000L, 2000L, 1.04, RecordStatus.CONFIRMED)
        assertEquals(k1, k2)
    }
}