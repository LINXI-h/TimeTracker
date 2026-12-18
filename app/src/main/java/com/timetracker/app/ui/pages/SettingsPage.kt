package com.timetracker.app.ui.pages

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timetracker.app.core.ThemeMode
import com.timetracker.app.ui.AppViewModel
import com.timetracker.app.ui.components.*
import com.timetracker.app.ui.theme.LocalAppColors
import kotlin.math.roundToInt

private data class SettingEdit(
    val title: String,
    val initial: Int,
    val min: Int,
    val max: Int,
    val unit: String,
    val onConfirm: (Int) -> Unit
)

@Composable
fun SettingsPage(
    vm: AppViewModel,
    st: AppViewModel.UiState,
    dark: Boolean,
    onToggleTheme: () -> Unit
) {
    val c = LocalAppColors.current
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<SettingEdit?>(null) }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.setCustomBackground(uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PageTitle("设置")
            Spacer(Modifier.weight(1f))
            ThemeToggleButton(dark = dark, onClick = onToggleTheme)
        }
        Spacer(Modifier.height(14.dp))

        SectionTitle("计时与确认")
        Spacer(Modifier.height(10.dp))
        AppCard(Modifier.fillMaxWidth()) {
            SettingRow(
                title = "确认间隔",
                desc = "正计时每满该间隔需确认一次；也是离开后重进判定的阈值",
                value = "${st.settings.confirmIntervalMin} 分钟"
            ) {
                editing = SettingEdit("确认间隔（分钟）", st.settings.confirmIntervalMin, 1, 600, "分钟", vm::setConfirmInterval)
            }
            HorizontalDivider(color = c.cardBorder, modifier = Modifier.padding(vertical = 6.dp))
            SettingRow(
                title = "弹窗确认时限",
                desc = "确认弹窗等待回答的最长时间，超时按未确认处理",
                value = "${st.settings.confirmTimeoutSec} 秒"
            ) {
                editing = SettingEdit("弹窗确认时限（秒）", st.settings.confirmTimeoutSec, 5, 600, "秒", vm::setConfirmTimeout)
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("铃声")
        Spacer(Modifier.height(10.dp))
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("响铃", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("确认弹窗和倒计时结束时响铃（内置提示音）", color = c.textSecondary, fontSize = 12.sp)
                }
                Switch(
                    checked = st.settings.ringEnabled,
                    onCheckedChange = vm::setRingEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("音量", color = c.text, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Slider(
                    value = st.settings.ringVolume.toFloat(),
                    onValueChange = { vm.setRingVolume(it.roundToInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent,
                        inactiveTrackColor = c.track
                    )
                )
                Text(
                    "${st.settings.ringVolume}%",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.width(42.dp),
                    textAlign = TextAlign.End
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("外观")
        Spacer(Modifier.height(10.dp))
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("主题模式", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "默认跟随系统，与手机（含小米澎湃OS / MIUI）的深色模式自动同步",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(st.settings.themeMode.label, color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            ThemeModeSelector(st.settings.themeMode, vm::setThemeMode)
            Spacer(Modifier.height(10.dp))
            Text(
                "顶部右上角的日/月按钮可一键切换白天与黑夜，并记住你的选择。",
                color = c.textSecondary,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = c.cardBorder)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("玻璃背景图", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (st.customBg) "当前使用你选择的照片，仅保存在本机；所有面板与按钮保持玻璃质感"
                        else "默认是院子蓝花楹；也可以选一张自己的照片，玻璃界面自动适配",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                TagChip(if (st.customBg) "自定义" else "默认", c.accent)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton(
                    "选择背景图",
                    onClick = { bgPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.weight(1f)
                )
                GhostButton(
                    "恢复默认",
                    onClick = vm::resetBackground,
                    modifier = Modifier.weight(1f),
                    enabled = st.customBg
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("数据")
        Spacer(Modifier.height(10.dp))
        AppCard(Modifier.fillMaxWidth()) {
            CsvActions(vm)
            Spacer(Modifier.height(14.dp))
            Text("数据文件位置", color = c.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                ctx.getDatabasePath("timetracker.db").absolutePath,
                color = c.text,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("完全离线：不联网、不上传，所有数据仅保存在本机。", color = c.textSecondary, fontSize = 12.sp)
        }

        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                "时间追踪 v1.2.0 · 只有确认过的时间才计入统计",
                color = c.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .glassInset(c, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
    }

    editing?.let { e ->
        NumberEditDialog(
            title = e.title,
            initial = e.initial,
            min = e.min,
            max = e.max,
            unit = e.unit,
            onDismiss = { editing = null }
        ) { v ->
            e.onConfirm(v)
            editing = null
        }
    }
}

@Composable
private fun SettingRow(title: String, desc: String, value: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(desc, color = c.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(value, color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ThemeModeSelector(mode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val c = LocalAppColors.current
    val inner = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .glassInset(c, RoundedCornerShape(18.dp))
            .padding(4.dp)
    ) {
        ThemeMode.entries.forEach { m ->
            val sel = m == mode
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(inner)
                    .then(
                        if (sel) Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        if (c.dark) Color(0xFF2E7FE6).copy(alpha = 0.80f) else Color(0xFF1565D8).copy(alpha = 0.92f),
                                        if (c.dark) Color(0xFF3B4FC4).copy(alpha = 0.60f) else Color(0xFF0F4FBF).copy(alpha = 0.84f)
                                    )
                                ),
                                inner
                            )
                            .border(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.28f))
                                ),
                                inner
                            )
                        else Modifier
                    )
                    .clickable { onSelect(m) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    m.label,
                    color = if (sel) c.onAccent else c.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun NumberEditDialog(
    title: String,
    initial: Int,
    min: Int,
    max: Int,
    unit: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val c = LocalAppColors.current
    var text by remember { mutableStateOf(initial.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(c.scrim).padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .glass(c, RoundedCornerShape(28.dp), strong = true)
                    .padding(22.dp)
            ) {
                Text(title, color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { t ->
                        text = t.filter { it.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text("范围 $min ~ $max（$unit）") },
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = appFieldColors()
                )
                if (error != null) {
                    Text(
                        error!!,
                        color = c.danger,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GhostButton("取消", onDismiss, Modifier.weight(1f))
                    PrimaryButton(
                        "确定",
                        onClick = {
                            val v = text.toIntOrNull()
                            if (v == null || v < min || v > max) error = "请输入 $min ~ $max 之间的整数"
                            else onConfirm(v)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}