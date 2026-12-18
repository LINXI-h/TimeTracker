package com.timetracker.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.timetracker.app.R
import com.timetracker.app.core.Mode
import com.timetracker.app.core.Project
import com.timetracker.app.data.BackgroundStore
import com.timetracker.app.ui.AppViewModel
import com.timetracker.app.ui.theme.AppColors
import com.timetracker.app.ui.theme.LocalAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ---------------- 玻璃态基础 ----------------

/**
 * 细颗粒抖动噪点（128×128 随机灰度像素，平铺）。
 * 8-bit 屏幕渲染大范围低对比渐变时会出现一圈圈色阶，叠加极低透明度的像素级噪点可以把色阶打散成不可见的颗粒。
 */
private const val GRAIN_TILE = 128

private val grainPixels: IntArray by lazy {
    val rnd = java.util.Random(20261218L)
    IntArray(GRAIN_TILE * GRAIN_TILE) {
        val v = rnd.nextInt(256)
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
}

private val grainImage: ImageBitmap by lazy {
    Bitmap.createBitmap(grainPixels, GRAIN_TILE, GRAIN_TILE, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private val grainBrush: ShaderBrush by lazy {
    ShaderBrush(ImageShader(grainImage, TileMode.Repeated, TileMode.Repeated))
}

/** 玻璃面板：柔和阴影 + 半透明渐变填充 + 顶部高光 + 颗粒抖动 + 高光描边 */
fun Modifier.glass(
    c: AppColors,
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false
): Modifier {
    val fill = if (strong) listOf(c.glassStrongTop, c.glassStrongBottom)
    else listOf(c.glassTop, c.glassBottom)
    val border = listOf(c.glassBorderTop, c.glassBorderBottom)
    return this
        .shadow(
            elevation = if (c.dark) 10.dp else 8.dp,
            shape = shape,
            clip = false,
            ambientColor = c.shadow,
            spotColor = c.shadow
        )
        .clip(shape)
        .background(Brush.verticalGradient(fill), shape)
        .drawWithCache {
            val sheenEnd = size.height * 0.52f
            onDrawBehind {
                // 顶部柔光：模拟玻璃表面的斜向反光
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (c.dark) 0.11f else 0.24f),
                        0.55f to Color.Transparent,
                        1f to Color.Transparent,
                        startY = 0f,
                        endY = sheenEnd
                    )
                )
                // 抖动噪点覆盖在玻璃填充之上、文字内容之下，打散渐变色带并强化磨砂感
                drawRect(brush = grainBrush, alpha = if (c.dark) 0.026f else 0.020f)
            }
        }
        .border(BorderStroke(1.2.dp, Brush.verticalGradient(border)), shape)
}

/** 玻璃内嵌小块：卡片内的小统计、标签、胶囊按钮等，比主卡片更轻的一层半透明玻璃 */
fun Modifier.glassInset(
    c: AppColors,
    shape: Shape = RoundedCornerShape(12.dp),
    tint: Color? = null
): Modifier {
    val top = tint?.copy(alpha = if (c.dark) 0.22f else 0.16f)
        ?: Color.White.copy(alpha = if (c.dark) 0.10f else 0.42f)
    val bottom = tint?.copy(alpha = if (c.dark) 0.10f else 0.07f)
        ?: Color.White.copy(alpha = if (c.dark) 0.04f else 0.18f)
    val borderTop = tint?.copy(alpha = if (c.dark) 0.58f else 0.50f)
        ?: Color.White.copy(alpha = if (c.dark) 0.32f else 0.85f)
    val borderBottom = tint?.copy(alpha = 0.18f)
        ?: Color.White.copy(alpha = if (c.dark) 0.10f else 0.35f)
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)), shape)
        .drawWithCache {
            onDrawBehind {
                drawRect(brush = grainBrush, alpha = if (c.dark) 0.022f else 0.016f)
            }
        }
        .border(BorderStroke(0.9.dp, Brush.verticalGradient(listOf(borderTop, borderBottom))), shape)
}

/** 全屏背景：用户照片（或内置院子蓝花楹）铺满裁切 + 顶部/底部柔和压暗 + 轻微颗粒 */
@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    customBg: Boolean = false,
    bgRev: Int = 0
) {
    val c = LocalAppColors.current
    val ctx = LocalContext.current.applicationContext
    val defaultImg = ImageBitmap.imageResource(R.drawable.bg_framed_tree)
    var customImg by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(customBg, bgRev) {
        customImg = if (customBg) {
            withContext(Dispatchers.IO) { BackgroundStore.loadCustomBitmap(ctx)?.asImageBitmap() }
        } else null
    }
    val img = if (customBg && customImg != null) customImg!! else defaultImg
    Canvas(modifier) {
        val iw = img.width.toFloat()
        val ih = img.height.toFloat()
        val scale = maxOf(size.width / iw, size.height / ih)
        val dw = (iw * scale).roundToInt().coerceAtLeast(1)
        val dh = (ih * scale).roundToInt().coerceAtLeast(1)
        drawImage(
            image = img,
            dstOffset = IntOffset(
                ((size.width - dw) / 2f).roundToInt(),
                ((size.height - dh) / 2f).roundToInt()
            ),
            dstSize = IntSize(dw, dh),
            filterQuality = FilterQuality.High
        )
        // 照片上的柔和遮罩：保证白色/深色玻璃以及文字在不同明暗区域都清晰
        drawRect(
            brush = Brush.verticalGradient(
                colors = c.bgGradient,
                startY = 0f,
                endY = size.height
            )
        )
        drawRect(brush = grainBrush, alpha = if (c.dark) 0.016f else 0.010f)
    }
}

/** 顶部日夜快捷切换按钮（显示当前模式，点按切到另一种） */
@Composable
fun ThemeToggleButton(dark: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val shape = CircleShape
    Box(
        modifier
            .size(42.dp)
            .glass(c, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (dark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
            contentDescription = if (dark) "当前黑夜模式，点击切换到白天模式" else "当前白天模式，点击切换到黑夜模式",
            tint = if (dark) c.accent else c.warning,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ---------------- 基础容器 ----------------

@Composable
fun appFieldColors(): TextFieldColors {
    val c = LocalAppColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.glassBorderTop.copy(alpha = 0.55f),
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.accent,
        focusedContainerColor = c.glassTop,
        unfocusedContainerColor = c.glassTop,
        errorBorderColor = c.danger,
        errorLabelColor = c.danger,
        errorTextColor = c.text
    )
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    highlight: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .glass(c, shape)
            .then(
                if (highlight != null) Modifier.border(1.5.dp, highlight, shape)
                else Modifier
            )
            .padding(padding),
        content = content
    )
}

@Composable
fun ColorDot(color: Long, size: Dp = 10.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(color))
    )
}

@Composable
fun TagChip(text: String, color: Color, background: Color = color.copy(alpha = 0.16f)) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(background, background.copy(alpha = background.alpha * 0.55f))
                ),
                shape
            )
            .border(0.8.dp, color.copy(alpha = 0.34f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** 页面标题：独立的小玻璃牌，保证标题压在任何背景照片上都清晰 */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Box(
        modifier
            .glass(c, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

/** 小号胶囊玻璃按钮（如「去确认」） */
@Composable
fun GlassChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    enabled: Boolean = true
) {
    val c = LocalAppColors.current
    val col = if (enabled) (color ?: c.accent) else c.textSecondary
    Box(
        modifier
            .glassInset(c, RoundedCornerShape(12.dp), tint = if (enabled) col else null)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = col, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Text(
        text,
        color = c.text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .glassInset(c, RoundedCornerShape(12.dp), tint = c.accent)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// ---------------- 按钮 ----------------

/** 玻璃胶囊按钮底座：半透明渐变 + 顶部反光 + 颗粒 + 高光描边 */
@Composable
private fun GlassButtonBase(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    top: Color,
    bottom: Color,
    borderTop: Color,
    borderBottom: Color,
    textColor: Color
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .height(50.dp)
            .shadow(
                elevation = if (enabled) 5.dp else 0.dp,
                shape = shape,
                clip = false,
                ambientColor = c.shadow,
                spotColor = c.shadow
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)), shape)
            .drawWithCache {
                val sheenEnd = size.height * 0.58f
                onDrawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = if (c.dark) 0.18f else 0.30f),
                            0.55f to Color.Transparent,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = sheenEnd
                        )
                    )
                    drawRect(brush = grainBrush, alpha = if (c.dark) 0.024f else 0.018f)
                }
            }
            .border(1.dp, Brush.verticalGradient(listOf(borderTop, borderBottom)), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = LocalAppColors.current
    // 主按钮也是半透明玻璃：用较深的晴空蓝托住白字，同时还能透出一点背景照片
    val top = if (c.dark) Color(0xFF2E7FE6).copy(alpha = 0.80f) else Color(0xFF1565D8).copy(alpha = 0.92f)
    val bottom = if (c.dark) Color(0xFF3B4FC4).copy(alpha = 0.60f) else Color(0xFF0F4FBF).copy(alpha = 0.84f)
    GlassButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        top = if (enabled) top else c.glassTop.copy(alpha = 0.50f),
        bottom = if (enabled) bottom else c.glassBottom.copy(alpha = 0.40f),
        borderTop = Color.White.copy(alpha = if (enabled) 0.80f else 0.22f),
        borderBottom = Color.White.copy(alpha = if (enabled) 0.28f else 0.08f),
        textColor = if (enabled) c.onAccent else c.textSecondary
    )
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = LocalAppColors.current
    GlassButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        top = if (enabled) c.glassTop else c.glassTop.copy(alpha = c.glassTop.alpha * 0.45f),
        bottom = if (enabled) c.glassBottom else c.glassBottom.copy(alpha = c.glassBottom.alpha * 0.45f),
        borderTop = c.glassBorderTop.copy(alpha = if (enabled) 1f else 0.45f),
        borderBottom = c.glassBorderBottom.copy(alpha = if (enabled) 1f else 0.45f),
        textColor = if (enabled) c.text else c.textSecondary
    )
}

@Composable
fun DangerGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = LocalAppColors.current
    GlassButtonBase(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        top = c.danger.copy(alpha = if (c.dark) 0.34f else 0.26f),
        bottom = c.danger.copy(alpha = if (c.dark) 0.16f else 0.10f),
        borderTop = c.danger.copy(alpha = 0.78f),
        borderBottom = Color.White.copy(alpha = 0.22f),
        textColor = if (enabled) c.danger else c.textSecondary
    )
}

// ---------------- 项目选择 / 模式选择 ----------------

@Composable
fun ProjectSelector(
    projects: List<Project>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    val c = LocalAppColors.current
    val selected = projects.firstOrNull { it.id == selectedId }
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .glass(c, RoundedCornerShape(18.dp))
                .clickable(enabled = projects.isNotEmpty()) { expanded = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected != null) {
                ColorDot(selected.color, 12.dp)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("项目", color = c.textSecondary, fontSize = 11.sp)
                Text(
                    selected?.name ?: if (projects.isEmpty()) "还没有项目，请先到「项目」页新建" else "请选择项目",
                    color = if (selected != null) c.text else c.textSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Icon(Icons.Outlined.KeyboardArrowDown, null, tint = c.textSecondary)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = c.menuBg,
            shape = RoundedCornerShape(18.dp)
        ) {
            projects.forEach { p ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(p.color, 10.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(p.name, color = c.text, fontSize = 15.sp)
                        }
                    },
                    onClick = {
                        onSelect(p.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun ModeSelector(mode: Mode, onSelect: (Mode) -> Unit, enabled: Boolean = true) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .glass(c, RoundedCornerShape(18.dp))
            .padding(4.dp)
    ) {
        Mode.entries.forEach { m ->
            val sel = m == mode
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(shape)
                    .then(
                        if (sel) Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        c.accent.copy(alpha = if (c.dark) 0.34f else 0.22f),
                                        c.accent2.copy(alpha = if (c.dark) 0.18f else 0.12f)
                                    )
                                ),
                                shape
                            )
                            .border(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = if (c.dark) 0.55f else 0.90f), c.accent.copy(alpha = 0.45f))
                                ),
                                shape
                            )
                        else Modifier
                    )
                    .clickable(enabled = enabled) { onSelect(m) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    m.label,
                    color = if (sel) c.accent else c.textSecondary,
                    fontSize = 15.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun CountdownInputs(h: Int, m: Int, s: Int, onChange: (Int, Int, Int) -> Unit) {
    val c = LocalAppColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple("时", h, 0..99) to { v: Int -> onChange(v, m, s) },
            Triple("分", m, 0..599) to { v: Int -> onChange(h, v, s) },
            Triple("秒", s, 0..59) to { v: Int -> onChange(h, m, v) }
        ).forEach { (info, upd) ->
            val (label, value, range) = info
            OutlinedTextField(
                value = value.toString(),
                onValueChange = { txt ->
                    val digits = txt.filter { it.isDigit() }.take(3)
                    if (digits.isEmpty()) upd(0)
                    else digits.toIntOrNull()?.let { upd(it.coerceIn(range.first, range.last)) }
                },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.glassBorderTop.copy(alpha = 0.55f),
                    focusedTextColor = c.text,
                    unfocusedTextColor = c.text,
                    focusedLabelColor = c.accent,
                    unfocusedLabelColor = c.textSecondary,
                    cursorColor = c.accent,
                    focusedContainerColor = c.glassTop,
                    unfocusedContainerColor = c.glassTop
                )
            )
        }
    }
}

// ---------------- 环形进度 ----------------

@Composable
fun TimerRing(
    progress: Float,
    size: Dp,
    centerText: String,
    subText: String,
    accent: Color? = null
) {
    val c = LocalAppColors.current
    val p = progress.coerceIn(0f, 1f)
    val arcColor = accent ?: c.accent
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            // 内部磨砂玻璃圆盘：渐变底 + 顶部柔光 + 轻颗粒 + 高光玻璃圈
            val discR = (this.size.minDimension / 2f - stroke * 2.1f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(c.ringFillTop, c.ringFillBottom),
                    startY = cy - discR,
                    endY = cy + discR
                ),
                radius = discR,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = if (c.dark) 0.16f else 0.30f), Color.Transparent),
                    center = Offset(cx, cy - discR * 0.30f),
                    radius = discR * 1.15f
                ),
                radius = discR,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = grainBrush,
                alpha = if (c.dark) 0.026f else 0.018f,
                radius = discR,
                center = Offset(cx, cy)
            )
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (c.dark) 0.72f else 0.95f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = if (c.dark) 0.28f else 0.35f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = if (c.dark) 0.72f else 0.95f)
                    ),
                    center = Offset(cx, cy)
                ),
                radius = discR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawArc(
                color = c.track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (p > 0f) {
                // 柔和光晕 + 主进度弧
                val glowStroke = stroke * 1.7f
                val glowInset = glowStroke / 2f
                drawArc(
                    color = arcColor.copy(alpha = 0.24f),
                    startAngle = -90f,
                    sweepAngle = 360f * p,
                    useCenter = false,
                    topLeft = Offset(glowInset, glowInset),
                    size = Size(this.size.width - glowStroke, this.size.height - glowStroke),
                    style = Stroke(width = glowStroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * p,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerText,
                color = c.text,
                fontSize = if (centerText.length > 5) 38.sp else 46.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(subText, color = c.textSecondary, fontSize = 13.sp)
        }
    }
}

// ---------------- 悬浮导航 ----------------

private data class NavItem(val icon: ImageVector, val label: String)

@Composable
fun FloatingNav(
    tab: Int,
    pendingCount: Int,
    landscape: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalAppColors.current
    val items = listOf(
        NavItem(Icons.Outlined.Timer, "计时"),
        NavItem(Icons.Outlined.Folder, "项目"),
        NavItem(Icons.Outlined.BarChart, "统计"),
        NavItem(Icons.Outlined.Settings, "设置")
    )
    val shape = RoundedCornerShape(percent = 50)
    Box(modifier.glass(c, shape, strong = true)) {
        if (landscape) {
            Column(
                Modifier.padding(horizontal = 7.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEachIndexed { i, item ->
                    NavButton(
                        item = item, selected = tab == i, landscape = true,
                        badge = if (i == 1) pendingCount else 0,
                        onClick = { onSelect(i) },
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
        } else {
            Row(
                Modifier.height(66.dp).padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { i, item ->
                    NavButton(
                        item = item, selected = tab == i, landscape = false,
                        badge = if (i == 1) pendingCount else 0,
                        onClick = { onSelect(i) },
                        modifier = Modifier.weight(1f).height(52.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavButton(
    item: NavItem,
    selected: Boolean,
    landscape: Boolean,
    badge: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalAppColors.current
    val tint = if (selected) (if (c.dark) Color(0xFFF6FAFF) else c.accent) else c.textSecondary
    // 选中项：独立悬浮的椭圆玻璃高亮（胶囊内再浮起一层带光晕的椭圆）
    val pill = RoundedCornerShape(percent = 50)
    Box(
        modifier
            .then(
                // 选中项外缘的柔和光晕：不用系统 shadow()，避免半透明填充下透出矩形阴影层导致色块错位
                if (selected) Modifier.drawBehind {
                    val r0 = size.minDimension / 2f
                    val outer = r0 + 6.dp.toPx()
                    val edge = r0 / outer
                    scale(scaleX = size.width / size.height, scaleY = 1f, pivot = center) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    (edge * 0.88f) to Color.Transparent,
                                    (edge * 0.98f) to c.accent.copy(alpha = 0.24f),
                                    1f to Color.Transparent
                                ),
                                center = center,
                                radius = outer
                            ),
                            radius = outer,
                            center = center
                        )
                    }
                } else Modifier
            )
            .clip(pill)
            .then(
                if (selected) Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                c.accent.copy(alpha = if (c.dark) 0.44f else 0.40f),
                                c.accent2.copy(alpha = if (c.dark) 0.26f else 0.24f)
                            )
                        ),
                        pill
                    )
                    .border(
                        1.1.dp,
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (c.dark) 0.72f else 0.95f),
                                c.accent.copy(alpha = if (c.dark) 0.50f else 0.45f)
                            )
                        ),
                        pill
                    )
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(22.dp))
                if (badge > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 9.dp, y = (-7).dp)
                            .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                            .clip(CircleShape)
                            .background(c.danger)
                            .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (badge > 99) "99+" else badge.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                item.label,
                color = tint,
                fontSize = if (landscape) 10.sp else 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

// ---------------- 弹窗 ----------------

@Composable
private fun ModalDialogFrame(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(c.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .glass(c, RoundedCornerShape(28.dp), strong = true)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )
        }
    }
}

@Composable
fun ConfirmIntervalDialog(
    projectName: String,
    intervalMin: Int,
    remainingSec: Int,
    timeoutSec: Int,
    onContinue: () -> Unit,
    onStop: () -> Unit
) {
    val c = LocalAppColors.current
    ModalDialogFrame {
        Text("该确认了", color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "「$projectName」本段已计时 $intervalMin 分钟，是否继续计时？",
            color = c.text,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp
        )
        Spacer(Modifier.height(18.dp))
        val frac = (remainingSec.toFloat() / timeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = if (frac < 0.3f) c.danger else c.accent,
            trackColor = c.track,
            drawStopIndicator = {}
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "剩余 $remainingSec 秒，超时将自动停止并记为未确认",
            color = c.textSecondary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton("继续计时", onContinue, Modifier.weight(1f))
            DangerGhostButton("停止计时", onStop, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "继续：本段计入并开始下一段 · 停止：本段标为未确认",
            color = c.textSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun CountdownStopDialog(
    projectName: String,
    elapsedText: String,
    remainingSec: Int,
    timeoutSec: Int,
    onInclude: () -> Unit,
    onExclude: () -> Unit
) {
    val c = LocalAppColors.current
    ModalDialogFrame {
        Text("倒计时已停止", color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "「$projectName」已计时 $elapsedText，是否计入统计？",
            color = c.text,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp
        )
        Spacer(Modifier.height(18.dp))
        val frac = (remainingSec.toFloat() / timeoutSec.coerceAtLeast(1)).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = if (frac < 0.3f) c.danger else c.accent,
            trackColor = c.track,
            drawStopIndicator = {}
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "剩余 $remainingSec 秒，超时未选择将按未确认保存",
            color = c.textSecondary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton("计入统计", onInclude, Modifier.weight(1f))
            GhostButton("不计入", onExclude, Modifier.weight(1f))
        }
    }
}

@Composable
fun CountdownDoneDialog(
    projectName: String,
    doneText: String,
    onDismiss: () -> Unit
) {
    val c = LocalAppColors.current
    ModalDialogFrame {
        Text("倒计时完成", color = c.success, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "「$projectName」倒计时结束，已计入统计。",
            color = c.text,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp
        )
        Spacer(Modifier.height(8.dp))
        Text("本次计时 $doneText", color = c.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        PrimaryButton("好的", onDismiss, Modifier.fillMaxWidth())
    }
}

// ---------------- 响铃 ----------------

@Composable
fun RingPlayer(active: Boolean, volume: Int) {
    LaunchedEffect(active, volume) {
        if (!active) return@LaunchedEffect
        val v = (20 + volume.coerceIn(0, 100) * 0.8f).toInt().coerceIn(1, 100)
        val tg = try {
            ToneGenerator(AudioManager.STREAM_ALARM, v)
        } catch (_: Exception) {
            return@LaunchedEffect
        }
        try {
            while (isActive) {
                try {
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 700)
                } catch (_: Exception) {
                }
                delay(1400)
            }
        } finally {
            try {
                tg.release()
            } catch (_: Exception) {
            }
        }
    }
}

// ---------------- 顶部提示条 ----------------

@Composable
fun BannerHost(message: String?, onExpire: (String) -> Unit) {
    if (message == null) return
    val c = LocalAppColors.current
    LaunchedEffect(message) {
        delay(3500)
        onExpire(message)
    }
    Box(Modifier.fillMaxSize().padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .padding(horizontal = 24.dp)
                .glass(c, RoundedCornerShape(18.dp), strong = true)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(message, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

// ---------------- CSV 操作按钮 ----------------

@Composable
fun CsvActions(vm: AppViewModel) {
    val ctx = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importCsv(uri)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.exportCsv() else vm.toast("未授予存储权限，无法导出到下载目录")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryButton(
            "导出 CSV",
            onClick = {
                val needLegacyPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                if (needLegacyPerm) permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else vm.exportCsv()
            },
            modifier = Modifier.weight(1f)
        )
        GhostButton(
            "导入 CSV",
            onClick = { importLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.weight(1f)
        )
    }
}