package com.timetracker.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timetracker.app.core.Stats
import com.timetracker.app.core.TimeFmt
import com.timetracker.app.ui.AppViewModel
import com.timetracker.app.ui.components.*
import com.timetracker.app.ui.theme.LocalAppColors
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun StatsPage(
    vm: AppViewModel,
    st: AppViewModel.UiState,
    dark: Boolean,
    onToggleTheme: () -> Unit
) {
    val c = LocalAppColors.current
    val zone = remember { ZoneId.systemDefault() }
    // nowMs 每 150ms 变化，按分钟取整避免无谓重算
    val minuteKey = st.nowMs / 60000
    val summary = remember(st.records, minuteKey) { Stats.summary(st.records, st.nowMs, zone) }
    val projectStats = remember(st.projects, st.records, minuteKey) {
        Stats.projectStats(st.projects, st.records, st.nowMs, zone)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("总统计", color = c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ThemeToggleButton(dark = dark, onClick = onToggleTheme)
        }
        Spacer(Modifier.height(4.dp))
        Text("只统计已确认的时长；未确认记录单独展示、不混入", color = c.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("今日", TimeFmt.human(summary.todaySec), c.text, Modifier.weight(1f))
            StatCard("本周", TimeFmt.human(summary.weekSec), c.text, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("本月", TimeFmt.human(summary.monthSec), c.text, Modifier.weight(1f))
            StatCard("累计", TimeFmt.human(summary.totalSec), c.accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        AppCard(
            Modifier.fillMaxWidth(),
            highlight = if (summary.unconfirmedCount > 0) c.danger.copy(alpha = 0.7f) else null
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("未确认", color = c.textSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${summary.unconfirmedCount} 条",
                        color = if (summary.unconfirmedCount > 0) c.danger else c.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "时长 ${TimeFmt.human(summary.unconfirmedSec)}（不计入统计）",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
                if (summary.unconfirmedCount > 0) {
                    Text(
                        "去确认",
                        color = c.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { vm.selectTab(1) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("按项目")
        Spacer(Modifier.height(10.dp))
        AppCard(Modifier.fillMaxWidth()) {
            if (projectStats.isEmpty()) {
                Text("暂无项目", color = c.textSecondary, fontSize = 14.sp)
            } else {
                projectStats.forEachIndexed { i, ps ->
                    if (i > 0) {
                        HorizontalDivider(color = c.cardBorder, modifier = Modifier.padding(vertical = 12.dp))
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(ps.project.color, 10.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                ps.project.name,
                                color = c.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                TimeFmt.human(ps.totalSec),
                                color = c.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { ps.share.toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = Color(ps.project.color),
                            trackColor = c.track,
                            drawStopIndicator = {}
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val pct = (ps.share * 1000).roundToInt() / 10.0
                            Text(
                                "占比 $pct% · 今日 ${TimeFmt.human(ps.todaySec)} · 本周 ${TimeFmt.human(ps.weekSec)}",
                                color = c.textSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (ps.unconfirmedCount > 0) {
                                Text("未确认 ${ps.unconfirmedCount} 条", color = c.danger, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("数据")
        Spacer(Modifier.height(10.dp))
        AppCard(Modifier.fillMaxWidth()) {
            Text(
                "导出会把全部计时记录保存为 CSV 到系统「下载」目录；导入使用相同格式并合并去重，不覆盖现有数据。",
                color = c.textSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(12.dp))
            CsvActions(vm)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StatCard(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    AppCard(modifier, padding = 14.dp) {
        Text(title, color = c.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = valueColor, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}