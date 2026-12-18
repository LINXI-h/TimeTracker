package com.timetracker.app.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timetracker.app.core.RecordStatus
import com.timetracker.app.core.SessionState
import com.timetracker.app.core.ThemeMode
import com.timetracker.app.core.TimeFmt
import com.timetracker.app.ui.components.BannerHost
import com.timetracker.app.ui.components.ConfirmIntervalDialog
import com.timetracker.app.ui.components.CountdownDoneDialog
import com.timetracker.app.ui.components.CountdownStopDialog
import com.timetracker.app.ui.components.FloatingNav
import com.timetracker.app.ui.components.GlassBackground
import com.timetracker.app.ui.components.RingPlayer
import com.timetracker.app.ui.pages.ProjectsPage
import com.timetracker.app.ui.pages.SettingsPage
import com.timetracker.app.ui.pages.StatsPage
import com.timetracker.app.ui.pages.TimerPage
import com.timetracker.app.ui.theme.DarkAppColors
import com.timetracker.app.ui.theme.LightAppColors
import com.timetracker.app.ui.theme.LocalAppColors

@Composable
fun AppRoot(vm: AppViewModel) {
    val st by vm.ui.collectAsStateWithLifecycle()
    // 主题：跟随系统时读取系统深色模式（小米澎湃OS / MIUI 的深色模式会切换 uiMode）
    val systemDark = isSystemInDarkTheme()
    val dark = when (st.settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkAppColors else LightAppColors

    // 状态栏 / 导航栏图标颜色跟随当前主题（深浅）
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                secondary = colors.accent2,
                background = colors.bg,
                onBackground = colors.text,
                surface = colors.surface,
                onSurface = colors.text,
                surfaceVariant = colors.surface,
                onSurfaceVariant = colors.textSecondary,
                outline = colors.cardBorder
            ) else lightColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                secondary = colors.accent2,
                background = colors.bg,
                onBackground = colors.text,
                surface = colors.surface,
                onSurface = colors.text,
                surfaceVariant = colors.surface,
                onSurfaceVariant = colors.textSecondary,
                outline = colors.cardBorder
            )
        ) {
            Box(Modifier.fillMaxSize().background(colors.bg)) {
                GlassBackground(Modifier.fillMaxSize(), customBg = st.customBg, bgRev = st.bgRev)
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    val landscape = maxWidth > maxHeight
                    // 竖屏悬浮导航：更窄的椭圆胶囊，宽度约为屏宽 68%（250–320dp），不贴左右边缘
                    val portraitNavWidth = (maxWidth * 0.68f).coerceIn(250.dp, 320.dp)
                    val pendingCount = remember(st.records) {
                        st.records.count { it.status == RecordStatus.UNCONFIRMED }
                    }
                    val toggleTheme: () -> Unit = { vm.toggleTheme(dark) }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (landscape) Modifier.padding(start = 86.dp)
                                else Modifier.padding(bottom = 116.dp)
                            )
                    ) {
                        when (st.tab) {
                            0 -> TimerPage(vm, st, landscape, dark, toggleTheme)
                            1 -> ProjectsPage(vm, st, dark, toggleTheme)
                            2 -> StatsPage(vm, st, dark, toggleTheme)
                            else -> SettingsPage(vm, st, dark, toggleTheme)
                        }
                    }

                    if (landscape) {
                        FloatingNav(
                            tab = st.tab,
                            pendingCount = pendingCount,
                            landscape = true,
                            onSelect = vm::selectTab,
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
                        )
                    } else {
                        FloatingNav(
                            tab = st.tab,
                            pendingCount = pendingCount,
                            landscape = false,
                            onSelect = vm::selectTab,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp)
                                .width(portraitNavWidth)
                        )
                    }

                    // 确认弹窗（置顶、不可绕过）
                    val s = st.session
                    if (s != null && (s.state == SessionState.WAITING_CONFIRM || s.state == SessionState.WAITING_STOP)) {
                        val since = s.waitingSinceWallMs ?: st.nowMs
                        val remainingMs = (st.settings.confirmTimeoutMs - (st.nowMs - since)).coerceAtLeast(0L)
                        val remainingSec = ((remainingMs + 999) / 1000).toInt()
                        if (s.state == SessionState.WAITING_CONFIRM) {
                            ConfirmIntervalDialog(
                                projectName = s.projectName,
                                intervalMin = st.settings.confirmIntervalMin,
                                remainingSec = remainingSec,
                                timeoutSec = st.settings.confirmTimeoutSec,
                                onContinue = vm::confirmContinue,
                                onStop = vm::confirmStop
                            )
                        } else {
                            CountdownStopDialog(
                                projectName = s.projectName,
                                elapsedText = TimeFmt.human(s.segmentAccumSec),
                                remainingSec = remainingSec,
                                timeoutSec = st.settings.confirmTimeoutSec,
                                onInclude = { vm.answerCountdownStop(true) },
                                onExclude = { vm.answerCountdownStop(false) }
                            )
                        }
                    }

                    if (st.showCountdownDone) {
                        CountdownDoneDialog(
                            projectName = st.doneProjectName,
                            doneText = TimeFmt.human(st.doneSec),
                            onDismiss = vm::dismissCountdownDone
                        )
                    }

                    // 响铃：仅在前台且开关开启时
                    val ringing = st.foreground && st.settings.ringEnabled && (
                        st.showCountdownDone ||
                            s?.state == SessionState.WAITING_CONFIRM ||
                            s?.state == SessionState.WAITING_STOP
                        )
                    RingPlayer(ringing, st.settings.ringVolume)

                    BannerHost(st.banner) { msg -> vm.clearBanner(msg) }
                }
            }
        }
    }
}