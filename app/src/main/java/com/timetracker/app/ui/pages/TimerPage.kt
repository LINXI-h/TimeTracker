package com.timetracker.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timetracker.app.core.Mode
import com.timetracker.app.core.RecordStatus
import com.timetracker.app.core.SessionSnapshot
import com.timetracker.app.core.SessionState
import com.timetracker.app.core.TimeFmt
import com.timetracker.app.core.TimerEngine
import com.timetracker.app.ui.AppViewModel
import com.timetracker.app.ui.components.*
import com.timetracker.app.ui.theme.LocalAppColors

@Composable
fun TimerPage(
    vm: AppViewModel,
    st: AppViewModel.UiState,
    landscape: Boolean,
    dark: Boolean,
    onToggleTheme: () -> Unit
) {
    val c = LocalAppColors.current
    val s = st.session
    val pending = remember(st.records) { st.records.filter { it.status == RecordStatus.UNCONFIRMED } }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("计时", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ThemeToggleButton(dark = dark, onClick = onToggleTheme)
            Spacer(Modifier.width(8.dp))
            StatusChip(s?.state)
        }
        Spacer(Modifier.height(12.dp))
        if (pending.isNotEmpty()) {
            PendingBanner(count = pending.size) { vm.selectTab(1) }
            Spacer(Modifier.height(12.dp))
        }
        if (s == null) IdleContent(vm, st, landscape)
        else ActiveContent(vm, st, s, landscape)
    }
}

@Composable
private fun StatusChip(state: SessionState?) {
    val c = LocalAppColors.current
    val text: String
    val color = when (state) {
        null -> { text = "空闲"; c.textSecondary }
        SessionState.RUNNING -> { text = "计时中"; c.success }
        SessionState.PAUSED -> { text = "已暂停"; c.warning }
        SessionState.WAITING_CONFIRM, SessionState.WAITING_STOP -> { text = "等待确认"; c.accent }
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PendingBanner(count: Int, onGo: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.danger.copy(alpha = 0.14f))
            .border(1.dp, c.danger.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "有 $count 条未确认记录",
            color = c.danger,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Text(
            "去确认",
            color = c.accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onGo)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun IdleContent(vm: AppViewModel, st: AppViewModel.UiState, landscape: Boolean) {
    val c = LocalAppColors.current
    val targetSec = (st.cdHours * 3600 + st.cdMinutes * 60 + st.cdSeconds).toDouble()
    val centerText = if (st.mode == Mode.COUNT_UP) "00:00" else TimeFmt.clock(targetSec)
    val subText = if (st.mode == Mode.COUNT_UP) {
        "本段 00:00 / ${TimeFmt.clock(st.settings.confirmIntervalSec)}"
    } else {
        "目标 ${TimeFmt.clock(targetSec)}"
    }
    val selectors: @Composable ColumnScope.() -> Unit = {
        ProjectSelector(st.projects, st.selectedProjectId, vm::selectProject)
        Spacer(Modifier.height(12.dp))
        ModeSelector(st.mode, vm::setMode)
        if (st.mode == Mode.COUNT_DOWN) {
            Spacer(Modifier.height(12.dp))
            CountdownInputs(st.cdHours, st.cdMinutes, st.cdSeconds, vm::setCountdown)
        }
    }

    if (landscape) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), content = selectors)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                TimerRing(progress = 0f, size = 210.dp, centerText = centerText, subText = subText)
                Spacer(Modifier.height(14.dp))
                PrimaryButton("开始", vm::startTimer, Modifier.width(200.dp), enabled = st.projects.isNotEmpty())
                if (st.projects.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("请先到「项目」页新建一个项目", color = c.textSecondary, fontSize = 12.sp)
                }
            }
        }
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth(), content = selectors)
            Spacer(Modifier.height(24.dp))
            TimerRing(progress = 0f, size = 270.dp, centerText = centerText, subText = subText)
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                "开始", vm::startTimer,
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                enabled = st.projects.isNotEmpty()
            )
            if (st.projects.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("请先到「项目」页新建一个项目", color = c.textSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ActiveContent(vm: AppViewModel, st: AppViewModel.UiState, s: SessionSnapshot, landscape: Boolean) {
    val c = LocalAppColors.current
    val now = st.nowMs
    val elapsedSeg = TimerEngine.elapsedInSegment(s, now)
    val total = TimerEngine.totalElapsed(s, now)
    val intervalSec = st.settings.confirmIntervalSec
    val isUp = s.mode == Mode.COUNT_UP

    val progress: Float
    val centerText: String
    val subText: String
    if (isUp) {
        progress = (elapsedSeg / intervalSec).toFloat()
        centerText = TimeFmt.clock(total)
        subText = "本段 ${TimeFmt.clock(elapsedSeg)} / ${TimeFmt.clock(intervalSec)}"
    } else {
        val remaining = (s.targetSec - total).coerceAtLeast(0.0)
        progress = (total / s.targetSec.coerceAtLeast(1.0)).toFloat()
        centerText = TimeFmt.clock(remaining)
        subText = "已过 ${TimeFmt.clock(total)} / 目标 ${TimeFmt.clock(s.targetSec)}"
    }
    val paused = s.state == SessionState.PAUSED
    val ringSize = if (landscape) 205.dp else 280.dp
    val projectColor = st.projects.firstOrNull { it.id == s.projectId }?.color ?: 0xFF5B8DEF

    val info: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColorDot(projectColor, 10.dp)
            Spacer(Modifier.width(8.dp))
            Text(s.projectName, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            TagChip(s.mode.label, c.accent)
        }
    }
    val ring: @Composable () -> Unit = {
        TimerRing(
            progress = progress,
            size = ringSize,
            centerText = centerText,
            subText = subText,
            accent = if (paused) c.warning else c.accent
        )
    }
    val controls: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (landscape) 0.dp else 16.dp)
        ) {
            if (paused) PrimaryButton("继续", vm::resumeTimer, Modifier.weight(1f))
            else GhostButton("暂停", vm::pauseTimer, Modifier.weight(1f))
            DangerGhostButton("停止", vm::stopTimer, Modifier.weight(1f))
        }
    }

    if (landscape) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                info()
                Spacer(Modifier.height(8.dp))
                ring()
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (paused) {
                    TagChip("已暂停 · 不累计时长", c.warning)
                    Spacer(Modifier.height(12.dp))
                }
                if (isUp) {
                    Text("已确认累计 ${TimeFmt.clock(s.confirmedSec)}", color = c.textSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                }
                controls()
                Spacer(Modifier.height(12.dp))
                Text(
                    if (isUp) "每满 ${st.settings.confirmIntervalMin} 分钟需确认一次，确认后才计入"
                    else "到点响铃并自动计入统计，中途停止会询问是否计入",
                    color = c.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
        }
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            info()
            Spacer(Modifier.height(18.dp))
            ring()
            Spacer(Modifier.height(8.dp))
            if (isUp) {
                Text("已确认累计 ${TimeFmt.clock(s.confirmedSec)}", color = c.textSecondary, fontSize = 14.sp)
            }
            if (paused) {
                Spacer(Modifier.height(8.dp))
                TagChip("已暂停 · 不累计时长", c.warning)
            }
            Spacer(Modifier.height(22.dp))
            controls()
            Spacer(Modifier.height(12.dp))
            Text(
                if (isUp) "每满 ${st.settings.confirmIntervalMin} 分钟需确认一次，确认后才计入"
                else "到点响铃并自动计入统计，中途停止会询问是否计入",
                color = c.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}