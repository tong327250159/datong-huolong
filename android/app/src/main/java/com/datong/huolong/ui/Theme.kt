package com.datong.huolong.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 主题画风：同一套组件按此切换背景与牌桌绘制。 */
enum class BackdropStyle { MOJING, LANTERN, STONE }

/**
 * 0.22.0 主题色板：把原先写死的墨绿金 palette 升级为可切换的三套主题。
 * A 墨玉鎏金（默认） / B 大同灯会 / C 云冈石青。
 */
data class HuolongScheme(
    val key: String,
    val style: BackdropStyle,
    val isLight: Boolean,
    // ---- 大厅 / 面板基础色（沿用旧字段名，减少全局改动） ----
    val BgDeep: Color,
    val BgMid: Color,
    val Felt: Color,
    val FeltLight: Color,
    val Panel: Color,
    val PanelSoft: Color,
    val PanelBorder: Color,
    val Gold: Color,
    val GoldBright: Color,
    val GoldDeep: Color,
    val Cream: Color,
    val Ink: Color,
    val Muted: Color,
    val Red: Color,
    val RedDeep: Color,
    val Line: Color,
    // ---- 弹窗 / 深层背景 ----
    val Dialog: Color,
    val PanelDeep: Color,
    // ---- 全局背景（大厅 / 等待房 / 连接页） ----
    val BackdropColors: List<Color>,
    val BackdropGlow: Color,
    val BackdropEdge: Color,
    val BackdropLine: Color,
    val OnBackdrop: Color,
    val OnBackdropMuted: Color,
    val OnBackdropAccent: Color,
    // ---- 主按钮（金 / 石青） ----
    val Primary: Color,
    val PrimaryBright: Color,
    val PrimaryDeep: Color,
    val OnPrimary: Color,
    // ---- 牌桌背景 ----
    val TableCenter: Color,
    val TableMid: Color,
    val TableEdge: Color,
    val TableRing: Color,
    val TablePattern: Color,
    val TableWatermark: Color,
    val TablePanel: Color,
    val TablePanelBorder: Color,
    // ---- 直接落在牌桌背景上的文字 ----
    val OnTable: Color,
    val OnTableMuted: Color,
    val OnTableAccent: Color,
    val OnTableWarn: Color,
    // ---- 牌桌操作按钮 ----
    val Action: Color,
    val ActionBright: Color,
    val ActionDeep: Color,
    val OnAction: Color,
    val ActionRim: Color,
    val Hint: Color,
    val HintBright: Color,
    val HintDeep: Color,
    val OnHint: Color,
    val Warn: Color,
    // ---- 牌面 ----
    val CardPaperTop: Color,
    val CardPaperBottom: Color,
    val CardTrumpTop: Color,
    val CardTrumpBottom: Color,
    val CardSelectedTop: Color,
    val CardSelectedBottom: Color,
    val CardEdge: Color,
    val CardMark: Color,
    val CardBackTop: Color,
    val CardBackBottom: Color,
)

private fun c(hex: Long): Color = Color(hex)

// ---------------------------------------------------------------- 方案 A：墨玉鎏金
val MoJingScheme = HuolongScheme(
    key = "mojing",
    style = BackdropStyle.MOJING,
    isLight = false,
    BgDeep = c(0xFF071A15),
    BgMid = c(0xFF0B231C),
    Felt = c(0xFF0F2E26),
    FeltLight = c(0xFF16473A),
    Panel = c(0xE6102E26),
    PanelSoft = c(0xCC0A231C),
    PanelBorder = c(0x66D8B36A),
    Gold = c(0xFFE6B85C),
    GoldBright = c(0xFFF8DDA0),
    GoldDeep = c(0xFFB1843D),
    Cream = c(0xFFF6EFE0),
    Ink = c(0xFF1B1F1C),
    Muted = c(0xFFA9C2B4),
    Red = c(0xFFB8453B),
    RedDeep = c(0xFF7A1D23),
    Line = c(0x66D8B36A),
    Dialog = c(0xFF0E2F26),
    PanelDeep = c(0xE60B231C),
    BackdropColors = listOf(c(0xFF061712), c(0xFF0A261E), c(0xFF0C2A21), c(0xFF061712)),
    BackdropGlow = c(0x2EE6B85C),
    BackdropEdge = c(0x88000000),
    BackdropLine = c(0x3AD8B36A),
    OnBackdrop = c(0xFFF6EFE0),
    OnBackdropMuted = c(0xFFA9C2B4),
    OnBackdropAccent = c(0xFFF8DDA0),
    Primary = c(0xFFE6B85C),
    PrimaryBright = c(0xFFFFE7AE),
    PrimaryDeep = c(0xFFB47B2A),
    OnPrimary = c(0xFF1B1F1C),
    TableCenter = c(0xFF1A5846),
    TableMid = c(0xFF123B30),
    TableEdge = c(0xFF081E18),
    TableRing = c(0x44E6B85C),
    TablePattern = c(0x0EFFFFFF),
    TableWatermark = c(0x16FFFFFF),
    TablePanel = c(0xB30B231C),
    TablePanelBorder = c(0x66E6B85C),
    OnTable = c(0xFFF6EFE0),
    OnTableMuted = c(0xFFB7CEC0),
    OnTableAccent = c(0xFFF8DDA0),
    OnTableWarn = c(0xFFFFB86B),
    Action = c(0xFFB8453B),
    ActionBright = c(0xFFE26F60),
    ActionDeep = c(0xFF8A2C25),
    OnAction = c(0xFFFFF8EA),
    ActionRim = c(0xFFF5C0B0),
    Hint = c(0xFF2E6F62),
    HintBright = c(0xFF62A796),
    HintDeep = c(0xFF1D4C43),
    OnHint = c(0xFFF6EFE0),
    Warn = c(0xFFFFB86B),
    CardPaperTop = c(0xFFFFFEF9),
    CardPaperBottom = c(0xFFF3E9D3),
    CardTrumpTop = c(0xFFFFFCF2),
    CardTrumpBottom = c(0xFFF2DFB1),
    CardSelectedTop = c(0xFFFFF8E1),
    CardSelectedBottom = c(0xFFF2D68F),
    CardEdge = c(0xFFD9C8A4),
    CardMark = c(0xFF4A3208),
    CardBackTop = c(0xFF14483A),
    CardBackBottom = c(0xFF072019),
)

// ---------------------------------------------------------------- 方案 B：大同灯会
val DengHuiScheme = HuolongScheme(
    key = "denghui",
    style = BackdropStyle.LANTERN,
    isLight = false,
    BgDeep = c(0xFF0A141C),
    BgMid = c(0xFF101C24),
    Felt = c(0xFF142832),
    FeltLight = c(0xFF1D3540),
    Panel = c(0xE61B3038),
    PanelSoft = c(0xCC13252D),
    PanelBorder = c(0x66F2A93B),
    Gold = c(0xFFF2A93B),
    GoldBright = c(0xFFFFD27A),
    GoldDeep = c(0xFFC47A22),
    Cream = c(0xFFFFF3DF),
    Ink = c(0xFF2A1408),
    Muted = c(0xFFC7B9A5),
    Red = c(0xFFC83E33),
    RedDeep = c(0xFF7E211C),
    Line = c(0x66F2A93B),
    Dialog = c(0xFF15252E),
    PanelDeep = c(0xE6111F27),
    BackdropColors = listOf(c(0xFF091219), c(0xFF101C24), c(0xFF16242D), c(0xFF0A1319)),
    BackdropGlow = c(0x3AF2A93B),
    BackdropEdge = c(0x88000000),
    BackdropLine = c(0x44F2A93B),
    OnBackdrop = c(0xFFFFF3DF),
    OnBackdropMuted = c(0xFFC7B9A5),
    OnBackdropAccent = c(0xFFFFD27A),
    Primary = c(0xFFF2A93B),
    PrimaryBright = c(0xFFFFE0A0),
    PrimaryDeep = c(0xFFC97B1F),
    OnPrimary = c(0xFF2A1408),
    TableCenter = c(0xFF263740),
    TableMid = c(0xFF162A33),
    TableEdge = c(0xFF0A151C),
    TableRing = c(0x4DF2A93B),
    TablePattern = c(0x12FFD9A0),
    TableWatermark = c(0x16FFD9A0),
    TablePanel = c(0xB3132028),
    TablePanelBorder = c(0x66F2A93B),
    OnTable = c(0xFFFFF3DF),
    OnTableMuted = c(0xFFD0C4B2),
    OnTableAccent = c(0xFFFFD27A),
    OnTableWarn = c(0xFFFFB86B),
    Action = c(0xFFC83E33),
    ActionBright = c(0xFFE9685A),
    ActionDeep = c(0xFF8E281F),
    OnAction = c(0xFFFFF8EA),
    ActionRim = c(0xFFFFC2A8),
    Hint = c(0xFF1F5A4A),
    HintBright = c(0xFF4C907D),
    HintDeep = c(0xFF123A30),
    OnHint = c(0xFFFFF3DF),
    Warn = c(0xFFFFB86B),
    CardPaperTop = c(0xFFFFFCF4),
    CardPaperBottom = c(0xFFF5E8D0),
    CardTrumpTop = c(0xFFFFF7E4),
    CardTrumpBottom = c(0xFFF4D9A6),
    CardSelectedTop = c(0xFFFFF4DC),
    CardSelectedBottom = c(0xFFEFC57A),
    CardEdge = c(0xFFE0C69A),
    CardMark = c(0xFF4A2A08),
    CardBackTop = c(0xFF7A2B24),
    CardBackBottom = c(0xFF2A0E0C),
)

// ---------------------------------------------------------------- 方案 C：云冈石青
val ShiQingScheme = HuolongScheme(
    key = "shiqing",
    style = BackdropStyle.STONE,
    isLight = true,
    BgDeep = c(0xFFE9E0CF),
    BgMid = c(0xFFF3EDE0),
    Felt = c(0xFFF3EDE0),
    FeltLight = c(0xFFFBF7EC),
    Panel = c(0xE6233238),
    PanelSoft = c(0xCC1D2A30),
    PanelBorder = c(0x663E6B78),
    Gold = c(0xFFC79A4F),
    GoldBright = c(0xFFF6DFAE),
    GoldDeep = c(0xFF9A7435),
    Cream = c(0xFFF7F2E7),
    Ink = c(0xFF233238),
    Muted = c(0xFFB9C8C8),
    Red = c(0xFFB7463C),
    RedDeep = c(0xFF7E2C26),
    Line = c(0x66C79A4F),
    Dialog = c(0xFF233238),
    PanelDeep = c(0xE61D2A30),
    BackdropColors = listOf(c(0xFFEDE5D5), c(0xFFF3EDE0), c(0xFFEFE7D8), c(0xFFE8DECB)),
    BackdropGlow = c(0x222E5D6B),
    BackdropEdge = c(0x00FFFFFF),
    BackdropLine = c(0x3A2E5D6B),
    OnBackdrop = c(0xFF233238),
    OnBackdropMuted = c(0xFF5D6B70),
    OnBackdropAccent = c(0xFF2E5D6B),
    Primary = c(0xFF2E5D6B),
    PrimaryBright = c(0xFF4D7F8D),
    PrimaryDeep = c(0xFF214751),
    OnPrimary = c(0xFFFFFFFF),
    TableCenter = c(0xFFFCF8EF),
    TableMid = c(0xFFF3EDE0),
    TableEdge = c(0xFFE6DCC9),
    TableRing = c(0x332E5D6B),
    TablePattern = c(0x112E5D6B),
    TableWatermark = c(0x16233238),
    TablePanel = c(0xE6212F35),
    TablePanelBorder = c(0x663E6B78),
    OnTable = c(0xFF233238),
    OnTableMuted = c(0xFF5D6B70),
    OnTableAccent = c(0xFF2E5D6B),
    OnTableWarn = c(0xFF9A4A12),
    Action = c(0xFFB7463C),
    ActionBright = c(0xFFD96256),
    ActionDeep = c(0xFF843029),
    OnAction = c(0xFFFFFFFF),
    ActionRim = c(0xFFF0BDB6),
    Hint = c(0xFF466F77),
    HintBright = c(0xFF6B989F),
    HintDeep = c(0xFF2E4F56),
    OnHint = c(0xFFFFFFFF),
    Warn = c(0xFFFFB86B),
    CardPaperTop = c(0xFFFFFFFF),
    CardPaperBottom = c(0xFFF7F3EA),
    CardTrumpTop = c(0xFFFFFFFF),
    CardTrumpBottom = c(0xFFE7F0F0),
    CardSelectedTop = c(0xFFFFFDF7),
    CardSelectedBottom = c(0xFFE2EEF0),
    CardEdge = c(0xFFD8CFC0),
    CardMark = c(0xFF233238),
    CardBackTop = c(0xFF3E6F7C),
    CardBackBottom = c(0xFF1E3D46),
)

/**
 * 全局动态调色板：HuolongRoot 在根组合阶段把当前主题绑定进来（Snapshot state），
 * 保持旧的访问方式（HuolongPalette.Gold 等），读色组件随主题即时重组/重绘，无需重建页面。
 */
object HuolongPalette {
    // Snapshot state：切换主题时，所有在组合/绘制中读取过调色板的组件会自动重组与重绘，
    // 不需要 key(themeId) 重建整棵界面树，大厅弹窗/输入内容也不会被重置。
    private val state = androidx.compose.runtime.mutableStateOf(MoJingScheme)
    val scheme: HuolongScheme get() = state.value

    fun bind(next: HuolongScheme) {
        if (state.value != next) state.value = next
    }

    val BgDeep get() = scheme.BgDeep
    val BgMid get() = scheme.BgMid
    val Felt get() = scheme.Felt
    val FeltLight get() = scheme.FeltLight
    val Panel get() = scheme.Panel
    val PanelSoft get() = scheme.PanelSoft
    val PanelBorder get() = scheme.PanelBorder
    val Gold get() = scheme.Gold
    val GoldBright get() = scheme.GoldBright
    val GoldDeep get() = scheme.GoldDeep
    val Cream get() = scheme.Cream
    val Ink get() = scheme.Ink
    val Muted get() = scheme.Muted
    val Red get() = scheme.Red
    val RedDeep get() = scheme.RedDeep
    val Line get() = scheme.Line

    val Dialog get() = scheme.Dialog
    val PanelDeep get() = scheme.PanelDeep
    val OnBackdrop get() = scheme.OnBackdrop
    val OnBackdropMuted get() = scheme.OnBackdropMuted
    val OnBackdropAccent get() = scheme.OnBackdropAccent
    val Primary get() = scheme.Primary
    val PrimaryBright get() = scheme.PrimaryBright
    val PrimaryDeep get() = scheme.PrimaryDeep
    val OnPrimary get() = scheme.OnPrimary
    val OnTable get() = scheme.OnTable
    val OnTableMuted get() = scheme.OnTableMuted
    val OnTableAccent get() = scheme.OnTableAccent
    val OnTableWarn get() = scheme.OnTableWarn
    val TablePanel get() = scheme.TablePanel
    val TablePanelBorder get() = scheme.TablePanelBorder
    val Action get() = scheme.Action
    val ActionBright get() = scheme.ActionBright
    val ActionDeep get() = scheme.ActionDeep
    val OnAction get() = scheme.OnAction
    val ActionRim get() = scheme.ActionRim
    val Hint get() = scheme.Hint
    val HintBright get() = scheme.HintBright
    val HintDeep get() = scheme.HintDeep
    val OnHint get() = scheme.OnHint
    val Warn get() = scheme.Warn
}

private fun schemeColorScheme(s: HuolongScheme) = if (s.isLight) {
    lightColorScheme(
        primary = s.Primary,
        onPrimary = s.OnPrimary,
        primaryContainer = s.PrimaryDeep,
        onPrimaryContainer = s.Cream,
        secondary = s.Hint,
        onSecondary = s.OnHint,
        secondaryContainer = s.FeltLight,
        onSecondaryContainer = s.Ink,
        background = s.BgMid,
        onBackground = s.OnBackdrop,
        surface = s.FeltLight,
        onSurface = s.OnBackdrop,
        surfaceVariant = s.Felt,
        onSurfaceVariant = s.OnBackdropMuted,
        outline = s.OnBackdropMuted,
        error = s.Red,
        onError = Color.White,
        errorContainer = s.Red,
        onErrorContainer = Color.White,
    )
} else {
    darkColorScheme(
        primary = s.Primary,
        onPrimary = s.OnPrimary,
        primaryContainer = s.PrimaryDeep,
        onPrimaryContainer = s.Cream,
        secondary = s.HintBright,
        onSecondary = if (s.isLight) Color.White else s.Ink,
        secondaryContainer = s.HintDeep,
        onSecondaryContainer = s.Cream,
        background = s.BgDeep,
        onBackground = s.Cream,
        surface = s.Felt,
        onSurface = s.Cream,
        surfaceVariant = s.FeltLight,
        onSurfaceVariant = s.Muted,
        outline = s.GoldDeep,
        error = s.Warn,
        onError = Color(0xFF690005),
        errorContainer = s.RedDeep,
        onErrorContainer = Color(0xFFFFDAD5),
    )
}

private val HuolongTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = 2.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = 1.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.5.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.3.sp,
    ),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontSize = 11.sp),
)

private val HuolongShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun HuolongTheme(
    scheme: HuolongScheme = HuolongPalette.scheme,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = schemeColorScheme(scheme),
        typography = HuolongTypography,
        shapes = HuolongShapes,
        content = content,
    )
}

/** 主题定义：0.22.0 起三套全部开放，主题页直接切换。 */
data class TableTheme(
    val id: String,
    val name: String,
    val subtitle: String,
    val scheme: HuolongScheme,
)

val TableThemes = listOf(
    TableTheme("mojing", "墨玉鎏金", "墨绿牌桌 · 黄铜金线 · 朱砂出牌", MoJingScheme),
    TableTheme("denghui", "大同灯会", "夜色深青 · 朱砂红灯 · 琥珀暖光", DengHuiScheme),
    TableTheme("shiqing", "云冈石青", "宣纸浅色 · 石青墨线 · 清爽护眼", ShiQingScheme),
)

fun themeById(id: String): TableTheme = TableThemes.firstOrNull { it.id == id } ?: TableThemes[0]

/** 全屏主题背景：按三套画风分别绘制（墨玉 / 灯会夜色 / 石青宣纸）。 */
@Composable
fun TableBackdrop(
    modifier: Modifier = Modifier,
    themeId: String = "mojing",
    content: @Composable BoxScope.() -> Unit,
) {
    val theme = themeById(themeId)
    val s = theme.scheme
    Box(
        modifier = modifier.background(Brush.verticalGradient(s.BackdropColors)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            when (s.style) {
                BackdropStyle.MOJING -> {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(s.BackdropGlow, Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.1f),
                            radius = size.maxDimension * 0.72f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(c(0x22FFFFFF), Color.Transparent, s.BackdropEdge),
                            center = Offset(size.width * 0.5f, size.height * 0.46f),
                            radius = size.maxDimension * 0.78f,
                        ),
                    )
                    // 细密菱格暗纹
                    val step = 46.dp.toPx()
                    var y = -size.width
                    while (y < size.height + size.width) {
                        drawLine(c(0x0BFFFFFF), Offset(0f, y), Offset(size.width, y + size.width), strokeWidth = 0.8.dp.toPx())
                        drawLine(c(0x08FFFFFF), Offset(0f, y), Offset(size.width, y - size.width), strokeWidth = 0.8.dp.toPx())
                        y += step
                    }
                    drawThemeFrame(s.BackdropLine, 1.1f, 0.7f)
                }

                BackdropStyle.LANTERN -> {
                    // 夜色底 + 顶部两盏暖灯晕
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(c(0x47F2A93B), Color.Transparent),
                            center = Offset(size.width * 0.16f, size.height * 0.02f),
                            radius = size.maxDimension * 0.55f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(c(0x33C83E33), Color.Transparent),
                            center = Offset(size.width * 0.84f, size.height * 0.04f),
                            radius = size.maxDimension * 0.5f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(c(0x1AFFD27A), Color.Transparent, s.BackdropEdge),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.maxDimension * 0.82f,
                        ),
                    )
                    // 远处古城墙剪影（极淡，不抢内容）
                    val baseY = size.height * 0.88f
                    val wallH = 42.dp.toPx()
                    drawRect(
                        color = c(0x3305090D),
                        topLeft = Offset(0f, baseY),
                        size = Size(size.width, wallH),
                    )
                    val merlonW = 18.dp.toPx()
                    var mx = 0f
                    while (mx < size.width) {
                        drawRect(
                            color = c(0x3305090D),
                            topLeft = Offset(mx, baseY - 7.dp.toPx()),
                            size = Size(merlonW * 0.55f, 7.dp.toPx()),
                        )
                        mx += merlonW
                    }
                    // 悬挂的小灯笼：两盏大的在角落，几盏小的点缀边沿
                    fun lantern(cx: Float, cy: Float, r: Float, glow: Color, body: Color) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(glow, Color.Transparent),
                                center = Offset(cx, cy),
                                radius = r * 3.2f,
                            ),
                            radius = r * 3.2f,
                            center = Offset(cx, cy),
                        )
                        drawLine(c(0x55FFD27A), Offset(cx, 0f), Offset(cx, cy - r), strokeWidth = 1.dp.toPx())
                        drawRoundRect(
                            color = body,
                            topLeft = Offset(cx - r * 0.78f, cy - r),
                            size = Size(r * 1.56f, r * 2f),
                            cornerRadius = CornerRadius(r * 0.7f),
                        )
                        drawLine(c(0xAAFFE3A8), Offset(cx - r * 0.78f, cy), Offset(cx + r * 0.78f, cy), strokeWidth = 0.8.dp.toPx())
                        drawLine(c(0x88F2A93B), Offset(cx, cy + r), Offset(cx, cy + r * 1.5f), strokeWidth = 1.dp.toPx())
                    }
                    lantern(size.width * 0.1f, 54.dp.toPx(), 15.dp.toPx(), c(0x55FFB247), c(0xD9C83E33))
                    lantern(size.width * 0.9f, 62.dp.toPx(), 13.dp.toPx(), c(0x55FFB247), c(0xD9C83E33))
                    // 细密花灯纹样
                    val step = 54.dp.toPx()
                    var y = -size.width
                    while (y < size.height + size.width) {
                        drawLine(c(0x0BFFD9A0), Offset(0f, y), Offset(size.width, y + size.width), strokeWidth = 0.8.dp.toPx())
                        drawLine(c(0x08FFD9A0), Offset(0f, y), Offset(size.width, y - size.width), strokeWidth = 0.8.dp.toPx())
                        y += step
                    }
                    drawThemeFrame(s.BackdropLine, 1.1f, 0.7f)
                }

                BackdropStyle.STONE -> {
                    // 宣纸质感：暖白渐变 + 淡石青墨晕，局部山形留白
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(c(0x332E5D6B), Color.Transparent),
                            center = Offset(size.width * 0.76f, size.height * 0.06f),
                            radius = size.maxDimension * 0.7f,
                        ),
                    )
                    // 纸纤维横纹
                    val step = 32.dp.toPx()
                    var y = 12.dp.toPx()
                    while (y < size.height) {
                        drawLine(c(0x0A2E5D6B), Offset(0f, y), Offset(size.width, y), strokeWidth = 0.7.dp.toPx())
                        y += step
                    }
                    // 右侧极淡山形
                    val path = Path().apply {
                        moveTo(size.width * 0.48f, size.height * 0.42f)
                        quadraticTo(size.width * 0.64f, size.height * 0.24f, size.width * 0.78f, size.height * 0.38f)
                        quadraticTo(size.width * 0.9f, size.height * 0.29f, size.width, size.height * 0.4f)
                        lineTo(size.width, size.height)
                        lineTo(size.width * 0.48f, size.height)
                        close()
                    }
                    drawPath(path, c(0x122E5D6B))
                    val path2 = Path().apply {
                        moveTo(0f, size.height * 0.72f)
                        quadraticTo(size.width * 0.18f, size.height * 0.58f, size.width * 0.36f, size.height * 0.72f)
                        quadraticTo(size.width * 0.5f, size.height * 0.64f, size.width * 0.66f, size.height * 0.8f)
                        lineTo(size.width * 0.66f, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(path2, c(0x0E2E5D6B))
                    drawThemeFrame(s.BackdropLine, 1.0f, 0.6f)
                }
            }
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawThemeFrame(
    line: Color,
    outerWidth: Float,
    innerWidth: Float,
) {
    val inset1 = 7.dp.toPx()
    val inset2 = 11.dp.toPx()
    drawRoundRect(
        color = line,
        topLeft = Offset(inset1, inset1),
        size = Size(size.width - inset1 * 2, size.height - inset1 * 2),
        cornerRadius = CornerRadius(18.dp.toPx()),
        style = Stroke(width = outerWidth.dp.toPx()),
    )
    drawRoundRect(
        color = line.copy(alpha = line.alpha * 0.35f),
        topLeft = Offset(inset2, inset2),
        size = Size(size.width - inset2 * 2, size.height - inset2 * 2),
        cornerRadius = CornerRadius(15.dp.toPx()),
        style = Stroke(width = innerWidth.dp.toPx()),
    )
    val d = 3.dp.toPx()
    val cInset = 18.dp.toPx()
    listOf(
        Offset(cInset, cInset),
        Offset(size.width - cInset, cInset),
        Offset(cInset, size.height - cInset),
        Offset(size.width - cInset, size.height - cInset),
    ).forEach { c ->
        drawLine(line.copy(alpha = line.alpha * 0.8f), Offset(c.x - d, c.y), Offset(c.x + d, c.y), strokeWidth = 1.2.dp.toPx())
        drawLine(line.copy(alpha = line.alpha * 0.8f), Offset(c.x, c.y - d), Offset(c.x, c.y + d), strokeWidth = 1.2.dp.toPx())
    }
}

/** 带细边的主题玻璃面板，替代纯色圆角 Card。 */
@Composable
fun OrnamentCard(
    modifier: Modifier = Modifier,
    padding: Int = 14,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, HuolongPalette.PanelBorder),
        tonalElevation = 0.dp,
    ) {
        Box(
            Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(HuolongPalette.Panel, HuolongPalette.PanelSoft),
                    ),
                )
                .padding(padding.dp),
        ) { content() }
    }
}

/** 金色细分割线 */
@Composable
fun GoldDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, HuolongPalette.Gold.copy(alpha = 0.65f), Color.Transparent),
                ),
            ),
    )
}