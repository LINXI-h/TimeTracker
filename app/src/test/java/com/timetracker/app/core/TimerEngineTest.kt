package com.timetracker.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    private val settings = Settings() // 确认间隔 40 分钟 = 2400 秒；弹窗时限 60 秒
    private val project = Project(id = 1, name = "测试项目")
    private val t0 = 1_800_000_000_000L
    private val min = 60_000L

    private fun runningCountUp(start: Long = t0) = TimerEngine.start(project, Mode.COUNT_UP, 0.0, start)

    @Test
    fun countUp_reachesIntervalEntersWaiting_thenContinueRecordsConfirmed() {
        val s = runningCountUp()
        val r1 = TimerEngine.tick(s, settings, t0 + 39 * min + 59_000L)
        assertEquals(SessionState.RUNNING, r1.session?.state)
        assertTrue(r1.records.isEmpty())

        val r2 = TimerEngine.tick(s, settings, t0 + 40 * min)
        assertEquals(SessionState.WAITING_CONFIRM, r2.session?.state)
        assertEquals(2400.0, r2.session!!.segmentAccumSec, 0.001)
        assertEquals(2400.0, TimerEngine.elapsedInSegment(r2.session!!, t0 + 41 * min), 0.001)

        val r3 = TimerEngine.confirmContinue(r2.session!!, settings, t0 + 40 * min + 5_000L)
        assertEquals(1, r3.records.size)
        val rec = r3.records[0]
        assertEquals(Mode.COUNT_UP, rec.mode)
        assertEquals(RecordStatus.CONFIRMED, rec.status)
        assertEquals(2400.0, rec.effectiveSec, 0.001)
        assertEquals(t0, rec.startMs)
        assertEquals(t0 + 40 * min, rec.endMs)
        assertEquals("正计时确认", rec.source)

        val ns = r3.session!!
        assertEquals(SessionState.RUNNING, ns.state)
        assertEquals(2400.0, ns.confirmedSec, 0.001)
        assertEquals(t0 + 40 * min + 5_000L, ns.segmentStartWallMs)
        // 新的一段从确认时刻开始，累计 = 已确认 + 新段
        assertEquals(2400.0 + 10.0, TimerEngine.totalElapsed(ns, t0 + 40 * min + 15_000L), 0.01)
    }

    @Test
    fun countUp_stopInDialog_marksUnconfirmedAndEnds() {
        val s = runningCountUp()
        val waiting = TimerEngine.tick(s, settings, t0 + 40 * min).session!!
        val r = TimerEngine.confirmStop(waiting, settings, t0 + 40 * min + 3_000L)
        assertNull(r.session)
        assertEquals(1, r.records.size)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(2400.0, r.records[0].effectiveSec, 0.001)
        assertEquals("确认时停止", r.records[0].source)
    }

    @Test
    fun countUp_timeout_marksUnconfirmed() {
        val waiting = TimerEngine.tick(runningCountUp(), settings, t0 + 40 * min).session!!
        val at = t0 + 40 * min + 59_000L
        assertTrue(!TimerEngine.isTimeout(waiting, settings, at))
        assertTrue(TimerEngine.isTimeout(waiting, settings, at + 1_000L))
        val r = TimerEngine.confirmTimeout(waiting, settings, at + 2_000L)
        assertNull(r.session)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(2400.0, r.records[0].effectiveSec, 0.001)
        assertEquals("确认超时", r.records[0].source)
    }

    @Test
    fun pauseAndResume_doesNotAccumulateWhilePaused() {
        val s = runningCountUp()
        val p = TimerEngine.pause(s, settings, t0 + 10 * min).session!!
        assertEquals(SessionState.PAUSED, p.state)
        assertEquals(600.0, TimerEngine.elapsedInSegment(p, t0 + 100 * min), 0.001)
        val resumed = TimerEngine.resume(p, t0 + 100 * min).session!!
        assertEquals(SessionState.RUNNING, resumed.state)
        assertEquals(600.0 + 5.0, TimerEngine.elapsedInSegment(resumed, t0 + 100 * min + 5_000L), 0.01)
    }

    @Test
    fun countUp_manualStopMidSegment_marksUnconfirmed() {
        val s = runningCountUp()
        val r = TimerEngine.requestStop(s, settings, t0 + 12 * min + 300L)
        assertNull(r.session)
        assertEquals(1, r.records.size)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(720.3, r.records[0].effectiveSec, 0.001)
        assertEquals("手动停止", r.records[0].source)
    }

    @Test
    fun reentry_withinInterval_recordsConfirmedDirectly() {
        val s = runningCountUp()
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 15 * min)
        assertNull(r.session)
        assertEquals(1, r.records.size)
        assertEquals(RecordStatus.CONFIRMED, r.records[0].status)
        assertEquals(900.0, r.records[0].effectiveSec, 0.001)
        assertEquals(t0, r.records[0].startMs)
        assertEquals(t0 + 15 * min, r.records[0].endMs)
        assertEquals("离开后自动记录", r.records[0].source)
        assertNotNull(r.message)
    }

    @Test
    fun reentry_exceedsInterval_countsFullActualDurationAsUnconfirmed() {
        val s = runningCountUp()
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 55 * min)
        assertNull(r.session)
        assertEquals(1, r.records.size)
        val rec = r.records[0]
        assertEquals(RecordStatus.UNCONFIRMED, rec.status)
        assertEquals(3300.0, rec.effectiveSec, 0.001)
        assertEquals(t0, rec.startMs)
        assertEquals(t0 + 55 * min, rec.endMs)
        assertEquals("离开超时", rec.source)
        assertTrue(r.message!!.contains("标红"))
    }

    @Test
    fun reentry_exactInterval_isStillDirectRecord() {
        val s = runningCountUp()
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 40 * min)
        assertEquals(RecordStatus.CONFIRMED, r.records[0].status)
        assertEquals(2400.0, r.records[0].effectiveSec, 0.001)
    }

    @Test
    fun reentry_afterSeveralConfirmedSegments_usesCurrentSegmentOnly() {
        var s = runningCountUp()
        s = TimerEngine.tick(s, settings, t0 + 40 * min).session!!
        s = TimerEngine.confirmContinue(s, settings, t0 + 40 * min + 1_000L).session!!
        // 第二段开始于 t0+40min+1s；在 50 分钟处被杀，65 分钟处返回（本段 15 分钟 ≤ 40）
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 40 * min + 1_000L + 15 * min)
        assertEquals(RecordStatus.CONFIRMED, r.records[0].status)
        assertEquals(900.0, r.records[0].effectiveSec, 0.001)
        assertEquals(t0 + 40 * min + 1_000L, r.records[0].startMs)
    }

    @Test
    fun countdown_reachesZero_autoConfirmed() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 25 * 60.0, t0)
        val r = TimerEngine.tick(s, settings, t0 + 25 * min)
        assertNull(r.session)
        assertEquals(1, r.records.size)
        assertEquals(RecordStatus.CONFIRMED, r.records[0].status)
        assertEquals(1500.0, r.records[0].effectiveSec, 0.001)
        assertEquals("倒计时完成", r.records[0].source)
    }

    @Test
    fun countdown_manualStop_asksThenIncludesOrExcludes() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 25 * 60.0, t0)
        val stopReq = TimerEngine.requestStop(s, settings, t0 + 10 * min)
        assertEquals(SessionState.WAITING_STOP, stopReq.session?.state)
        val inc = TimerEngine.stopAnswer(stopReq.session!!, settings, true, t0 + 10 * min + 2_000L)
        assertNull(inc.session)
        assertEquals(RecordStatus.CONFIRMED, inc.records[0].status)
        assertEquals(600.0, inc.records[0].effectiveSec, 0.001)

        val exc = TimerEngine.stopAnswer(stopReq.session!!, settings, false, t0 + 10 * min + 2_000L)
        assertEquals(RecordStatus.UNCONFIRMED, exc.records[0].status)
    }

    @Test
    fun countdown_stopTimeout_unconfirmed() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 25 * 60.0, t0)
        val waiting = TimerEngine.requestStop(s, settings, t0 + 10 * min).session!!
        val r = TimerEngine.confirmTimeout(waiting, settings, t0 + 11 * min + 5_000L)
        assertNull(r.session)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(600.0, r.records[0].effectiveSec, 0.001)
    }

    @Test
    fun reentry_countdownReachedTargetWhileAway_isUnconfirmedRed() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 25 * 60.0, t0)
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 30 * min)
        assertNull(r.session)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(1500.0, r.records[0].effectiveSec, 0.001)
        assertEquals(t0 + 25 * min, r.records[0].endMs)
        assertEquals("倒计时结束未确认", r.records[0].source)
    }

    @Test
    fun reentry_countdownReachedTargetBeyondInterval_stillFullDurationUnconfirmed() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 25 * 60.0, t0)
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 55 * min)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(1500.0, r.records[0].effectiveSec, 0.001)
        assertEquals(t0 + 25 * min, r.records[0].endMs)
        assertEquals("倒计时结束未确认", r.records[0].source)
    }

    @Test
    fun reentry_countdownExceedsIntervalBeforeTarget_countsFullElapsedUnconfirmed() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 90 * 60.0, t0)
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 50 * min)
        assertEquals(RecordStatus.UNCONFIRMED, r.records[0].status)
        assertEquals(3000.0, r.records[0].effectiveSec, 0.001)
        assertEquals(t0 + 50 * min, r.records[0].endMs)
        assertEquals("离开超时", r.records[0].source)
    }

    @Test
    fun reentry_countdownWithinIntervalBeforeTarget_recordsConfirmedElapsed() {
        val s = TimerEngine.start(project, Mode.COUNT_DOWN, 25 * 60.0, t0)
        val r = TimerEngine.reconcileOnReturn(s, settings, t0 + 10 * min)
        assertEquals(RecordStatus.CONFIRMED, r.records[0].status)
        assertEquals(600.0, r.records[0].effectiveSec, 0.001)
        assertEquals(t0 + 10 * min, r.records[0].endMs)
        assertEquals("离开后自动记录", r.records[0].source)
    }

    @Test
    fun reentry_waitingConfirm_keptWithinTimeout_andTimesOutAfter() {
        val waiting = TimerEngine.tick(runningCountUp(), settings, t0 + 40 * min).session!!
        val kept = TimerEngine.reconcileOnReturn(waiting, settings, t0 + 40 * min + 30_000L)
        assertEquals(SessionState.WAITING_CONFIRM, kept.session?.state)
        assertTrue(kept.records.isEmpty())

        val timedOut = TimerEngine.reconcileOnReturn(waiting, settings, t0 + 40 * min + 61_000L)
        assertNull(timedOut.session)
        assertEquals(RecordStatus.UNCONFIRMED, timedOut.records[0].status)
        assertEquals(2400.0, timedOut.records[0].effectiveSec, 0.001)
    }

    @Test
    fun reentry_pausedSession_remainsPaused() {
        val p = TimerEngine.pause(runningCountUp(), settings, t0 + 5 * min).session!!
        val r = TimerEngine.reconcileOnReturn(p, settings, t0 + 500 * min)
        assertEquals(SessionState.PAUSED, r.session?.state)
        assertEquals(300.0, r.session!!.segmentAccumSec, 0.001)
        assertTrue(r.records.isEmpty())
    }
}