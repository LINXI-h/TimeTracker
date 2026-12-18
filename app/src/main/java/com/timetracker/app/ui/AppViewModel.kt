package com.timetracker.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.timetracker.app.core.CsvCodec
import com.timetracker.app.core.EngineResult
import com.timetracker.app.core.Mode
import com.timetracker.app.core.PRESET_COLORS
import com.timetracker.app.core.Project
import com.timetracker.app.core.RecordStatus
import com.timetracker.app.core.SessionSnapshot
import com.timetracker.app.core.SessionState
import com.timetracker.app.core.Settings
import com.timetracker.app.core.ThemeMode
import com.timetracker.app.core.TimeRecord
import com.timetracker.app.core.TimerEngine
import com.timetracker.app.data.BackgroundStore
import com.timetracker.app.data.CsvStore
import com.timetracker.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class AppViewModel(app: Application) : AndroidViewModel(app) {

    data class UiState(
        val projects: List<Project> = emptyList(),
        val records: List<TimeRecord> = emptyList(),
        val settings: Settings = Settings(),
        val session: SessionSnapshot? = null,
        val nowMs: Long = System.currentTimeMillis(),
        val tab: Int = 0,
        val selectedProjectId: Long? = null,
        val mode: Mode = Mode.COUNT_UP,
        val cdHours: Int = 0,
        val cdMinutes: Int = 25,
        val cdSeconds: Int = 0,
        val showCountdownDone: Boolean = false,
        val doneSec: Double = 0.0,
        val doneProjectName: String = "",
        val banner: String? = null,
        val foreground: Boolean = true,
        val customBg: Boolean = false,
        val bgRev: Int = 0
    )

    private val repo = Repository(app)
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private val zone: ZoneId get() = ZoneId.systemDefault()

    init {
        val settings = repo.loadSettings()
        val projects = repo.listProjects()
        val saved = repo.loadSession()
        val now = System.currentTimeMillis()
        var session = saved
        var banner: String? = null
        // 冷启动：若存在残留会话（上次被杀/退后台），按时间戳判定
        if (saved != null) {
            val res = TimerEngine.reconcileOnReturn(saved, settings, now)
            res.records.forEach { repo.insertRecord(it) }
            session = res.session
            banner = res.message
            repo.saveSession(session)
        }
        _ui.value = UiState(
            projects = projects,
            records = repo.listRecords(),
            settings = settings,
            session = session,
            nowMs = now,
            selectedProjectId = projects.firstOrNull()?.id,
            banner = banner,
            customBg = BackgroundStore.hasCustom(app)
        )
        viewModelScope.launch {
            while (true) {
                delay(150)
                tickLoop()
            }
        }
    }

    // ---------------- 引擎驱动 ----------------

    private fun tickLoop() {
        val st = _ui.value
        if (!st.foreground) return
        val s = st.session ?: return
        val now = System.currentTimeMillis()
        var cur = st
        when (s.state) {
            SessionState.RUNNING -> {
                val res = TimerEngine.tick(s, st.settings, now)
                if (res.session !== s || res.records.isNotEmpty()) cur = applyResult(cur, res)
            }
            SessionState.WAITING_CONFIRM, SessionState.WAITING_STOP -> {
                if (TimerEngine.isTimeout(s, st.settings, now)) {
                    cur = applyResult(cur, TimerEngine.confirmTimeout(s, st.settings, now))
                }
            }
            SessionState.PAUSED -> {}
        }
        _ui.value = cur.copy(nowMs = now)
    }

    private fun applyResult(st: UiState, res: EngineResult, allowDoneDialog: Boolean = true): UiState {
        res.records.forEach { repo.insertRecord(it) }
        val newSession = res.session
        if (newSession != st.session) repo.saveSession(newSession)

        var done = st.showCountdownDone
        var doneSec = st.doneSec
        var doneName = st.doneProjectName
        if (allowDoneDialog && newSession == null) {
            val doneRec = res.records.firstOrNull { it.source == "倒计时完成" }
            if (doneRec != null) {
                done = true
                doneSec = doneRec.effectiveSec
                doneName = doneRec.projectName
            }
        }
        return st.copy(
            session = newSession,
            records = if (res.records.isEmpty()) st.records else repo.listRecords(),
            banner = res.message ?: st.banner,
            showCountdownDone = done,
            doneSec = doneSec,
            doneProjectName = doneName,
            nowMs = System.currentTimeMillis()
        )
    }

    // ---------------- 前后台切换 ----------------

    /** App 退到后台：落库快照并停止 tick（后台不累计、不响铃、不提醒） */
    fun onAppBackground() {
        val st = _ui.value
        if (!st.foreground) return
        repo.saveSession(st.session)
        _ui.value = st.copy(foreground = false)
    }

    /** 重新回到前台：按时间戳判定残留会话 */
    fun onAppForeground() {
        val st = _ui.value
        if (st.foreground) return
        val now = System.currentTimeMillis()
        val s = st.session
        if (s == null) {
            _ui.value = st.copy(foreground = true, nowMs = now)
            return
        }
        val res = TimerEngine.reconcileOnReturn(s, st.settings, now)
        _ui.value = applyResult(st.copy(foreground = true), res, allowDoneDialog = false)
    }

    // ---------------- 导航与计时输入 ----------------

    fun selectTab(tab: Int) {
        _ui.value = _ui.value.copy(tab = tab)
    }

    fun selectProject(id: Long) {
        _ui.value = _ui.value.copy(selectedProjectId = id)
    }

    fun setMode(mode: Mode) {
        if (_ui.value.session == null) _ui.value = _ui.value.copy(mode = mode)
    }

    fun setCountdown(h: Int, m: Int, s: Int) {
        _ui.value = _ui.value.copy(
            cdHours = h.coerceIn(0, 99),
            cdMinutes = m.coerceIn(0, 599),
            cdSeconds = s.coerceIn(0, 59)
        )
    }

    // ---------------- 计时控制 ----------------

    fun startTimer() {
        val st = _ui.value
        if (st.session != null) {
            toast("已有进行中的计时，请先停止")
            return
        }
        val p = st.projects.firstOrNull { it.id == st.selectedProjectId }
        if (p == null) {
            toast("请先选择项目（可到「项目」页新建）")
            return
        }
        val target = if (st.mode == Mode.COUNT_DOWN) {
            (st.cdHours * 3600 + st.cdMinutes * 60 + st.cdSeconds).toDouble()
        } else 0.0
        if (st.mode == Mode.COUNT_DOWN && target <= 0.0) {
            toast("请设置倒计时时长")
            return
        }
        val s = TimerEngine.start(p, st.mode, target, System.currentTimeMillis())
        repo.saveSession(s)
        _ui.value = st.copy(session = s, nowMs = System.currentTimeMillis(), banner = null)
    }

    fun pauseTimer() {
        val st = _ui.value
        val s = st.session ?: return
        _ui.value = applyResult(st, TimerEngine.pause(s, st.settings, System.currentTimeMillis()))
    }

    fun resumeTimer() {
        val st = _ui.value
        val s = st.session ?: return
        _ui.value = applyResult(st, TimerEngine.resume(s, System.currentTimeMillis()))
    }

    fun stopTimer() {
        val st = _ui.value
        val s = st.session ?: return
        _ui.value = applyResult(st, TimerEngine.requestStop(s, st.settings, System.currentTimeMillis()))
    }

    fun confirmContinue() {
        val st = _ui.value
        val s = st.session ?: return
        _ui.value = applyResult(st, TimerEngine.confirmContinue(s, st.settings, System.currentTimeMillis()))
    }

    fun confirmStop() {
        val st = _ui.value
        val s = st.session ?: return
        _ui.value = applyResult(st, TimerEngine.confirmStop(s, st.settings, System.currentTimeMillis()))
    }

    fun answerCountdownStop(include: Boolean) {
        val st = _ui.value
        val s = st.session ?: return
        _ui.value = applyResult(st, TimerEngine.stopAnswer(s, st.settings, include, System.currentTimeMillis()))
    }

    fun dismissCountdownDone() {
        _ui.value = _ui.value.copy(showCountdownDone = false)
    }

    // ---------------- 项目 ----------------

    fun addProject(name: String, note: String, color: Long) {
        val n = name.trim()
        if (n.isEmpty()) {
            toast("请输入项目名称")
            return
        }
        if (_ui.value.projects.any { it.name == n }) {
            toast("项目名称已存在")
            return
        }
        repo.addProject(Project(name = n, note = note.trim(), color = color, createdAt = System.currentTimeMillis()))
        reload()
        toast("已新增项目「$n」")
    }

    fun updateProject(id: Long, name: String, note: String, color: Long) {
        val n = name.trim()
        if (n.isEmpty()) {
            toast("请输入项目名称")
            return
        }
        if (_ui.value.projects.any { it.name == n && it.id != id }) {
            toast("项目名称已存在")
            return
        }
        repo.updateProject(Project(id = id, name = n, note = note.trim(), color = color))
        reload()
        toast("已保存修改")
    }

    fun deleteProject(id: Long, keepHistory: Boolean) {
        val st = _ui.value
        if (st.session?.projectId == id) {
            toast("该项目正在计时，请先停止")
            return
        }
        val name = st.projects.firstOrNull { it.id == id }?.name ?: ""
        repo.deleteProject(id, keepHistory)
        reload()
        toast(
            if (keepHistory) "已删除「$name」，历史记录已保留"
            else "已删除「$name」及其历史记录"
        )
    }

    // ---------------- 待确认记录 ----------------

    fun confirmPending(r: TimeRecord) {
        repo.setRecordStatus(r.id, RecordStatus.CONFIRMED)
        reload()
        toast("已计入统计")
    }

    fun discardPending(r: TimeRecord) {
        repo.deleteRecord(r.id)
        reload()
        toast("已丢弃")
    }

    fun confirmAllPending() {
        val list = _ui.value.records.filter { it.status == RecordStatus.UNCONFIRMED }
        if (list.isEmpty()) return
        list.forEach { repo.setRecordStatus(it.id, RecordStatus.CONFIRMED) }
        reload()
        toast("已将 ${list.size} 条记录计入统计")
    }

    fun discardAllPending() {
        val list = _ui.value.records.filter { it.status == RecordStatus.UNCONFIRMED }
        if (list.isEmpty()) return
        list.forEach { repo.deleteRecord(it.id) }
        reload()
        toast("已丢弃 ${list.size} 条未确认记录")
    }

    // ---------------- 设置 ----------------

    fun setConfirmInterval(min: Int) {
        val v = min.coerceIn(1, 600)
        repo.setSetting("confirm_interval_min", v.toString())
        _ui.value = _ui.value.copy(settings = _ui.value.settings.copy(confirmIntervalMin = v))
    }

    fun setConfirmTimeout(sec: Int) {
        val v = sec.coerceIn(5, 600)
        repo.setSetting("confirm_timeout_sec", v.toString())
        _ui.value = _ui.value.copy(settings = _ui.value.settings.copy(confirmTimeoutSec = v))
    }

    fun setRingEnabled(enabled: Boolean) {
        repo.setSetting("ring_enabled", enabled.toString())
        _ui.value = _ui.value.copy(settings = _ui.value.settings.copy(ringEnabled = enabled))
    }

    fun setRingVolume(volume: Int) {
        val v = volume.coerceIn(0, 100)
        repo.setSetting("ring_volume", v.toString())
        _ui.value = _ui.value.copy(settings = _ui.value.settings.copy(ringVolume = v))
    }

    fun setThemeMode(mode: ThemeMode) {
        repo.setSetting("theme_mode", mode.name)
        _ui.value = _ui.value.copy(settings = _ui.value.settings.copy(themeMode = mode))
    }

    /** 顶部快捷按钮：在当前生效的白天/黑夜之间一键切换（切为手动模式并记住） */
    fun toggleTheme(currentDark: Boolean) {
        val mode = if (currentDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(mode)
        toast(if (currentDark) "已切换到白天模式" else "已切换到黑夜模式")
    }

    // ---------------- 自定义玻璃背景 ----------------

    /** 从系统图片选择器选中图片后复制到应用私有目录，玻璃界面保持不变 */
    fun setCustomBackground(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    BackgroundStore.saveFromUri(getApplication(), uri)
                } catch (_: Exception) {
                    false
                }
            }
            if (ok) {
                _ui.value = _ui.value.copy(customBg = true, bgRev = _ui.value.bgRev + 1)
                toast("已更换背景图片")
            } else {
                toast("图片读取失败，请换一张图片重试")
            }
        }
    }

    /** 恢复内置的院子蓝花楹背景 */
    fun resetBackground() {
        viewModelScope.launch {
            if (_ui.value.customBg) {
                withContext(Dispatchers.IO) { BackgroundStore.clear(getApplication()) }
                _ui.value = _ui.value.copy(customBg = false, bgRev = _ui.value.bgRev + 1)
                toast("已恢复默认背景")
            }
        }
    }

    // ---------------- CSV 导入导出 ----------------

    fun exportCsv() {
        viewModelScope.launch {
            val st = _ui.value
            val msg = withContext(Dispatchers.IO) {
                try {
                    val sorted = st.records.sortedBy { it.startMs }
                    val csv = CsvCodec.encode(sorted, zone)
                    val fileName = "timetracker_export_" +
                        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now()) + ".csv"
                    val loc = CsvStore.export(getApplication(), fileName, "\uFEFF" + csv)
                    "已导出 ${sorted.size} 条记录到「$loc」"
                } catch (e: Exception) {
                    "导出失败：${e.message ?: "未知错误"}"
                }
            }
            toast(msg)
        }
    }

    fun importCsv(uri: Uri) {
        viewModelScope.launch {
            val msg = withContext(Dispatchers.IO) {
                try {
                    val text = CsvStore.readText(getApplication(), uri)
                    val parsed = CsvCodec.decode(text, zone)
                    val projectsByName = repo.listProjects().associateBy { it.name }.toMutableMap()
                    val keys = repo.listRecords().map { CsvCodec.dedupeKey(it) }.toMutableSet()
                    var added = 0
                    var dup = 0
                    for (r in parsed.records) {
                        val key = CsvCodec.dedupeKey(r)
                        if (!keys.add(key)) {
                            dup++
                            continue
                        }
                        var p = projectsByName[r.projectName]
                        if (p == null) {
                            val color = PRESET_COLORS[projectsByName.size % PRESET_COLORS.size]
                            val np = Project(
                                name = r.projectName,
                                note = "从 CSV 导入",
                                color = color,
                                createdAt = System.currentTimeMillis()
                            )
                            val id = repo.addProject(np)
                            p = np.copy(id = id)
                            projectsByName[r.projectName] = p
                        }
                        repo.insertRecord(r.copy(projectId = p.id))
                        added++
                    }
                    val invalidPart = if (parsed.invalidRows > 0) "，无效 ${parsed.invalidRows} 行" else ""
                    "导入完成：新增 $added 条，跳过重复 $dup 条$invalidPart"
                } catch (e: Exception) {
                    "导入失败：${e.message ?: "请检查文件格式"}"
                }
            }
            reload()
            toast(msg)
        }
    }

    // ---------------- 工具 ----------------

    private fun reload() {
        val st = _ui.value
        val projects = repo.listProjects()
        val sel = st.selectedProjectId?.takeIf { id -> projects.any { it.id == id } } ?: projects.firstOrNull()?.id
        _ui.value = st.copy(
            projects = projects,
            records = repo.listRecords(),
            selectedProjectId = sel,
            nowMs = System.currentTimeMillis()
        )
    }

    fun toast(msg: String) {
        _ui.value = _ui.value.copy(banner = msg)
    }

    fun clearBanner(msg: String?) {
        if (_ui.value.banner == msg) _ui.value = _ui.value.copy(banner = null)
    }
}