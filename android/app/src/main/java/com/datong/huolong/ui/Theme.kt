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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 主题画风：同一套组件按此切换背景与牌桌绘制。0.24.0：三套 UI 优化方案。 */
enum class BackdropStyle { WOOD, POSTCARD, LAMP }

/**
 * 0.24.0 主题色板：把 0.23.0 复核后产出的三套优化方案落成可自由切换主题：
 * 方案一 晋北牌室·木案手作 / 方案二 大同古城·纸本明信片 / 方案三 灯下牌局·高对比大字。
 * 字段名沿用旧主题 token，全局组件无需改动即可换肤。
 */
data class HuolongScheme(
    val key: String,
    val style: BackdropStyle,
    val isLight: Boolean,
    /** 0.24.0 方案三「灯下牌局」全局字号倍率（1.0 为默认，1.12 大字模式） */
    val fontScale: Float = 1f,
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
    // ---- 主按钮 ----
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

// ---------------------------------------------------------------- 方案一：晋北牌室 · 木案手作
// 胡桃木案 + 松石绿绒布 + 黄铜包角铆钉；按钮像打磨过的木牌/铜件，暖光落在牌桌中央。
val WoodScheme = HuolongScheme(
    key = "wood",
    style = BackdropStyle.WOOD,
    isLight = false,
    BgDeep = c(0xFF17100B),
    BgMid = c(0xFF251810),
    Felt = c(0xFF1B372C),
    FeltLight = c(0xFF25493A),
    Panel = c(0xF02F2117),
    PanelSoft = c(0xDE241810),
    PanelBorder = c(0x99C59A52),
    Gold = c(0xFFD7A95A),
    GoldBright = c(0xFFF4D69A),
    GoldDeep = c(0xFF9B6E36),
    Cream = c(0xFFF5EAD7),
    Ink = c(0xFF1E140D),
    Muted = c(0xFFC7B49B),
    Red = c(0xFFB8483B),
    RedDeep = c(0xFF76241E),
    Line = c(0x77D7A95A),
    Dialog = c(0xFF2B1C13),
    PanelDeep = c(0xE022160E),
    BackdropColors = listOf(c(0xFF160F0B), c(0xFF241710), c(0xFF2B1B12), c(0xFF150E0A)),
    BackdropGlow = c(0x33E2AA57),
    BackdropEdge = c(0xAA000000),
    BackdropLine = c(0x55D7A95A),
    OnBackdrop = c(0xFFF7ECD9),
    OnBackdropMuted = c(0xFFCDB99F),
    OnBackdropAccent = c(0xFFF2CE86),
    Primary = c(0xFFD7A95A),
    PrimaryBright = c(0xFFF5D899),
    PrimaryDeep = c(0xFF9F6F2F),
    OnPrimary = c(0xFF21150C),
    TableCenter = c(0xFF1F5B43),
    TableMid = c(0xFF143D2E),
    TableEdge = c(0xFF0B2119),
    TableRing = c(0x55E2B869),
    TablePattern = c(0x12FFFFFF),
    TableWatermark = c(0x18FFFFFF),
    TablePanel = c(0xD9291B12),
    TablePanelBorder = c(0x88D7A95A),
    OnTable = c(0xFFF8EEDB),
    OnTableMuted = c(0xFFCDDDD0),
    OnTableAccent = c(0xFFF4D28D),
    OnTableWarn = c(0xFFFFBF78),
    Action = c(0xFFB8483B),
    ActionBright = c(0xFFE07866),
    ActionDeep = c(0xFF822A22),
    OnAction = c(0xFFFFF9EF),
    ActionRim = c(0xFFF4C3B2),
    Hint = c(0xFF3C6D58),
    HintBright = c(0xFF6BA58B),
    HintDeep = c(0xFF254839),
    OnHint = c(0xFFFFF9EE),
    Warn = c(0xFFFFBF78),
    CardPaperTop = c(0xFFFFFEF8),
    CardPaperBottom = c(0xFFF4E9D2),
    CardTrumpTop = c(0xFFFFFCF1),
    CardTrumpBottom = c(0xFFF2DEB0),
    CardSelectedTop = c(0xFFFFF8E1),
    CardSelectedBottom = c(0xFFF2D58C),
    CardEdge = c(0xFFD8C5A0),
    CardMark = c(0xFF4A3208),
    CardBackTop = c(0xFF1B5B45),
    CardBackBottom = c(0xFF0A271D),
)

// ---------------------------------------------------------------- 方案二：大同古城 · 纸本明信片
// 宣纸米白底 + 朱砂印章 + 墨线手绘城墙/华严寺塔；牌桌像一张牛皮纸明信片，面板是干净纸片，白天也清楚。
val PostcardScheme = HuolongScheme(
    key = "postcard",
    style = BackdropStyle.POSTCARD,
    isLight = true,
    BgDeep = c(0xFFE8DEC9),
    BgMid = c(0xFFF2E9D8),
    Felt = c(0xFFF3EAD9),
    FeltLight = c(0xFFFBF5E8),
    Panel = c(0xF2FBF5E8),
    PanelSoft = c(0xE6F3EAD8),
    PanelBorder = c(0x995C4E3C),
    Gold = c(0xFFA63A2B),
    GoldBright = c(0xFF8C2F22),
    GoldDeep = c(0xFF6E4D33),
    Cream = c(0xFF211C16),
    Ink = c(0xFF211C16),
    Muted = c(0xFF665B4D),
    Red = c(0xFFB53A2B),
    RedDeep = c(0xFF8A2A20),
    Line = c(0x665C4E3C),
    Dialog = c(0xFFFBF5E8),
    PanelDeep = c(0xEAF2E7D4),
    BackdropColors = listOf(c(0xFFE9DFCA), c(0xFFF4EBD9), c(0xFFEFE4CF), c(0xFFE7DBC5)),
    BackdropGlow = c(0x33C48A4E),
    BackdropEdge = c(0x14FFFFFF),
    BackdropLine = c(0x664A3E30),
    OnBackdrop = c(0xFF211C16),
    OnBackdropMuted = c(0xFF655B4D),
    OnBackdropAccent = c(0xFF9B3324),
    Primary = c(0xFF9E3426),
    PrimaryBright = c(0xFFC65744),
    PrimaryDeep = c(0xFF78261B),
    OnPrimary = c(0xFFFFF8ED),
    TableCenter = c(0xFFF1E2C4),
    TableMid = c(0xFFE7D4B0),
    TableEdge = c(0xFFD6BE96),
    TableRing = c(0x554D3F2E),
    TablePattern = c(0x104D3F2E),
    TableWatermark = c(0x144D3F2E),
    TablePanel = c(0xEAFBF4E5),
    TablePanelBorder = c(0x775C4E3C),
    OnTable = c(0xFF211C16),
    OnTableMuted = c(0xFF5F5548),
    OnTableAccent = c(0xFF9E3426),
    OnTableWarn = c(0xFF9A4518),
    Action = c(0xFFB03A2B),
    ActionBright = c(0xFFD2604C),
    ActionDeep = c(0xFF82281D),
    OnAction = c(0xFFFFF9EF),
    ActionRim = c(0xFFEEC0B7),
    Hint = c(0xFF5D7464),
    HintBright = c(0xFF7E9A87),
    HintDeep = c(0xFF3F5146),
    OnHint = c(0xFFFFFBF2),
    Warn = c(0xFFC06A28),
    CardPaperTop = c(0xFFFFFDF8),
    CardPaperBottom = c(0xFFF7EFE0),
    CardTrumpTop = c(0xFFFFFDF4),
    CardTrumpBottom = c(0xFFF3E3C0),
    CardSelectedTop = c(0xFFFFF9EA),
    CardSelectedBottom = c(0xFFEED8A8),
    CardEdge = c(0xFFC9B896),
    CardMark = c(0xFF3A2A18),
    CardBackTop = c(0xFF7E3A2A),
    CardBackBottom = c(0xFF3D1B14),
)

// ---------------------------------------------------------------- 方案三：灯下牌局 · 高对比大字
// 深夜牌桌只剩头顶一盏暖灯：深黑褐底 + 铜色高光 + 高对比象牙白字；全局字号放大 12%，远看也清楚。
val LampScheme = HuolongScheme(
    key = "lamp",
    style = BackdropStyle.LAMP,
    isLight = false,
    fontScale = 1.12f,
    BgDeep = c(0xFF090807),
    BgMid = c(0xFF15120F),
    Felt = c(0xFF1E1915),
    FeltLight = c(0xFF2B231C),
    Panel = c(0xF529211B),
    PanelSoft = c(0xE61C1612),
    PanelBorder = c(0x99D9A05B),
    Gold = c(0xFFE0A45C),
    GoldBright = c(0xFFFFD08A),
    GoldDeep = c(0xFFA66B32),
    Cream = c(0xFFFFF6E6),
    Ink = c(0xFF1A120B),
    Muted = c(0xFFD6C6B2),
    Red = c(0xFFC44738),
    RedDeep = c(0xFF7E281F),
    Line = c(0x77E0A45C),
    Dialog = c(0xFF241B15),
    PanelDeep = c(0xE6171210),
    BackdropColors = listOf(c(0xFF080706), c(0xFF14110E), c(0xFF1A1511), c(0xFF080706)),
    BackdropGlow = c(0x55E9A552),
    BackdropEdge = c(0xCC000000),
    BackdropLine = c(0x55D9A05B),
    OnBackdrop = c(0xFFFFF7E8),
    OnBackdropMuted = c(0xFFD2C2AE),
    OnBackdropAccent = c(0xFFFFD08A),
    Primary = c(0xFFF0B463),
    PrimaryBright = c(0xFFFFD796),
    PrimaryDeep = c(0xFFB77B3C),
    OnPrimary = c(0xFF1F140A),
    TableCenter = c(0xFF2A211A),
    TableMid = c(0xFF1A1511),
    TableEdge = c(0xFF0C0907),
    TableRing = c(0x77E5AB60),
    TablePattern = c(0x12FFE2B0),
    TableWatermark = c(0x16FFE2B0),
    TablePanel = c(0xE61A1511),
    TablePanelBorder = c(0x88E5AB60),
    OnTable = c(0xFFFFF7E8),
    OnTableMuted = c(0xFFE0D1BD),
    OnTableAccent = c(0xFFFFD08A),
    OnTableWarn = c(0xFFFFC27A),
    Action = c(0xFFD14B3C),
    ActionBright = c(0xFFF07362),
    ActionDeep = c(0xFF962E24),
    OnAction = c(0xFFFFFFFF),
    ActionRim = c(0xFFFFC8B7),
    Hint = c(0xFF3A6E5B),
    HintBright = c(0xFF5FA58C),
    HintDeep = c(0xFF234A3B),
    OnHint = c(0xFFFFFFFF),
    Warn = c(0xFFFFC27A),
    CardPaperTop = c(0xFFFFFFFF),
    CardPaperBottom = c(0xFFF8EFDD),
    CardTrumpTop = c(0xFFFFFFFF),
    CardTrumpBottom = c(0xFFF6E0B3),
    CardSelectedTop = c(0xFFFFF9E8),
    CardSelectedBottom = c(0xFFF1CE84),
    CardEdge = c(0xFFD4BC92),
    CardMark = c(0xFF2E1B06),
    CardBackTop = c(0xFF6D3524),
    CardBackBottom = c(0xFF24100B),
)

/**
 * 全局动态调色板：HuolongRoot 在根组合阶段把当前主题绑定进来（Snapshot state），
 * 保持旧的访问方式（HuolongPalette.Gold 等），读色组件随主题即时重组/重绘，无需重建页面。
 */
object HuolongPalette {
    private val state = androidx.compose.runtime.mutableStateOf(WoodScheme)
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
        onSecondary = s.Ink,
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

private fun shapesFor(style: BackdropStyle): Shapes = when (style) {
    // 木案手作：小圆角、克制利落，像木牌倒角
    BackdropStyle.WOOD -> Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(7.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(18.dp),
    )
    // 纸本明信片：几乎直角，像裁切好的纸片/邮票边
    BackdropStyle.POSTCARD -> Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(4.dp),
        medium = RoundedCornerShape(5.dp),
        large = RoundedCornerShape(8.dp),
        extraLarge = RoundedCornerShape(12.dp),
    )
    // 灯下牌局：更圆润、更大的触控轮廓，配大字更松弛
    BackdropStyle.LAMP -> Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(26.dp),
    )
}

@Composable
fun HuolongTheme(
    scheme: HuolongScheme = HuolongPalette.scheme,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scaledDensity = rememberScaledDensity(density, scheme.fontScale)
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = schemeColorScheme(scheme),
            typography = HuolongTypography,
            shapes = shapesFor(scheme.style),
            content = content,
        )
    }
}

@Composable
private fun rememberScaledDensity(base: Density, scale: Float): Density {
    if (scale == 1f) return base
    return Density(base.density, (base.fontScale * scale).coerceIn(0.8f, 2f))
}

/** 主题定义：0.24.0 起三套「UI 优化方案」全部开放，主题页直接切换。 */
data class TableTheme(
    val id: String,
    val name: String,
    val subtitle: String,
    val scheme: HuolongScheme,
    /** 方案序号标签，如「方案一」 */
    val tag: String = "",
)

val TableThemes = listOf(
    TableTheme(
        id = "wood",
        name = "晋北牌室 · 木案手作",
        subtitle = "胡桃木案 · 松石绿绒布 · 黄铜包角铆钉 · 手作暖光",
        scheme = WoodScheme,
        tag = "方案一",
    ),
    TableTheme(
        id = "postcard",
        name = "大同古城 · 纸本明信片",
        subtitle = "宣纸米白 · 朱砂印章 · 墨线城市线稿 · 白天清爽",
        scheme = PostcardScheme,
        tag = "方案二",
    ),
    TableTheme(
        id = "lamp",
        name = "灯下牌局 · 高对比大字",
        subtitle = "深夜暖灯 · 铜色高光 · 象牙白高对比 · 全局字号 +12%",
        scheme = LampScheme,
        tag = "方案三",
    ),
)

/** 兼容 0.22/0.23 旧主题 id：老用户升级后自动落到对应的新方案，不会白屏/回退错乱。 */
fun normalizeThemeId(raw: String?): String = when (raw?.trim()?.lowercase()) {
    "wood", "mujiang", "jinbei" -> "wood"
    "postcard", "shiqing", "gucheng" -> "postcard"
    "lamp", "denghui", "dengxia" -> "lamp"
    "mojing" -> "wood"
    "", null -> "wood"
    else -> if (TableThemes.any { it.id == raw }) raw!! else "wood"
}

fun themeById(id: String): TableTheme {
    val normalized = normalizeThemeId(id)
    return TableThemes.firstOrNull { it.id == normalized } ?: TableThemes[0]
}

/** 全屏主题背景：按三套 UI 优化方案分别绘制（木案 / 明信片 / 灯下）。 */
@Composable
fun TableBackdrop(
    modifier: Modifier = Modifier,
    themeId: String = "wood",
    content: @Composable BoxScope.() -> Unit,
) {
    val theme = themeById(themeId)
    val s = theme.scheme
    Box(
        modifier = modifier.background(Brush.verticalGradient(s.BackdropColors)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            when (s.style) {
                BackdropStyle.WOOD -> drawWoodWallpaper(s)
                BackdropStyle.POSTCARD -> drawPostcardPaper(s)
                BackdropStyle.LAMP -> drawLampGlow(s)
            }
        }
        content()
    }
}

/** 方案一背景：胡桃木木板墙 + 顶部暖灯洗墙 + 黄铜细框/铆钉。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWoodWallpaper(s: HuolongScheme) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.radialGradient(
            colors = listOf(s.BackdropGlow, Color.Transparent),
            center = Offset(w * 0.5f, h * 0.02f),
            radius = size.maxDimension * 0.68f,
        ),
    )
    // 横向木板：宽窄交替 + 板缝 + 大弧度木纹
    val plank = 64.dp.toPx()
    var y = 0f
    var idx = 0
    while (y < h) {
        val ph = if (idx % 3 == 1) plank * 0.72f else plank
        drawRect(
            color = if (idx % 2 == 0) Color(0x0CFFFFFF) else Color(0x12000000),
            topLeft = Offset(0f, y),
            size = Size(w, ph),
        )
        drawLine(Color(0x330B0604), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        drawLine(Color(0x14FFF0D8), Offset(0f, y + 1.5f), Offset(w, y + 1.5f), strokeWidth = 0.7.dp.toPx())
        for (k in 0 until 2) {
            val gy = y + ph * (0.36f + 0.28f * k)
            val grain = Path().apply {
                moveTo(0f, gy)
                cubicTo(w * 0.26f, gy - 4.dp.toPx(), w * 0.58f, gy + 5.dp.toPx(), w, gy - 1.dp.toPx())
            }
            drawPath(grain, Color(0x12FFF0D8), style = Stroke(1.dp.toPx()))
        }
        // 木节：极淡椭圆环
        if (idx % 2 == 0) {
            val kx = w * (if (idx % 4 == 0) 0.18f else 0.78f)
            val ky = y + ph * 0.54f
            drawOval(Color(0x160B0604), Offset(kx - 11.dp.toPx(), ky - 4.dp.toPx()), Size(22.dp.toPx(), 8.dp.toPx()), style = Stroke(1.dp.toPx()))
        }
        y += ph
        idx += 1
    }
    // 左右两侧木框压边 + 黄铜细线
    val rail = 9.dp.toPx()
    drawRect(Color(0xCC1B100A), topLeft = Offset(0f, 0f), size = Size(rail, h))
    drawRect(Color(0xCC1B100A), topLeft = Offset(w - rail, 0f), size = Size(rail, h))
    drawLine(Color(0x66D7A95A), Offset(rail, 0f), Offset(rail, h), strokeWidth = 0.9.dp.toPx())
    drawLine(Color(0x66D7A95A), Offset(w - rail, 0f), Offset(w - rail, h), strokeWidth = 0.9.dp.toPx())
    // 暗角
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Transparent, s.BackdropEdge),
            center = Offset(w * 0.5f, h * 0.45f),
            radius = size.maxDimension * 0.82f,
        ),
    )
    // 黄铜角钉
    listOf(Offset(rail + 9.dp.toPx(), 20.dp.toPx()), Offset(w - rail - 9.dp.toPx(), 20.dp.toPx()),
        Offset(rail + 9.dp.toPx(), h - 20.dp.toPx()), Offset(w - rail - 9.dp.toPx(), h - 20.dp.toPx())).forEach { p ->
        drawCircle(Color(0x33FFE7B0), 5.dp.toPx(), p)
        drawCircle(Color(0xCCD7A95A), 2.2.dp.toPx(), p)
    }
}

/** 方案二背景：宣纸纤维 + 邮票齿孔双框 + 朱砂印章 + 邮戳 + 墨线古城墙/华严寺塔。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPostcardPaper(s: HuolongScheme) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.radialGradient(
            colors = listOf(s.BackdropGlow, Color.Transparent),
            center = Offset(w * 0.24f, h * 0.06f),
            radius = size.maxDimension * 0.66f,
        ),
    )
    // 宣纸纤维横纹 + 淡墨晕
    val step = 24.dp.toPx()
    var fy = step * 0.4f
    var row = 0
    while (fy < h) {
        drawLine(Color(0x0D5C4E3C), Offset(0f, fy), Offset(w, fy), strokeWidth = 0.7.dp.toPx())
        if (row % 3 == 0) {
            drawLine(Color(0x075C4E3C), Offset(w * 0.08f, fy + 3.dp.toPx()), Offset(w * 0.64f, fy + 2.dp.toPx()), strokeWidth = 0.6.dp.toPx())
        }
        fy += step
        row += 1
    }
    // 明信片双线外框 + 内圈虚线（邮票/明信片裁切线）
    val inset = 11.dp.toPx()
    drawRoundRect(
        color = s.BackdropLine,
        topLeft = Offset(inset, inset),
        size = Size(w - inset * 2, h - inset * 2),
        cornerRadius = CornerRadius(10.dp.toPx()),
        style = Stroke(1.3.dp.toPx()),
    )
    drawRoundRect(
        color = s.BackdropLine.copy(alpha = 0.45f),
        topLeft = Offset(inset + 5.dp.toPx(), inset + 5.dp.toPx()),
        size = Size(w - (inset + 5.dp.toPx()) * 2, h - (inset + 5.dp.toPx()) * 2),
        cornerRadius = CornerRadius(7.dp.toPx()),
        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))),
    )
    // 右上角朱砂印章（白文「同」字抽象方印）
    val seal = 30.dp.toPx()
    val sx = w - seal - 24.dp.toPx()
    val sy = 22.dp.toPx()
    if (sx > w * 0.6f) {
        drawRoundRect(
            color = Color(0xCCA63A2B),
            topLeft = Offset(sx, sy),
            size = Size(seal, seal),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        val inner = seal * 0.2f
        val lw = 1.6.dp.toPx()
        val white = Color(0xDDFFF8ED)
        drawLine(white, Offset(sx + inner, sy + inner), Offset(sx + seal - inner, sy + inner), strokeWidth = lw)
        drawLine(white, Offset(sx + inner, sy + seal - inner), Offset(sx + seal - inner, sy + seal - inner), strokeWidth = lw)
        drawLine(white, Offset(sx + inner, sy + inner), Offset(sx + inner, sy + seal - inner), strokeWidth = lw)
        drawLine(white, Offset(sx + seal - inner, sy + inner), Offset(sx + seal - inner, sy + seal - inner), strokeWidth = lw)
        drawRect(
            color = white.copy(alpha = 0.8f),
            topLeft = Offset(sx + seal * 0.40f, sy + seal * 0.34f),
            size = Size(seal * 0.20f, seal * 0.36f),
            style = Stroke(lw),
        )
    }
    // 邮戳圆环 + 三道波浪销票纹
    val pcx = w * 0.84f
    val pcy = h * 0.17f
    val pr = 30.dp.toPx()
    if (w > 360.dp.toPx()) {
        drawCircle(Color(0x225C4E3C), pr, Offset(pcx, pcy), style = Stroke(1.2.dp.toPx()))
        drawCircle(Color(0x1A5C4E3C), pr * 0.72f, Offset(pcx, pcy), style = Stroke(0.9.dp.toPx()))
        for (k in 0 until 3) {
            val wave = Path().apply {
                val y0 = pcy - 8.dp.toPx() + k * 8.dp.toPx()
                moveTo(pcx - pr * 2.3f, y0)
                cubicTo(pcx - pr * 1.7f, y0 - 5.dp.toPx(), pcx - pr * 1.3f, y0 + 5.dp.toPx(), pcx - pr * 0.9f, y0)
            }
            drawPath(wave, Color(0x205C4E3C), style = Stroke(1.dp.toPx()))
        }
    }
    // 下沿墨线古城墙 + 华严寺辽代木塔线稿
    val base = h * 0.90f
    val wallH = 16.dp.toPx()
    val ink = Color(0x2B211C16)
    drawLine(ink, Offset(w * 0.10f, base), Offset(w * 0.90f, base), strokeWidth = 1.2.dp.toPx())
    // 城墙垛口
    val merlon = 18.dp.toPx()
    var mx = w * 0.12f
    while (mx < w * 0.72f) {
        drawRect(ink.copy(alpha = 0.75f), topLeft = Offset(mx, base - wallH * 0.42f), size = Size(merlon * 0.5f, wallH * 0.42f))
        mx += merlon
    }
    // 城楼剪影线稿（左）
    val gx = w * 0.26f
    drawRect(ink, topLeft = Offset(gx - 15.dp.toPx(), base - wallH * 1.15f), size = Size(30.dp.toPx(), wallH * 0.75f), style = Stroke(1.dp.toPx()))
    val roof = Path().apply {
        moveTo(gx - 25.dp.toPx(), base - wallH * 1.15f)
        lineTo(gx, base - wallH * 1.85f)
        lineTo(gx + 25.dp.toPx(), base - wallH * 1.15f)
        close()
    }
    drawPath(roof, ink, style = Stroke(1.1.dp.toPx()))
    // 华严寺木塔（右中，五层递减飞檐）
    val px = w * 0.78f
    var ty = base
    var tw = 24.dp.toPx()
    val th = 15.dp.toPx()
    repeat(5) { level ->
        val shrink = 1f - level * 0.11f
        val bw = tw * shrink
        drawRect(ink, topLeft = Offset(px - bw * 0.5f, ty - th), size = Size(bw, th), style = Stroke(1.dp.toPx()))
        val eave = Path().apply {
            moveTo(px - bw * 0.82f, ty - th)
            quadraticTo(px - bw * 0.55f, ty - th - 4.dp.toPx(), px, ty - th - 7.dp.toPx())
            quadraticTo(px + bw * 0.55f, ty - th - 4.dp.toPx(), px + bw * 0.82f, ty - th)
            close()
        }
        drawPath(eave, ink, style = Stroke(1.dp.toPx()))
        ty -= th * 0.92f
    }
    drawLine(ink, Offset(px, ty), Offset(px, ty - 13.dp.toPx()), strokeWidth = 1.4.dp.toPx())
    drawRect(
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0x0FFFFFFF), Color.Transparent),
        ),
    )
}

/** 方案三背景：深黑褐房间 + 顶部一盏暖灯的锥形光晕与桌面高光池。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLampGlow(s: HuolongScheme) {
    val w = size.width
    val h = size.height
    // 顶部灯罩位置的两层暖光
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color(0x66FFB65C), Color(0x22FFB65C), Color.Transparent),
            center = Offset(w * 0.5f, -h * 0.03f),
            radius = size.maxDimension * 0.80f,
        ),
    )
    // 锥形光束（从顶部中央向下展开）
    val coneTopY = 6.dp.toPx()
    val cone = Path().apply {
        moveTo(w * 0.5f - 26.dp.toPx(), coneTopY)
        lineTo(w * 0.5f + 26.dp.toPx(), coneTopY)
        lineTo(w * 0.5f + w * 0.44f, h * 0.68f)
        lineTo(w * 0.5f - w * 0.44f, h * 0.68f)
        close()
    }
    drawPath(
        cone,
        Brush.verticalGradient(
            colors = listOf(Color(0x22FFD08A), Color(0x0FFFF2D6), Color.Transparent),
            startY = coneTopY,
            endY = h * 0.68f,
        ),
    )
    // 桌面中央的暖光池
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color(0x2AFFD691), Color(0x10FFD691), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.44f),
            radius = size.maxDimension * 0.55f,
        ),
    )
    // 四周暗角，让视觉焦点落在中央暖光
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x66000000), s.BackdropEdge),
            center = Offset(w * 0.5f, h * 0.44f),
            radius = size.maxDimension * 0.86f,
        ),
    )
    // 灯罩吊线 + 小灯罩暗示（顶部中间）
    val cx = w * 0.5f
    drawLine(Color(0x55FFD08A), Offset(cx, 0f), Offset(cx, 12.dp.toPx()), strokeWidth = 1.2.dp.toPx())
    val shade = Path().apply {
        moveTo(cx - 11.dp.toPx(), 15.dp.toPx())
        lineTo(cx + 11.dp.toPx(), 15.dp.toPx())
        lineTo(cx + 25.dp.toPx(), 27.dp.toPx())
        lineTo(cx - 25.dp.toPx(), 27.dp.toPx())
        close()
    }
    drawPath(shade, Color(0xCC3A2A1C))
    drawPath(shade, Color(0x88FFD08A), style = Stroke(1.dp.toPx()))
    drawThemeFrame(s.BackdropLine, 1.2f, 0.7f)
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

/** 带细边的主题面板：木案圆角木牌 / 明信片直角纸片 / 灯下大圆角暖面板。 */
@Composable
fun OrnamentCard(
    modifier: Modifier = Modifier,
    padding: Int = 14,
    content: @Composable () -> Unit,
) {
    val scheme = HuolongPalette.scheme
    val shape = when (scheme.style) {
        BackdropStyle.WOOD -> RoundedCornerShape(10.dp)
        BackdropStyle.POSTCARD -> RoundedCornerShape(4.dp)
        BackdropStyle.LAMP -> RoundedCornerShape(20.dp)
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (scheme.style == BackdropStyle.WOOD) 1.4.dp else 1.dp, HuolongPalette.PanelBorder),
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