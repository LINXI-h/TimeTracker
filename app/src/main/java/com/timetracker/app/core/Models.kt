package com.timetracker.app.core

/** 计时模式 */
enum class Mode(val label: String) {
    COUNT_UP("正计时"),
    COUNT_DOWN("倒计时");

    companion object {
        fun fromLabel(s: String): Mode? = entries.firstOrNull { it.label == s.trim() }
    }
}

/** 记录状态：只有 CONFIRMED 计入统计 */
enum class RecordStatus(val label: String) {
    CONFIRMED("已确认"),
    UNCONFIRMED("未确认");

    companion object {
        fun fromLabel(s: String): RecordStatus? = entries.firstOrNull { it.label == s.trim() }
    }
}

/** 计时会话状态 */
enum class SessionState {
    RUNNING,          // 计时中
    PAUSED,           // 已暂停
    WAITING_CONFIRM,  // 正计时到达确认点，等待「继续计时 / 停止计时」
    WAITING_STOP      // 倒计时中途停止，等待「计入统计 / 不计入」
}

data class Project(
    val id: Long = 0,
    val name: String,
    val note: String = "",
    val color: Long = 0xFF5B8DEF,
    val createdAt: Long = 0
)

data class TimeRecord(
    val id: Long = 0,
    val projectId: Long = 0,
    val projectName: String,
    val mode: Mode,
    val startMs: Long,
    val endMs: Long,
    val effectiveSec: Double,
    val status: RecordStatus,
    val source: String = ""
)

/** 主题模式：默认跟随系统（与小米澎湃OS / MIUI 的深色模式自动同步） */
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("白天"),
    DARK("黑夜");

    companion object {
        fun fromName(s: String?): ThemeMode? = entries.firstOrNull { it.name == s }
    }
}

data class Settings(
    val confirmIntervalMin: Int = 40,
    val confirmTimeoutSec: Int = 60,
    val ringEnabled: Boolean = true,
    val ringVolume: Int = 80,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    val confirmIntervalSec: Double get() = confirmIntervalMin * 60.0
    val confirmTimeoutMs: Long get() = confirmTimeoutSec * 1000L
}

/**
 * 活动会话快照（落库保存）。
 * - RUNNING：当前段有效时长 = segmentAccumSec + (now - runStartWallMs) / 1000
 * - PAUSED：当前段有效时长 = segmentAccumSec（不随时间增长）
 * - WAITING_CONFIRM：segmentAccumSec 冻结为确认间隔
 * - WAITING_STOP：segmentAccumSec 冻结为停止时的倒计时已过时长
 */
data class SessionSnapshot(
    val projectId: Long,
    val projectName: String,
    val mode: Mode,
    val targetSec: Double = 0.0,
    val state: SessionState = SessionState.RUNNING,
    val segmentAccumSec: Double = 0.0,
    val runStartWallMs: Long? = null,
    val segmentStartWallMs: Long = 0L,
    val confirmedSec: Double = 0.0,
    val waitingSinceWallMs: Long? = null
)

/** 预设项目颜色 */
val PRESET_COLORS: List<Long> = listOf(
    0xFF5B8DEF, 0xFF34C759, 0xFFFF9F0A, 0xFFFF453A, 0xFFBF5AF2,
    0xFF64D2FF, 0xFFFFD60A, 0xFF30D158, 0xFFFF375F, 0xFFA2845E
)