package com.datong.huolong.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datong.huolong.data.Card

/** 手牌默认尺寸（实际手牌尺寸由 [handLayout] 自适应，这里只作为参照与兜底默认值） */
val HandCardWidth = 44.dp
val HandCardHeight = 64.dp
/** 横屏底部手牌用的大号牌面（保留常量给旧调用兜底） */
val HandCardWidthWide = 48.dp
val HandCardHeightWide = 68.dp

/**
 * 0.15.0「云中四景」牌面配色：象牙宣纸底 + 四门花色各自的深色（♠墨青 / ♥朱砂 / ♦琥珀 / ♣松绿）
 * + 金色细线；主牌淡金纸、选中亮金边；王卡朱漆/墨青漆底配鎏金。
 */
private object CardInk {
    // 0.22.0：牌面纸张/描边/墨色接入主题 token，A/B/C 切换时牌面底色同步变化
    val PaperTop get() = HuolongPalette.scheme.CardPaperTop
    val PaperBottom get() = HuolongPalette.scheme.CardPaperBottom
    val PaperTrumpTop get() = HuolongPalette.scheme.CardTrumpTop
    val PaperTrumpBottom get() = HuolongPalette.scheme.CardTrumpBottom
    val PaperSelectedTop get() = HuolongPalette.scheme.CardSelectedTop
    val PaperSelectedBottom get() = HuolongPalette.scheme.CardSelectedBottom
    val Gold get() = HuolongPalette.Gold
    val GoldBright get() = HuolongPalette.GoldBright
    val Edge get() = HuolongPalette.scheme.CardEdge
    val Mark get() = HuolongPalette.scheme.CardMark
    val JokerRedTop = Color(0xFF962129)
    val JokerRedBottom = Color(0xFF400A10)
    val JokerTealTop = Color(0xFF22525A)
    val JokerTealBottom = Color(0xFF091E23)
    val JokerGold = Color(0xFFFFE3A8)
    val JokerSilver = Color(0xFFDDECEA)
}

private fun inkOf(card: Card): Color = when (card.rank) {
    "BJ" -> CardInk.JokerGold
    "SJ" -> CardInk.JokerSilver
    else -> landmarkOf(card.suit).accent
}

/** 宣纸底纹：左侧书脊色条 + 内圈细线 + 四角小金菱 + 极淡斜向纸纹（[innerInset]/[spine] 可按牌型微调） */
private fun DrawScope.drawCardPaper(
    accent: Color,
    gold: Color,
    isJoker: Boolean,
    isTrump: Boolean,
    selected: Boolean,
    dense: Boolean,
    s: Float,
    innerInset: Float = 2.05f,
    spine: Float = 1.35f,
) {
    val w = size.width
    val h = size.height
    // 顶部高光
    drawLine(
        Color(0x70FFFFFF),
        Offset(w * 0.16f, (1.0f * s).dp.toPx()),
        Offset(w * 0.84f, (1.0f * s).dp.toPx()),
        strokeWidth = (0.8f * s).dp.toPx().coerceAtLeast(1f),
    )
    // 左侧「书脊」色条：叠压时每一张牌露出的窄边也有花色颜色
    val barW = (spine * s).dp.toPx().coerceAtLeast(1f)
    drawRect(
        accent.copy(alpha = if (dense) 0.82f else if (isJoker) 0.72f else 0.60f),
        Offset(0f, 0f),
        Size(barW, h),
    )
    // 王卡：背后一圈柔和金色光环
    if (isJoker) {
        val c = Offset(w * 0.5f, h * 0.60f)
        drawCircle(Color(0x18FFE7A8), w * 0.48f, c)
        drawCircle(Color(0x26FFE7A8), w * 0.40f, c, style = Stroke(w * 0.018f))
    }
    // 淡斜纸纹
    val step = (7.5f * s).dp.toPx()
    var x = -h
    while (x < w) {
        drawLine(Color(0x0B8A6A3A), Offset(x, 0f), Offset(x + h, h), strokeWidth = (0.55f * s).dp.toPx().coerceAtLeast(0.6f))
        x += step
    }
    if (!dense) {
        val inset = (innerInset * s).dp.toPx()
        val rr = CornerRadius((4.5f * s).dp.toPx(), (4.5f * s).dp.toPx())
        drawRoundRect(
            color = (if (isJoker || isTrump || selected) gold else accent).copy(
                alpha = when {
                    isJoker -> 0.44f
                    isTrump || selected -> 0.62f
                    else -> 0.30f
                },
            ),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = rr,
            style = Stroke((0.72f * s).dp.toPx().coerceAtLeast(1f)),
        )
        // 四角小菱形金点
        val dot = (1.05f * s).dp.toPx()
        val p = inset + (2.6f * s).dp.toPx()
        listOf(Offset(p, p), Offset(w - p, p), Offset(p, h - p), Offset(w - p, h - p)).forEach { c ->
            val path = Path().apply {
                moveTo(c.x, c.y - dot)
                lineTo(c.x + dot * 0.72f, c.y)
                lineTo(c.x, c.y + dot)
                lineTo(c.x - dot * 0.72f, c.y)
                close()
            }
            drawPath(path, gold.copy(alpha = if (isJoker) 0.58f else 0.44f))
        }
    }
}

/**
 * 0.15.0「云中四景」手牌牌面：
 * - 左侧独立索引区：衬线粗体点数 + 矢量花色，叠压时只露出这一条干净区域，不再切到地标图案；
 * - 右侧「开光」椭圆画窗：♠云冈大佛 / ♥悬空寺 / ♦九龙壁 / ♣古城雁塔 分层上色（主色 + 淡彩底 + 金线），
 *   画窗距卡边留白、与点数花色不重叠；下方居中「云冈/悬空/九龙/古城」小印章；
 * - 叠压成紧凑牌面时只留索引 + 左下竖排小印章，重叠处干净有序；
 * - 王卡：朱漆/墨青漆底 + 鎏金画窗；主牌：淡金纸 + 金边 + 右上「主」印；选中：上浮 + 金色外发光。
 */
@Composable
fun HandCardFace(
    card: Card,
    selected: Boolean,
    trump: Boolean,
    modifier: Modifier = Modifier,
    /** 叠压时用紧凑牌面：只保留左上角点数花色 + 左下竖排小印 */
    dense: Boolean = false,
    width: Dp = HandCardWidth,
    height: Dp = HandCardHeight,
) {
    val s = (width.value / 44f).coerceIn(0.62f, 1.62f)
    val shape = RoundedCornerShape((6.6f * s.coerceIn(0.80f, 1.36f)).dp)
    val isJoker = card.rank == "BJ" || card.rank == "SJ"
    val landmark = landmarkOf(card.suit)
    val ink = inkOf(card)
    val borderColor = when {
        selected -> CardInk.GoldBright
        isJoker -> Color(0xFFF3D188)
        trump -> CardInk.Gold
        else -> landmark.accent.copy(alpha = 0.42f)
    }
    val borderWidth = when {
        selected -> 2.2.dp
        isJoker || trump -> 1.5.dp
        else -> 1.0.dp
    }
    val paper = when {
        isJoker -> Brush.verticalGradient(
            if (card.rank == "BJ") listOf(CardInk.JokerRedTop, CardInk.JokerRedBottom)
            else listOf(CardInk.JokerTealTop, CardInk.JokerTealBottom),
        )
        selected -> Brush.verticalGradient(listOf(CardInk.PaperSelectedTop, CardInk.PaperSelectedBottom))
        trump -> Brush.verticalGradient(listOf(CardInk.PaperTrumpTop, CardInk.PaperTrumpBottom))
        else -> Brush.verticalGradient(listOf(CardInk.PaperTop, CardInk.PaperBottom))
    }
    Box(
        modifier = modifier
            .offset(y = if (selected) (-8).dp else 0.dp)
            .shadow(
                if (selected) 11.dp else 3.dp,
                shape,
                clip = false,
                ambientColor = if (selected) Color(0x99FFC94A) else Color.Black,
                spotColor = if (selected) Color(0x99FFC94A) else Color.Black,
            )
            .size(width = width, height = height)
            .clip(shape)
            .background(paper)
            .border(borderWidth, borderColor, shape),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCardPaper(
                accent = ink,
                gold = CardInk.Gold,
                isJoker = isJoker,
                isTrump = trump,
                selected = selected,
                dense = dense,
                s = s,
            )
        }
        if (isJoker) {
            val gold = ink
            val kind = if (card.rank == "BJ") DatongLandmark.YUNGANG else DatongLandmark.XUANKONG
            if (dense) {
                Column(
                    modifier = Modifier.align(Alignment.TopStart).padding(start = (4.2f * s).dp, top = (3.2f * s).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (card.rank == "BJ") "大" else "小",
                        color = gold,
                        fontSize = (19f * s).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Serif,
                        lineHeight = (19.4f * s).sp,
                    )
                    Text(
                        text = "王",
                        color = gold,
                        fontSize = (14.2f * s).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Serif,
                        lineHeight = (15f * s).sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = (3.2f * s).dp, bottom = (3.4f * s).dp)
                        .clip(RoundedCornerShape((2.2f * s).dp))
                        .background(gold.copy(alpha = 0.12f))
                        .border(0.7.dp, gold.copy(alpha = 0.55f), RoundedCornerShape((2.2f * s).dp))
                        .padding(horizontal = (1.6f * s).dp, vertical = (1.0f * s).dp),
                ) {
                    Text(
                        text = kind.seal.chunked(1).joinToString("\n"),
                        color = gold.copy(alpha = 0.92f),
                        fontSize = (6.0f * s).sp,
                        lineHeight = (7.0f * s).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                // 王卡名头（收紧行距，与下方鎏金画窗留出干净间距，不再压字）
                Column(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = (2.0f * s).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "JOKER",
                        color = gold.copy(alpha = 0.60f),
                        fontSize = (4.4f * s).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (1.0f * s).sp,
                        lineHeight = (5.0f * s).sp,
                    )
                    Text(
                        text = if (card.rank == "BJ") "大王" else "小王",
                        color = gold,
                        fontSize = (12.6f * s).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Serif,
                        lineHeight = (13.6f * s).sp,
                    )
                }
                // 鎏金地标画窗：深漆底金身剪影（名头与画窗之间留出干净间距）
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = width * 0.195f, y = height * 0.355f)
                        .size(width = width * 0.61f, height = height * 0.355f),
                ) {
                    drawDatongCartouche(
                        kind = kind,
                        left = 0f,
                        top = 0f,
                        w = size.width,
                        h = size.height,
                        accent = if (card.rank == "BJ") Color(0xFFFFDA92) else Color(0xFFEDF8F6),
                        mid = if (card.rank == "BJ") Color(0xFFE0AE58) else Color(0xFFB8DBD6),
                        gold = if (card.rank == "BJ") Color(0xFFFFF3CC) else Color(0xFFFFFFFF),
                        ink = if (card.rank == "BJ") CardInk.JokerRedBottom else CardInk.JokerTealBottom,
                        wash = Color.Transparent,
                        stroke = size.width * 0.040f,
                        background = if (card.rank == "BJ") Color(0xFF55121A) else Color(0xFF0D2A31),
                    )
                }
                // 底部地标名章：与普通牌同位置，放在画窗下方，不再压画窗金边
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = height * 0.728f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape((2.4f * s).dp))
                            .background(gold.copy(alpha = 0.10f))
                            .border(0.7.dp, gold.copy(alpha = 0.46f), RoundedCornerShape((2.4f * s).dp))
                            .padding(horizontal = (1.8f * s).dp, vertical = (0.25f * s).dp),
                    ) {
                        Text(
                            text = kind.fullName,
                            color = gold.copy(alpha = 0.90f),
                            fontSize = (4.9f * s).sp,
                            lineHeight = (5.7f * s).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            letterSpacing = (0.2f * s).sp,
                            maxLines = 1,
                        )
                    }
                }
                // 底部小菱形金饰
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (3.4f * s).dp)
                        .size(width = width * 0.36f, height = (4.5f * s).dp),
                ) {
                    val cy = size.height / 2f
                    drawLine(gold.copy(alpha = 0.45f), Offset(0f, cy), Offset(size.width * 0.36f, cy), strokeWidth = (0.8f * s).dp.toPx())
                    drawLine(gold.copy(alpha = 0.45f), Offset(size.width * 0.64f, cy), Offset(size.width, cy), strokeWidth = (0.8f * s).dp.toPx())
                    val d = size.height * 0.42f
                    val cx = size.width / 2f
                    val p = Path().apply {
                        moveTo(cx, cy - d)
                        lineTo(cx + d * 0.8f, cy)
                        lineTo(cx, cy + d)
                        lineTo(cx - d * 0.8f, cy)
                        close()
                    }
                    drawPath(p, gold.copy(alpha = 0.82f))
                }
            }
        } else {
            // 左上独立索引：点数 + 矢量花色
            Column(
                modifier = Modifier.align(Alignment.TopStart).padding(start = (3.3f * s).dp, top = (1.8f * s).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fs = if (card.rank == "10") {
                    (if (dense) 13.6f else 12.9f) * s
                } else {
                    (if (dense) 17.2f else 16.0f) * s
                }
                Text(
                    text = card.rank,
                    color = ink,
                    fontSize = fs.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    lineHeight = (fs * 1.02f).sp,
                    letterSpacing = if (card.rank == "10") (-0.7f * s).sp else 0.sp,
                )
                Canvas(
                    modifier = Modifier
                        .padding(top = (0.3f * s).dp)
                        .size(((if (dense) 9.6f else 8.6f) * s).dp),
                ) {
                    drawSuitPip(card.suit, ink, center, size.minDimension)
                }
                if (trump && dense) {
                    Box(
                        modifier = Modifier
                            .padding(top = (1.4f * s).dp)
                            .size(width = (7.2f * s).dp, height = (1.9f * s).dp)
                            .clip(RoundedCornerShape(50))
                            .background(CardInk.Gold),
                    )
                }
            }
            if (!dense) {
                // 大同名胜「开光」画窗
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = width * 0.385f, y = height * 0.178f)
                        .size(width = width * 0.565f, height = height * 0.560f),
                ) {
                    drawDatongCartouche(
                        kind = landmark,
                        left = 0f,
                        top = 0f,
                        w = size.width,
                        h = size.height,
                        accent = landmark.accent,
                        mid = landmark.mid,
                        gold = CardInk.Gold,
                        ink = Color(0xFFFFFBF2),
                        wash = landmark.wash,
                        stroke = size.width * 0.040f,
                    )
                }
                // 底部地标小印章（与画窗下缘留白，不压金边）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = width * 0.385f, y = height * 0.772f)
                        .width(width * 0.565f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape((2.4f * s).dp))
                            .background(ink.copy(alpha = 0.10f))
                            .border(0.7.dp, ink.copy(alpha = 0.46f), RoundedCornerShape((2.4f * s).dp))
                            .padding(horizontal = (2.6f * s).dp, vertical = (0.35f * s).dp),
                    ) {
                        Text(
                            text = landmark.seal,
                            color = ink,
                            fontSize = (6.2f * s).sp,
                            lineHeight = (6.9f * s).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                // 紧凑叠压牌面：左下竖排地标小印，叠压露出的窄条也精致
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = (3.2f * s).dp, bottom = (3.4f * s).dp)
                        .clip(RoundedCornerShape((2.2f * s).dp))
                        .background(ink.copy(alpha = 0.13f))
                        .border(0.6.dp, ink.copy(alpha = 0.50f), RoundedCornerShape((2.2f * s).dp))
                        .padding(horizontal = (1.6f * s).dp, vertical = (1.0f * s).dp),
                ) {
                    Text(
                        text = landmark.seal.chunked(1).joinToString("\n"),
                        color = ink.copy(alpha = 0.88f),
                        fontSize = (6.0f * s).sp,
                        lineHeight = (7.0f * s).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // 主牌标记：非叠压为右上角金色「主」印，叠压为索引下方金条
            if (trump && !dense) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = (1.4f * s).dp, end = (1.4f * s).dp)
                        .clip(RoundedCornerShape((2.8f * s).dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE9AE), Color(0xFFD7A244))))
                        .border(0.7.dp, Color(0xFFFFF6DA), RoundedCornerShape((2.8f * s).dp))
                        .padding(horizontal = (2.0f * s).dp, vertical = (0.15f * s).dp),
                ) {
                    Text(
                        text = "主",
                        color = CardInk.Mark,
                        fontSize = (6.4f * s).sp,
                        lineHeight = (7.2f * s).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Serif,
                    )
                }
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 1.5.dp)
                    .size(width = (22f * s).dp, height = 2.6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isJoker) Color(0xFFF6D488) else Color(0xFFB8842C)),
            )
        }
    }
}

/**
 * 出牌区 / 结算 / 复盘的小牌（0.15.0「云中四景」）：与手牌同一套画窗地标与索引布局，
 * 左侧干净索引、右侧椭圆画窗，多张叠压时不会把地标切碎。
 */
@Composable
fun MiniCardFace(
    card: Card,
    trump: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 28.dp,
    height: Dp = width * HAND_CARD_ASPECT,
) {
    val s = (width.value / 32f).coerceIn(0.62f, 1.75f)
    val shape = RoundedCornerShape((4.6f * s.coerceIn(0.80f, 1.55f)).dp)
    val isJoker = card.rank == "BJ" || card.rank == "SJ"
    val landmark = landmarkOf(card.suit)
    val ink = inkOf(card)
    val borderColor = when {
        isJoker -> Color(0xFFF3D188)
        trump -> CardInk.Gold
        else -> landmark.accent.copy(alpha = 0.50f)
    }
    val borderW = if (trump || isJoker) (1.15f * s).dp else (0.9f * s).dp
    val bg = when {
        isJoker -> Brush.verticalGradient(
            if (card.rank == "BJ") listOf(CardInk.JokerRedTop, CardInk.JokerRedBottom)
            else listOf(CardInk.JokerTealTop, CardInk.JokerTealBottom),
        )
        trump -> Brush.verticalGradient(listOf(CardInk.PaperTrumpTop, CardInk.PaperTrumpBottom))
        else -> Brush.verticalGradient(listOf(CardInk.PaperTop, CardInk.PaperBottom))
    }
    Box(
        modifier = modifier
            .shadow(2.5.dp, shape, clip = false)
            .size(width = width, height = height)
            .clip(shape)
            .background(bg)
            .border(borderW, borderColor, shape),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCardPaper(
                accent = ink,
                gold = CardInk.Gold,
                isJoker = isJoker,
                isTrump = trump,
                selected = false,
                dense = false,
                s = s,
                innerInset = 1.55f,
                spine = 1.05f,
            )
        }
        if (isJoker) {
            val gold = ink
            val kind = if (card.rank == "BJ") DatongLandmark.YUNGANG else DatongLandmark.XUANKONG
            Column(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = (1.4f * s).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (card.rank == "BJ") "大王" else "小王",
                    color = gold,
                    fontSize = (8.8f * s).sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    lineHeight = (9.4f * s).sp,
                )
                Text(
                    text = "JOKER",
                    color = gold.copy(alpha = 0.56f),
                    fontSize = (3.7f * s).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (0.5f * s).sp,
                    lineHeight = (4.1f * s).sp,
                )
            }
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = width * 0.19f, y = height * 0.39f)
                    .size(width = width * 0.62f, height = height * 0.51f),
            ) {
                drawDatongCartouche(
                    kind = kind,
                    left = 0f,
                    top = 0f,
                    w = size.width,
                    h = size.height,
                    accent = if (card.rank == "BJ") Color(0xFFFFDA92) else Color(0xFFEDF8F6),
                    mid = if (card.rank == "BJ") Color(0xFFE0AE58) else Color(0xFFB8DBD6),
                    gold = if (card.rank == "BJ") Color(0xFFFFF3CC) else Color(0xFFFFFFFF),
                    ink = if (card.rank == "BJ") CardInk.JokerRedBottom else CardInk.JokerTealBottom,
                    wash = Color.Transparent,
                    stroke = size.width * 0.046f,
                    background = if (card.rank == "BJ") Color(0xFF55121A) else Color(0xFF0D2A31),
                )
            }
        } else {
            // 左上索引
            Column(
                modifier = Modifier.align(Alignment.TopStart).padding(start = (2.4f * s).dp, top = (1.0f * s).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val fs = if (card.rank == "10") 8.8f * s else 10.8f * s
                Text(
                    text = card.rank,
                    color = ink,
                    fontSize = fs.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    lineHeight = (fs * 1.02f).sp,
                    letterSpacing = if (card.rank == "10") (-0.5f * s).sp else 0.sp,
                )
                Canvas(
                    modifier = Modifier
                        .padding(top = (0.2f * s).dp)
                        .size((6.2f * s).dp),
                ) {
                    drawSuitPip(card.suit, ink, center, size.minDimension)
                }
            }
            // 开光画窗
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = width * 0.365f, y = height * 0.170f)
                    .size(width = width * 0.575f, height = height * 0.725f),
            ) {
                drawDatongCartouche(
                    kind = landmark,
                    left = 0f,
                    top = 0f,
                    w = size.width,
                    h = size.height,
                    accent = landmark.accent,
                    mid = landmark.mid,
                    gold = CardInk.Gold,
                    ink = Color(0xFFFFFBF2),
                    wash = landmark.wash,
                    stroke = size.width * 0.046f,
                )
            }
            if (trump) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = (1.4f * s).dp, end = (1.4f * s).dp)
                        .size((4.0f * s).dp)
                        .clip(RoundedCornerShape(50))
                        .background(CardInk.Gold)
                        .border(0.6.dp, Color(0xFFFFF1C6), RoundedCornerShape(50)),
                )
            }
        }
    }
}

/** 结算页/规则页/弹窗里展示的正面牌：34dp 宽的小牌（与出牌区同一套「云中四景」牌面） */
@Composable
fun DisplayCardFace(card: Card, trump: Boolean, modifier: Modifier = Modifier) {
    MiniCardFace(card, trump, modifier = modifier, width = 34.dp)
}

/** 极小的牌背（对家/上下家剩牌徽章用）：墨绿漆底 + 金线菱格 + 中心方胜 */
@Composable
internal fun MiniCardBack(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width, height)) {
        drawDatongCardBack(0f, 0f, size.width, size.height)
    }
}