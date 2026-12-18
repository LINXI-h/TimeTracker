package com.timetracker.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timetracker.app.core.PRESET_COLORS
import com.timetracker.app.core.Project
import com.timetracker.app.core.RecordStatus
import com.timetracker.app.core.Stats
import com.timetracker.app.core.TimeFmt
import com.timetracker.app.core.TimeRecord
import com.timetracker.app.ui.AppViewModel
import com.timetracker.app.ui.components.*
import com.timetracker.app.ui.theme.LocalAppColors
import java.time.ZoneId

@Composable
fun ProjectsPage(
    vm: AppViewModel,
    st: AppViewModel.UiState,
    dark: Boolean,
    onToggleTheme: () -> Unit
) {
    val c = LocalAppColors.current
    val pending = remember(st.records) {
        st.records.filter { it.status == RecordStatus.UNCONFIRMED }.sortedByDescending { it.startMs }
    }
    val recent = remember(st.records) { st.records.sortedByDescending { it.startMs }.take(30) }
    val stats = remember(st.projects, st.records, st.nowMs / 60000) {
        Stats.projectStats(st.projects, st.records, st.nowMs, ZoneId.systemDefault())
    }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Project?>(null) }
    var deleting by remember { mutableStateOf<Project?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PageTitle("项目")
                Spacer(Modifier.weight(1f))
                ThemeToggleButton(dark = dark, onClick = onToggleTheme)
                Spacer(Modifier.width(8.dp))
                PrimaryButton("新增项目", { showAdd = true })
            }
        }
        if (pending.isNotEmpty()) {
            item(key = "pending") {
                PendingSection(
                    pending = pending,
                    onConfirm = vm::confirmPending,
                    onDiscard = vm::discardPending,
                    onConfirmAll = vm::confirmAllPending,
                    onDiscardAll = vm::discardAllPending
                )
            }
        }
        item(key = "section-projects") { SectionTitle("全部项目") }
        if (stats.isEmpty()) {
            item(key = "projects-empty") {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("还没有项目，点右上角「新增项目」开始记录时间。", color = c.textSecondary, fontSize = 14.sp)
                }
            }
        }
        // 注意：项目的 id 与记录的 id 各自从 1 开始，可能重号；
        // LazyColumn 全部 item 的 key 共用一个命名空间，必须加前缀区分，否则滚动时会因重复 key 闪退。
        items(stats, key = { "project-${it.project.id}" }) { ps ->
            ProjectCard(
                ps = ps,
                onTimer = { vm.selectProject(ps.project.id); vm.selectTab(0) },
                onEdit = { editing = ps.project },
                onDelete = { deleting = ps.project }
            )
        }
        item(key = "section-recent") { SectionTitle("最近记录") }
        if (recent.isEmpty()) {
            item(key = "recent-empty") {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("还没有计时记录。", color = c.textSecondary, fontSize = 14.sp)
                }
            }
        }
        items(recent, key = { "record-${it.id}" }) { r -> RecordRow(r) }
        item(key = "footer") { Spacer(Modifier.height(8.dp)) }
    }

    if (showAdd) {
        ProjectEditDialog(
            title = "新增项目",
            initial = null,
            existingNames = st.projects.map { it.name }.toSet(),
            onDismiss = { showAdd = false }
        ) { name, note, color ->
            vm.addProject(name, note, color)
            showAdd = false
        }
    }
    editing?.let { p ->
        ProjectEditDialog(
            title = "编辑项目",
            initial = p,
            existingNames = st.projects.map { it.name }.toSet() - p.name,
            onDismiss = { editing = null }
        ) { name, note, color ->
            vm.updateProject(p.id, name, note, color)
            editing = null
        }
    }
    deleting?.let { p ->
        DeleteProjectDialog(
            project = p,
            onDismiss = { deleting = null }
        ) { keep ->
            vm.deleteProject(p.id, keep)
            deleting = null
        }
    }
}

@Composable
private fun PendingSection(
    pending: List<TimeRecord>,
    onConfirm: (TimeRecord) -> Unit,
    onDiscard: (TimeRecord) -> Unit,
    onConfirmAll: () -> Unit,
    onDiscardAll: () -> Unit
) {
    val c = LocalAppColors.current
    AppCard(Modifier.fillMaxWidth(), highlight = c.danger.copy(alpha = 0.7f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("待确认", color = c.danger, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            TagChip("${pending.size} 条", c.danger)
        }
        Spacer(Modifier.height(4.dp))
        Text("标红记录未计入统计，确认后才会计入总时长", color = c.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("全部计入", onConfirmAll, Modifier.weight(1f))
            DangerGhostButton("全部丢弃", onDiscardAll, Modifier.weight(1f))
        }
        pending.forEach { r ->
            HorizontalDivider(color = c.danger.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        r.projectName,
                        color = c.danger,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    TagChip(r.mode.label, c.accent)
                    Spacer(Modifier.width(6.dp))
                    TagChip(r.status.label, c.danger)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${TimeFmt.shortDateTime(r.startMs)} ~ ${TimeFmt.timeOnly(r.endMs)} · ${TimeFmt.human(r.effectiveSec)} · ${r.source}",
                    color = c.danger,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("计入统计", { onConfirm(r) }, Modifier.weight(1f))
                    DangerGhostButton("丢弃", { onDiscard(r) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    ps: Stats.ProjectStat,
    onTimer: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val c = LocalAppColors.current
    val p = ps.project
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColorDot(p.color, 12.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (p.note.isNotBlank()) Text(p.note, color = c.textSecondary, fontSize = 12.sp)
            }
            if (ps.unconfirmedCount > 0) TagChip("未确认 ${ps.unconfirmedCount}", c.danger)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("今日", TimeFmt.human(ps.todaySec), Modifier.weight(1f))
            MiniStat("本周", TimeFmt.human(ps.weekSec), Modifier.weight(1f))
            MiniStat("累计", TimeFmt.human(ps.totalSec), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("去计时", onTimer, Modifier.weight(1f))
            GhostButton("编辑", onEdit, Modifier.weight(1f))
            DangerGhostButton("删除", onDelete, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Column(
        modifier
            .glassInset(c, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, color = c.textSecondary, fontSize = 11.sp)
        Text(value, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun RecordRow(r: TimeRecord) {
    val c = LocalAppColors.current
    val confirmed = r.status == RecordStatus.CONFIRMED
    AppCard(
        Modifier.fillMaxWidth(),
        padding = 12.dp,
        highlight = if (confirmed) null else c.danger.copy(alpha = 0.85f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        r.projectName,
                        color = if (confirmed) c.text else c.danger,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(r.mode.label, color = c.textSecondary, fontSize = 11.sp)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "${TimeFmt.shortDateTime(r.startMs)} ~ ${TimeFmt.timeOnly(r.endMs)}",
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    TimeFmt.human(r.effectiveSec),
                    color = if (confirmed) c.text else c.danger,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                TagChip(r.status.label, if (confirmed) c.success else c.danger)
            }
        }
    }
}

@Composable
private fun ProjectEditDialog(
    title: String,
    initial: Project?,
    existingNames: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long) -> Unit
) {
    val c = LocalAppColors.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var color by remember { mutableStateOf(initial?.color ?: PRESET_COLORS[0]) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(c.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .glass(c, RoundedCornerShape(28.dp), strong = true)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(22.dp)
            ) {
                Text(title, color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("名称") },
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
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = appFieldColors()
                )
                Spacer(Modifier.height(14.dp))
                Text("颜色", color = c.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PRESET_COLORS.forEach { col ->
                        val selected = col == color
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .then(
                                    if (selected) Modifier.border(
                                        3.dp,
                                        if (c.dark) Color.White else c.text,
                                        CircleShape
                                    ) else Modifier
                                )
                                .clickable { color = col },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GhostButton("取消", onDismiss, Modifier.weight(1f))
                    PrimaryButton(
                        "保存",
                        onClick = {
                            val n = name.trim()
                            when {
                                n.isEmpty() -> error = "请输入项目名称"
                                existingNames.contains(n) -> error = "项目名称已存在"
                                else -> onConfirm(n, note, color)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteProjectDialog(
    project: Project,
    onDismiss: () -> Unit,
    onDelete: (Boolean) -> Unit
) {
    val c = LocalAppColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(c.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .glass(c, RoundedCornerShape(28.dp), strong = true)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(22.dp)
            ) {
                Text("删除项目「${project.name}」", color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text("请选择历史记录的处理方式：", color = c.textSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                PrimaryButton("保留历史记录，仅删除项目", { onDelete(true) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                DangerGhostButton("连同历史记录一并删除", { onDelete(false) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                GhostButton("取消", onDismiss, Modifier.fillMaxWidth())
            }
        }
    }
}