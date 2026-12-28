package com.datong.huolong.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 0.24.0 主题选择器：三套 UI 优化方案（方案一 晋北牌室·木案手作 / 方案二 大同古城·纸本明信片 /
 * 方案三 灯下牌局·高对比大字）各自带实时色板小预览；点一下立即整套切换（大厅/房间/牌桌/弹窗同步换肤），
 * 当前使用中的主题以主色描边 + 「使用中」角标标出；弹窗不自动关闭，方便来回对比。
 */
@Composable
fun ThemePickerDialog(
    currentThemeId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val tight = maxHeight < 360.dp
            val scroll = rememberScrollState()
            // 0.23.0：按可见高度收紧列表区（矮横屏/分屏不再把底部说明裁掉），并给出可滚动提示
            val scrollMaxH = (maxHeight - (if (tight) 108.dp else 132.dp) - 16.dp).coerceAtLeast(80.dp)
                .let { if (it < 360.dp) it else 360.dp }
            Surface(
                modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth().heightIn(max = maxHeight),
                shape = RoundedCornerShape(22.dp),
                color = HuolongPalette.Dialog,
                border = BorderStroke(1.dp, HuolongPalette.PanelBorder),
                shadowElevation = 16.dp,
            ) {
                Column(Modifier.padding(horizontal = if (tight) 12.dp else 16.dp, vertical = if (tight) 10.dp else 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "主题",
                                fontSize = if (tight) 18.sp else 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Serif,
                                color = HuolongPalette.GoldBright,
                                letterSpacing = 1.sp,
                            )
                            if (!tight) {
                                Text(
                                    "三套优化方案自由切换：木案手作 / 纸本明信片 / 灯下大字，点一下整套换肤",
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = HuolongPalette.Muted,
                                )
                            }
                        }
                        Text(
                            "完成",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HuolongPalette.Panel)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HuolongPalette.GoldBright,
                        )
                    }
                    Spacer(Modifier.height(if (tight) 6.dp else 12.dp))
                    Column(
                        modifier = Modifier
                            .heightIn(max = scrollMaxH)
                            .verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 10.dp),
                    ) {
                        TableThemes.forEach { theme ->
                            ThemeOptionCard(
                                theme = theme,
                                active = theme.id == currentThemeId,
                                onClick = { onSelect(theme.id) },
                            )
                        }
                    }
                    if (scroll.maxValue > 0) {
                        Text(
                            "↕ 上下滑动查看全部主题",
                            modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                            fontSize = 10.sp,
                            color = HuolongPalette.Muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(if (tight) 4.dp else 8.dp))
                    if (!tight) {
                        Text(
                            "主题会记在本地，下次打开还是这一套；大厅右上角「主题」和牌桌菜单「主题外观」随时可换。",
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = HuolongPalette.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    theme: TableTheme,
    active: Boolean,
    onClick: () -> Unit,
) {
    val s = theme.scheme
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (active) HuolongPalette.PrimaryBright else HuolongPalette.PanelBorder
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (active) 2.dp else 1.dp, borderColor),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (active) HuolongPalette.Panel else HuolongPalette.PanelSoft,
                            HuolongPalette.PanelSoft,
                        ),
                    ),
                )
                .clickable(onClick = onClick)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThemePreview(theme, Modifier.width(104.dp).height(78.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        theme.name,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = if (active) HuolongPalette.GoldBright else HuolongPalette.Cream,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (theme.tag.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(HuolongPalette.Panel)
                                .padding(horizontal = 5.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                theme.tag,
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = HuolongPalette.Muted,
                                maxLines = 1,
                            )
                        }
                    }
                    if (active) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HuolongPalette.Primary)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "使用中",
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = HuolongPalette.OnPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    theme.subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = HuolongPalette.Muted,
                    maxLines = 2,
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ThemeSwatch(s.Primary)
                    Spacer(Modifier.width(4.dp))
                    ThemeSwatch(s.Action)
                    Spacer(Modifier.width(4.dp))
                    ThemeSwatch(s.CardPaperTop)
                    Spacer(Modifier.width(4.dp))
                    ThemeSwatch(s.TableMid)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (active) "已应用" else "点按切换",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) HuolongPalette.GoldBright else HuolongPalette.Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatch(color: Color) {
    Canvas(Modifier.size(13.dp)) {
        drawCircle(color = color)
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = size.minDimension / 2f - 0.4.dp.toPx(),
            style = Stroke(0.8.dp.toPx()),
        )
    }
}

/** 主题小预览：按该主题色板画一张迷你牌桌（背景 + 桌面 + 金环 + 两张牌 + 出牌按钮）。 */
@Composable
private fun ThemePreview(theme: TableTheme, modifier: Modifier = Modifier) {
    val s = theme.scheme
    Box(modifier = modifier.background(Brush.verticalGradient(s.BackdropColors))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 牌桌绒面
            drawRoundRect(
                color = s.TableMid,
                topLeft = Offset(w * 0.08f, h * 0.12f),
                size = Size(w * 0.84f, h * 0.76f),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    listOf(s.TableCenter, s.TableMid),
                    center = Offset(w * 0.5f, h * 0.44f),
                    radius = w * 0.55f,
                ),
                topLeft = Offset(w * 0.08f, h * 0.12f),
                size = Size(w * 0.84f, h * 0.56f),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
            // 中央环纹
            drawCircle(
                color = s.TableRing,
                radius = h * 0.24f,
                center = Offset(w * 0.5f, h * 0.45f),
                style = Stroke(1.1.dp.toPx()),
            )
            // 两张手牌
            val cardW = w * 0.19f
            val cardH = h * 0.29f
            drawRoundRect(
                color = s.CardPaperTop,
                topLeft = Offset(w * 0.24f, h * 0.54f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(
                color = s.CardEdge,
                topLeft = Offset(w * 0.24f, h * 0.54f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(1.dp.toPx()),
            )
            drawRoundRect(
                color = s.CardTrumpTop,
                topLeft = Offset(w * 0.36f, h * 0.50f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(
                color = s.CardEdge,
                topLeft = Offset(w * 0.36f, h * 0.50f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(1.dp.toPx()),
            )
            // 左上信息胶囊 + 右下朱砂出牌按钮
            drawRoundRect(
                color = s.TablePanel,
                topLeft = Offset(w * 0.11f, h * 0.10f),
                size = Size(w * 0.34f, h * 0.14f),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            drawRoundRect(
                color = s.Action,
                topLeft = Offset(w * 0.70f, h * 0.80f),
                size = Size(w * 0.20f, h * 0.12f),
                cornerRadius = CornerRadius(6.dp.toPx()),
            )
            // 主题边框
            drawRoundRect(
                color = s.TableRing,
                topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                size = Size(w - 3.dp.toPx(), h - 3.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}