package com.timetracker.app.core

import kotlin.math.roundToLong

/** 一次引擎操作的结果 */
data class EngineResult(
    val session: SessionSnapshot?,
    val records: List<TimeRecord> = emptyList(),
    val message: String? = null
)

/**
 * 计时状态机（纯函数，不依赖 Android）。
 *
 * 规则摘要：
 * - 正计时每满确认间隔（默认 40 分钟）进入 WAITING_CONFIRM：继续计时→本段计入并开新段；停止/超时→本段未确认。
 * - 倒计时到点自动计入；中途停止进入 WAITING_STOP：计入/不计入；超时→未确认。
 * - 退到后台或被杀不累计、不响铃；重新进入时按时间戳判定（reconcileOnReturn）：
 *     · 当前段未超过确认间隔且倒计时未到点 → 按实际离开时长直接记录（已确认）
 *     · 当前段已超过确认间隔 → 按「开始时间 → 重新进入时间」的完整实际时长记录，标为未确认（待二次确认，列表标红）
 *     · 倒计时在离开期间已到点 → 按完整倒计时时长记录，标为未确认（列表标红），不再自动当作已完成
 */
object TimerEngine {

    private fun round1(v: Double): Double = (v * 10.0).roundToLong() / 10.0

    fun elapsedInSegment(s: SessionSnapshot, nowMs: Long): Double {
        val running = if (s.state == SessionState.RUNNING && s.runStartWallMs != null) {
            (nowMs - s.runStartWallMs).coerceAtLeast(0L) / 1000.0
        } else 0.0
        return (s.segmentAccumSec + running).coerceAtLeast(0.0)
    }

    /** 会话累计有效时长（正计时含此前已确认的各段） */
    fun totalElapsed(s: SessionSnapshot, nowMs: Long): Double =
        if (s.mode == Mode.COUNT_UP) s.confirmedSec + elapsedInSegment(s, nowMs)
        else elapsedInSegment(s, nowMs)

    fun isTimeout(s: SessionSnapshot, settings: Settings, nowMs: Long): Boolean {
        if (s.state != SessionState.WAITING_CONFIRM && s.state != SessionState.WAITING_STOP) return false
        val since = s.waitingSinceWallMs ?: return false
        return nowMs - since >= settings.confirmTimeoutMs
    }

    fun start(project: Project, mode: Mode, targetSec: Double, nowMs: Long): SessionSnapshot =
        SessionSnapshot(
            projectId = project.id,
            projectName = project.name,
            mode = mode,
            targetSec = targetSec,
            state = SessionState.RUNNING,
            segmentAccumSec = 0.0,
            runStartWallMs = nowMs,
            segmentStartWallMs = nowMs,
            confirmedSec = 0.0
        )

    /** 每 tick 调用：检查是否到达确认点 / 倒计时归零 */
    fun tick(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        if (s.state != SessionState.RUNNING) return EngineResult(s)
        val e = elapsedInSegment(s, nowMs)
        return when (s.mode) {
            Mode.COUNT_UP -> {
                val interval = settings.confirmIntervalSec
                if (e >= interval) {
                    val waiting = s.copy(
                        state = SessionState.WAITING_CONFIRM,
                        segmentAccumSec = interval,
                        runStartWallMs = null,
                        waitingSinceWallMs = nowMs
                    )
                    EngineResult(waiting)
                } else EngineResult(s)
            }
            Mode.COUNT_DOWN -> {
                if (e >= s.targetSec) {
                    val finishMs = s.segmentStartWallMs + (s.targetSec * 1000.0).roundToLong()
                    val rec = TimeRecord(
                        projectId = s.projectId,
                        projectName = s.projectName,
                        mode = s.mode,
                        startMs = s.segmentStartWallMs,
                        endMs = finishMs,
                        effectiveSec = round1(s.targetSec),
                        status = RecordStatus.CONFIRMED,
                        source = "倒计时完成"
                    )
                    EngineResult(null, listOf(rec), "倒计时结束，已计入统计")
                } else EngineResult(s)
            }
        }
    }

    /** 确认弹窗：继续计时（本段计入，开启下一段） */
    fun confirmContinue(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        if (s.state != SessionState.WAITING_CONFIRM) return EngineResult(s)
        val interval = settings.confirmIntervalSec
        val rec = TimeRecord(
            projectId = s.projectId,
            projectName = s.projectName,
            mode = Mode.COUNT_UP,
            startMs = s.segmentStartWallMs,
            endMs = s.segmentStartWallMs + (interval * 1000.0).roundToLong(),
            effectiveSec = round1(interval),
            status = RecordStatus.CONFIRMED,
            source = "正计时确认"
        )
        val next = s.copy(
            state = SessionState.RUNNING,
            confirmedSec = s.confirmedSec + interval,
            segmentAccumSec = 0.0,
            runStartWallMs = nowMs,
            segmentStartWallMs = nowMs,
            waitingSinceWallMs = null
        )
        return EngineResult(next, listOf(rec), null)
    }

    /** 确认弹窗：停止计时（本段不计入，标未确认） */
    fun confirmStop(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        if (s.state != SessionState.WAITING_CONFIRM) return EngineResult(s)
        val interval = settings.confirmIntervalSec
        val rec = TimeRecord(
            projectId = s.projectId,
            projectName = s.projectName,
            mode = Mode.COUNT_UP,
            startMs = s.segmentStartWallMs,
            endMs = s.segmentStartWallMs + (interval * 1000.0).roundToLong(),
            effectiveSec = round1(interval),
            status = RecordStatus.UNCONFIRMED,
            source = "确认时停止"
        )
        return EngineResult(null, listOf(rec), "本段未计入，已标为未确认")
    }

    /** 确认弹窗超时：自动停止并标未确认 */
    fun confirmTimeout(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        return when (s.state) {
            SessionState.WAITING_CONFIRM -> {
                val interval = settings.confirmIntervalSec
                val rec = TimeRecord(
                    projectId = s.projectId,
                    projectName = s.projectName,
                    mode = Mode.COUNT_UP,
                    startMs = s.segmentStartWallMs,
                    endMs = s.segmentStartWallMs + (interval * 1000.0).roundToLong(),
                    effectiveSec = round1(interval),
                    status = RecordStatus.UNCONFIRMED,
                    source = "确认超时"
                )
                EngineResult(null, listOf(rec), "超时未确认，已自动停止并标为未确认")
            }
            SessionState.WAITING_STOP -> {
                val rec = TimeRecord(
                    projectId = s.projectId,
                    projectName = s.projectName,
                    mode = s.mode,
                    startMs = s.segmentStartWallMs,
                    endMs = nowMs,
                    effectiveSec = round1(s.segmentAccumSec),
                    status = RecordStatus.UNCONFIRMED,
                    source = "确认超时"
                )
                EngineResult(null, listOf(rec), "超时未确认，本段已标为未确认")
            }
            else -> EngineResult(s)
        }
    }

    /** 暂停：不累计时长，确认周期同步暂停 */
    fun pause(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        if (s.state != SessionState.RUNNING) return EngineResult(s)
        val e = elapsedInSegment(s, nowMs)
        // 若恰好已到确认点，优先进入确认流程
        if (s.mode == Mode.COUNT_UP && e >= settings.confirmIntervalSec) return tick(s, settings, nowMs)
        if (s.mode == Mode.COUNT_DOWN && e >= s.targetSec) return tick(s, settings, nowMs)
        return EngineResult(s.copy(state = SessionState.PAUSED, segmentAccumSec = e, runStartWallMs = null))
    }

    /** 继续（从暂停恢复） */
    fun resume(s: SessionSnapshot, nowMs: Long): EngineResult {
        if (s.state != SessionState.PAUSED) return EngineResult(s)
        return EngineResult(s.copy(state = SessionState.RUNNING, runStartWallMs = nowMs))
    }

    /**
     * 用户点「停止」：
     * - 正计时：本段零头直接标未确认并结束；
     * - 倒计时：进入 WAITING_STOP 询问是否计入。
     */
    fun requestStop(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        val e = elapsedInSegment(s, nowMs)
        return if (s.mode == Mode.COUNT_UP) {
            if (e < 0.5) EngineResult(null, emptyList(), "已停止")
            else {
                val rec = TimeRecord(
                    projectId = s.projectId,
                    projectName = s.projectName,
                    mode = Mode.COUNT_UP,
                    startMs = s.segmentStartWallMs,
                    endMs = nowMs,
                    effectiveSec = round1(e),
                    status = RecordStatus.UNCONFIRMED,
                    source = "手动停止"
                )
                EngineResult(null, listOf(rec), "本段未计入，已标为未确认")
            }
        } else {
            if (e < 0.5) EngineResult(null, emptyList(), "已停止")
            else {
                val waiting = s.copy(
                    state = SessionState.WAITING_STOP,
                    segmentAccumSec = e,
                    runStartWallMs = null,
                    waitingSinceWallMs = nowMs
                )
                EngineResult(waiting)
            }
        }
    }

    /** 倒计时中途停止：回答是否计入 */
    fun stopAnswer(s: SessionSnapshot, settings: Settings, include: Boolean, nowMs: Long): EngineResult {
        if (s.state != SessionState.WAITING_STOP) return EngineResult(s)
        val rec = TimeRecord(
            projectId = s.projectId,
            projectName = s.projectName,
            mode = s.mode,
            startMs = s.segmentStartWallMs,
            endMs = nowMs,
            effectiveSec = round1(s.segmentAccumSec),
            status = if (include) RecordStatus.CONFIRMED else RecordStatus.UNCONFIRMED,
            source = "倒计时手动停止"
        )
        return EngineResult(
            null,
            listOf(rec),
            if (include) "已计入统计" else "本段未计入，已标为未确认"
        )
    }

    /**
     * 退到后台 / 被杀后重新进入前台时调用（开始时间取自会话里记住的 segmentStartWallMs）：
     * - RUNNING 正计时：
     *     · 本段 ≤ 确认间隔 → 按实际时长直接记录为已确认，会话结束
     *     · 本段 > 确认间隔 → 按「开始时间 → 重新进入时间」的完整实际时长记为未确认（待二次确认），会话结束
     * - RUNNING 倒计时：
     *     · 离开期间已到点 → 按完整倒计时时长记为未确认（结束时间未确认，需二次确认），会话结束
     *     · 未到点且本段 > 确认间隔 → 按实际离开时长记为未确认，会话结束
     *     · 未到点且本段 ≤ 确认间隔 → 按实际时长直接记录为已确认，会话结束
     * - PAUSED → 保持不变
     * - WAITING_* → 超时时间内保留弹窗，超时则转未确认并结束
     */
    fun reconcileOnReturn(s: SessionSnapshot, settings: Settings, nowMs: Long): EngineResult {
        val interval = settings.confirmIntervalSec
        return when (s.state) {
            SessionState.PAUSED -> EngineResult(s)

            SessionState.WAITING_CONFIRM, SessionState.WAITING_STOP -> {
                val since = s.waitingSinceWallMs ?: nowMs
                if (nowMs - since <= settings.confirmTimeoutMs) EngineResult(s)
                else confirmTimeout(s, settings, nowMs)
            }

            SessionState.RUNNING -> {
                val e = elapsedInSegment(s, nowMs)
                if (e < 0.5) return EngineResult(null, emptyList(), "已停止")

                if (s.mode == Mode.COUNT_UP) {
                    if (e <= interval) {
                        val sec = round1(e)
                        val rec = TimeRecord(
                            projectId = s.projectId,
                            projectName = s.projectName,
                            mode = Mode.COUNT_UP,
                            startMs = s.segmentStartWallMs,
                            endMs = nowMs,
                            effectiveSec = sec,
                            status = RecordStatus.CONFIRMED,
                            source = "离开后自动记录"
                        )
                        EngineResult(null, listOf(rec), "重新进入：已自动记录本段 ${TimeFmt.human(sec)}")
                    } else {
                        // 超过确认间隔：按记住的开始时间到重新进入的完整实际时长计算，标红待二次确认
                        val sec = round1(e)
                        val rec = TimeRecord(
                            projectId = s.projectId,
                            projectName = s.projectName,
                            mode = Mode.COUNT_UP,
                            startMs = s.segmentStartWallMs,
                            endMs = nowMs,
                            effectiveSec = sec,
                            status = RecordStatus.UNCONFIRMED,
                            source = "离开超时"
                        )
                        EngineResult(
                            null,
                            listOf(rec),
                            "离开已超过确认间隔：按实际时长 ${TimeFmt.human(sec)} 记录并标红，待你确认后才计入"
                        )
                    }
                } else {
                    val finishMs = s.segmentStartWallMs + (s.targetSec * 1000.0).roundToLong()
                    when {
                        e >= s.targetSec -> {
                            // 倒计时在离开期间已到点：结束时间未经确认，按完整倒计时时长记为未确认并标红
                            val sec = round1(s.targetSec)
                            val rec = TimeRecord(
                                projectId = s.projectId,
                                projectName = s.projectName,
                                mode = Mode.COUNT_DOWN,
                                startMs = s.segmentStartWallMs,
                                endMs = finishMs,
                                effectiveSec = sec,
                                status = RecordStatus.UNCONFIRMED,
                                source = "倒计时结束未确认"
                            )
                            EngineResult(
                                null,
                                listOf(rec),
                                "倒计时结束但未确认：已标红并按 ${TimeFmt.human(sec)} 记录，待你确认后才计入"
                            )
                        }
                        e > interval -> {
                            val sec = round1(e)
                            val rec = TimeRecord(
                                projectId = s.projectId,
                                projectName = s.projectName,
                                mode = Mode.COUNT_DOWN,
                                startMs = s.segmentStartWallMs,
                                endMs = nowMs,
                                effectiveSec = sec,
                                status = RecordStatus.UNCONFIRMED,
                                source = "离开超时"
                            )
                            EngineResult(
                                null,
                                listOf(rec),
                                "离开已超过确认间隔：按实际时长 ${TimeFmt.human(sec)} 记录并标红，待你确认后才计入"
                            )
                        }
                        else -> {
                            val sec = round1(e)
                            val rec = TimeRecord(
                                projectId = s.projectId,
                                projectName = s.projectName,
                                mode = Mode.COUNT_DOWN,
                                startMs = s.segmentStartWallMs,
                                endMs = nowMs,
                                effectiveSec = sec,
                                status = RecordStatus.CONFIRMED,
                                source = "离开后自动记录"
                            )
                            EngineResult(null, listOf(rec), "重新进入：已自动记录本段 ${TimeFmt.human(sec)}")
                        }
                    }
                }
            }
        }
    }
}