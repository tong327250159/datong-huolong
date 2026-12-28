package com.datong.huolong.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance

/**
 * 0.15.0「云中四景」大同文旅扑克牌美术（纯矢量绘制，不依赖位图资源）：
 * 四门花色各对应一处大同名胜，作为牌面中央「开光」椭圆画窗里的主图——
 * ♠ 云冈石窟（墨青）、♥ 悬空寺（朱砂）、♦ 九龙壁（琥珀）、♣ 大同古城（松绿）。
 * 只服务观感，不参与任何规则判定。
 */
internal enum class DatongLandmark(
    val suit: String,
    val seal: String,
    val fullName: String,
    val accent: Color,
    val mid: Color,
    val wash: Color,
) {
    YUNGANG("S", "云冈", "云冈石窟", Color(0xFF1C463F), Color(0xFF3C7A6E), Color(0xFFE4F1EC)),
    XUANKONG("H", "悬空", "悬空寺", Color(0xFFB0352C), Color(0xFFD56A50), Color(0xFFFBE7DE)),
    JIULONG("D", "九龙", "九龙壁", Color(0xFFA65E18), Color(0xFFD3963E), Color(0xFFFBEBCF)),
    GUCHENG("C", "古城", "大同古城", Color(0xFF26593F), Color(0xFF4C8A64), Color(0xFFE4F0E5)),
}

internal fun landmarkOf(suit: String): DatongLandmark = when (suit) {
    "S" -> DatongLandmark.YUNGANG
    "H" -> DatongLandmark.XUANKONG
    "D" -> DatongLandmark.JIULONG
    else -> DatongLandmark.GUCHENG
}

internal val CardGold = Color(0xFFC1913F)
internal val CardGoldBright = Color(0xFFF2D080)

/** 牌面花色矢量符号（比字体字符更饱满、缩放不糊） */
internal fun DrawScope.drawSuitPip(suit: String, color: Color, center: Offset, size: Float) {
    val r = size / 2f
    val cx = center.x
    val cy = center.y
    when (suit) {
        "H" -> {
            val p = Path().apply {
                moveTo(cx, cy + r * 0.98f)
                cubicTo(cx - r * 1.65f, cy - r * 0.02f, cx - r * 0.92f, cy - r * 1.05f, cx, cy - r * 0.30f)
                cubicTo(cx + r * 0.92f, cy - r * 1.05f, cx + r * 1.65f, cy - r * 0.02f, cx, cy + r * 0.98f)
                close()
            }
            drawPath(p, color)
        }
        "D" -> {
            val p = Path().apply {
                moveTo(cx, cy - r * 1.02f)
                lineTo(cx + r * 0.80f, cy)
                lineTo(cx, cy + r * 1.02f)
                lineTo(cx - r * 0.80f, cy)
                close()
            }
            drawPath(p, color)
        }
        "S" -> {
            val p = Path().apply {
                moveTo(cx, cy - r * 1.02f)
                cubicTo(cx + r * 0.22f, cy - r * 0.56f, cx + r * 1.10f, cy - r * 0.22f, cx + r * 0.86f, cy + r * 0.36f)
                cubicTo(cx + r * 0.68f, cy + r * 0.74f, cx + r * 0.20f, cy + r * 0.66f, cx + r * 0.09f, cy + r * 0.46f)
                lineTo(cx + r * 0.30f, cy + r * 1.02f)
                lineTo(cx - r * 0.30f, cy + r * 1.02f)
                lineTo(cx - r * 0.09f, cy + r * 0.46f)
                cubicTo(cx - r * 0.20f, cy + r * 0.66f, cx - r * 0.68f, cy + r * 0.74f, cx - r * 0.86f, cy + r * 0.36f)
                cubicTo(cx - r * 1.10f, cy - r * 0.22f, cx - r * 0.22f, cy - r * 0.56f, cx, cy - r * 1.02f)
                close()
            }
            drawPath(p, color)
        }
        else -> {
            // 梅花：三瓣 + 花茎
            drawCircle(color, r * 0.48f, Offset(cx, cy - r * 0.46f))
            drawCircle(color, r * 0.50f, Offset(cx - r * 0.47f, cy + r * 0.16f))
            drawCircle(color, r * 0.50f, Offset(cx + r * 0.47f, cy + r * 0.16f))
            val stem = Path().apply {
                moveTo(cx + r * 0.12f, cy + r * 0.18f)
                lineTo(cx + r * 0.40f, cy + r * 1.02f)
                lineTo(cx - r * 0.34f, cy + r * 1.02f)
                lineTo(cx - r * 0.12f, cy + r * 0.24f)
                close()
            }
            drawPath(stem, color)
        }
    }
}

/**
 * 在 [left, top, w, h] 内画一扇「开光」椭圆画窗：椭圆底 + 大同名胜场景 + 双线金边。
 * 标准花色牌传花色配色；王卡可传金色系（[background] 指定底色）得到鎏金剪影效果。
 */
internal fun DrawScope.drawDatongCartouche(
    kind: DatongLandmark,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    accent: Color = kind.accent,
    mid: Color = kind.mid,
    gold: Color = CardGold,
    ink: Color = Color(0xFFFFFBF0),
    wash: Color = kind.wash,
    stroke: Float = w * 0.045f,
    background: Color? = null,
) {
    if (w <= 0f || h <= 0f) return
    val rr = CornerRadius(w * 0.47f, w * 0.47f)
    val outline = Path().apply { addRoundRect(RoundRect(Rect(left, top, left + w, top + h), rr)) }
    clipPath(outline) {
        if (background != null) {
            drawRect(background, Offset(left, top), Size(w, h))
        } else {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFFEF9), wash),
                    startY = top,
                    endY = top + h,
                ),
                Offset(left, top),
                Size(w, h),
            )
        }
        drawLandmarkScene(kind, left, top, w, h, accent, mid, gold, ink)
    }
    drawPath(outline, gold.copy(alpha = 0.88f), style = Stroke(stroke))
    val inset = stroke * 1.55f
    if (w - inset * 2f > 0f && h - inset * 2f > 0f) {
        val inner = Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(left + inset, top + inset, left + w - inset, top + h - inset),
                    CornerRadius((w - inset * 2f) * 0.47f, (w - inset * 2f) * 0.47f),
                ),
            )
        }
        drawPath(inner, gold.copy(alpha = 0.36f), style = Stroke(stroke * 0.34f))
    }
}

private fun DrawScope.drawLandmarkScene(
    kind: DatongLandmark,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    accent: Color,
    mid: Color,
    gold: Color,
    ink: Color,
) {
    when (kind) {
        DatongLandmark.YUNGANG -> sceneYungang(left, top, w, h, accent, mid, gold, ink)
        DatongLandmark.XUANKONG -> sceneXuankong(left, top, w, h, accent, mid, gold, ink)
        DatongLandmark.JIULONG -> sceneJiulong(left, top, w, h, accent, mid, gold, ink)
        DatongLandmark.GUCHENG -> sceneGucheng(left, top, w, h, accent, mid, gold, ink)
    }
}

/** 小祥云纹（两卷云头 + 云尾） */
private fun DrawScope.drawCloud(color: Color, c: Offset, r: Float) {
    val sw = Stroke(r * 0.26f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawArc(color, 170f, 190f, false, Offset(c.x - r * 1.05f, c.y - r * 0.45f), Size(r * 0.95f, r * 0.95f), style = sw)
    drawArc(color, 185f, 170f, false, Offset(c.x - r * 0.25f, c.y - r * 0.90f), Size(r * 0.90f, r * 0.90f), style = sw)
    drawPath(
        Path().apply {
            moveTo(c.x - r * 1.15f, c.y + r * 0.35f)
            quadraticTo(c.x - r * 0.10f, c.y + r * 0.02f, c.x + r * 1.15f, c.y + r * 0.36f)
        },
        color,
        style = sw,
    )
}

/** 中式飞檐屋顶（用于悬空寺与古城城楼）：两端起翘，檐口一条金线 */
private fun DrawScope.drawChineseRoof(
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    cx: Float,
    baseY: Float,
    halfWNorm: Float,
    roofHNorm: Float,
    color: Color,
    gold: Color,
) {
    val cxp = left + cx * w
    val yb = top + baseY * h
    val hw = halfWNorm * w
    val rh = roofHNorm * h
    val p = Path().apply {
        moveTo(cxp - hw * 1.18f, yb - rh * 0.10f)
        quadraticTo(cxp - hw * 1.08f, yb + rh * 0.12f, cxp - hw * 0.70f, yb + rh * 0.02f)
        lineTo(cxp - hw * 0.58f, yb - rh * 0.30f)
        quadraticTo(cxp - hw * 0.30f, yb - rh * 0.68f, cxp, yb - rh)
        quadraticTo(cxp + hw * 0.30f, yb - rh * 0.68f, cxp + hw * 0.58f, yb - rh * 0.30f)
        lineTo(cxp + hw * 0.70f, yb + rh * 0.02f)
        quadraticTo(cxp + hw * 1.08f, yb + rh * 0.12f, cxp + hw * 1.18f, yb - rh * 0.10f)
        lineTo(cxp + hw * 0.86f, yb + rh * 0.12f)
        lineTo(cxp - hw * 0.86f, yb + rh * 0.12f)
        close()
    }
    drawPath(p, color)
    drawLine(
        gold.copy(alpha = 0.90f),
        Offset(cxp - hw * 0.86f, yb + rh * 0.09f),
        Offset(cxp + hw * 0.86f, yb + rh * 0.09f),
        strokeWidth = w * 0.016f,
        cap = StrokeCap.Round,
    )
    drawLine(
        gold.copy(alpha = 0.55f),
        Offset(cxp - hw * 0.34f, yb - rh * 0.52f),
        Offset(cxp + hw * 0.34f, yb - rh * 0.52f),
        strokeWidth = w * 0.012f,
        cap = StrokeCap.Round,
    )
}

/** 悬空寺的贴崖楼阁：飞檐 + 木柱 + 细长立柱撑到崖下 */
private fun DrawScope.drawHangingPavilion(
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    cx: Float,
    baseY: Float,
    pw: Float,
    sh: Float,
    roofColor: Color,
    wallColor: Color,
    trim: Color,
    ink: Color,
) {
    val cxp = left + cx * w
    val baseP = top + baseY * h
    val halfW = pw * w / 2f
    val bodyTop = baseP - sh * h * 0.50f
    val foot = baseP + sh * h * 1.10f
    // 支撑立柱（「悬空」的关键）
    listOf(-0.74f, -0.26f, 0.26f, 0.74f).forEach { f ->
        drawLine(
            trim.copy(alpha = 0.92f),
            Offset(cxp + halfW * f * 0.72f, baseP - h * 0.004f),
            Offset(cxp + halfW * f, foot),
            strokeWidth = w * 0.020f,
            cap = StrokeCap.Round,
        )
    }
    // 斜撑入崖
    drawLine(trim.copy(alpha = 0.65f), Offset(cxp + halfW * 0.55f, baseP), Offset(cxp + halfW * 1.35f, baseP - sh * h * 0.18f), strokeWidth = w * 0.016f, cap = StrokeCap.Round)
    // 楼身
    val bodyW = halfW * 1.36f
    drawRect(wallColor, Offset(cxp - bodyW / 2f, bodyTop), Size(bodyW, baseP - bodyTop))
    // 木柱窗格
    listOf(-0.32f, 0f, 0.32f).forEach { f ->
        drawLine(
            roofColor.copy(alpha = 0.55f),
            Offset(cxp + bodyW * f, bodyTop + h * 0.012f),
            Offset(cxp + bodyW * f, baseP - h * 0.010f),
            strokeWidth = w * 0.016f,
            cap = StrokeCap.Round,
        )
    }
    // 飞檐屋顶
    drawChineseRoof(
        left, top, w, h,
        cx = cx,
        baseY = baseY - sh * 0.045f,
        halfWNorm = pw * 0.58f,
        roofHNorm = sh * 0.46f,
        color = roofColor,
        gold = trim,
    )
    // 檐下小栏杆
    drawLine(trim.copy(alpha = 0.8f), Offset(cxp - halfW * 0.62f, baseP - h * 0.004f), Offset(cxp + halfW * 0.62f, baseP - h * 0.004f), strokeWidth = w * 0.018f, cap = StrokeCap.Round)
}

/** 0.15.0：小尺寸下以深色剪影 + 金色佛光保证识别度（佛龛拱、大佛坐像、莲座、双侧胁侍） */
private fun DrawScope.sceneYungang(l: Float, t: Float, w: Float, h: Float, accent: Color, mid: Color, gold: Color, ink: Color) {
    fun X(v: Float) = l + v * w
    fun Y(v: Float) = t + v * h
    // 远山
    drawPath(
        Path().apply {
            moveTo(X(0f), Y(.82f))
            quadraticTo(X(.24f), Y(.70f), X(.50f), Y(.76f))
            quadraticTo(X(.76f), Y(.68f), X(1f), Y(.78f))
            lineTo(X(1f), Y(1f))
            lineTo(X(0f), Y(1f))
            close()
        },
        accent.copy(alpha = 0.10f),
    )
    // 佛龛拱
    val arch = Path().apply {
        moveTo(X(.11f), Y(.91f))
        lineTo(X(.11f), Y(.44f))
        cubicTo(X(.11f), Y(.24f), X(.29f), Y(.12f), X(.50f), Y(.12f))
        cubicTo(X(.71f), Y(.12f), X(.89f), Y(.24f), X(.89f), Y(.44f))
        lineTo(X(.89f), Y(.91f))
        close()
    }
    drawPath(arch, accent.copy(alpha = 0.10f))
    drawPath(arch, accent.copy(alpha = 0.58f), style = Stroke(w * 0.040f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // 佛光双环 + 光晕
    val halo = Offset(X(.50f), Y(.375f))
    drawCircle(gold.copy(alpha = 0.20f), w * 0.215f, halo)
    drawCircle(gold.copy(alpha = 0.95f), w * 0.245f, halo, style = Stroke(w * 0.032f))
    drawCircle(gold.copy(alpha = 0.55f), w * 0.205f, halo, style = Stroke(w * 0.016f))
    // 两侧胁侍剪影
    listOf(.235f, .765f).forEach { px ->
        drawCircle(accent.copy(alpha = 0.55f), w * 0.042f, Offset(X(px), Y(.585f)))
        drawRoundRect(
            accent.copy(alpha = 0.50f),
            Offset(X(px) - w * .055f, Y(.625f)),
            Size(w * .110f, h * .190f),
            CornerRadius(w * .055f, w * .055f),
        )
    }
    // 莲座
    drawOval(accent.copy(alpha = 0.95f), Offset(X(.235f), Y(.815f)), Size(w * .53f, h * .065f))
    // 结跏趺坐大佛剪影
    drawPath(
        Path().apply {
            moveTo(X(.25f), Y(.862f))
            cubicTo(X(.255f), Y(.70f), X(.335f), Y(.575f), X(.42f), Y(.545f))
            quadraticTo(X(.50f), Y(.525f), X(.58f), Y(.545f))
            cubicTo(X(.665f), Y(.575f), X(.745f), Y(.70f), X(.75f), Y(.862f))
            close()
        },
        Brush.verticalGradient(listOf(mid, accent), startY = Y(.53f), endY = Y(.87f)),
    )
    // 颈部与头、肉髻、长耳
    drawRect(accent, Offset(X(.455f), Y(.445f)), Size(w * .09f, h * .085f))
    drawCircle(accent, w * 0.108f, Offset(X(.50f), Y(.372f)))
    drawCircle(accent, w * 0.044f, Offset(X(.50f), Y(.298f)))
    drawOval(accent, Offset(X(.374f), Y(.348f)), Size(w * .040f, h * .075f))
    drawOval(accent, Offset(X(.586f), Y(.348f)), Size(w * .040f, h * .075f))
    // 白毫
    drawCircle(gold, w * 0.017f, Offset(X(.50f), Y(.352f)))
    // 袈裟领口与刻线（浅色线 / 漆底线在金色剪影上勾出衣纹）
    val fold = ink
    drawPath(Path().apply { moveTo(X(.412f), Y(.565f)); quadraticTo(X(.50f), Y(.655f), X(.588f), Y(.565f)) }, fold.copy(alpha = 0.72f), style = Stroke(w * 0.026f, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(X(.305f), Y(.72f)); quadraticTo(X(.39f), Y(.735f), X(.46f), Y(.80f)) }, fold.copy(alpha = 0.64f), style = Stroke(w * 0.024f, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(X(.695f), Y(.72f)); quadraticTo(X(.61f), Y(.735f), X(.54f), Y(.80f)) }, fold.copy(alpha = 0.64f), style = Stroke(w * 0.024f, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(X(.50f), Y(.655f)); lineTo(X(.50f), Y(.80f)) }, fold.copy(alpha = 0.46f), style = Stroke(w * 0.020f, cap = StrokeCap.Round))
    // 禅定印双手
    drawOval(fold.copy(alpha = 0.82f), Offset(X(.415f), Y(.745f)), Size(w * .17f, h * .046f))
    // 仰莲瓣
    listOf(.29f, .395f, .50f, .605f, .71f).forEach { px ->
        drawArc(gold.copy(alpha = 0.85f), 205f, 130f, false, Offset(X(px) - w * .048f, Y(.818f)), Size(w * .096f, h * .045f), style = Stroke(w * 0.017f, cap = StrokeCap.Round))
    }
    // 祥云
    drawCloud(gold.copy(alpha = 0.65f), Offset(X(.235f), Y(.235f)), w * .085f)
    drawCloud(gold.copy(alpha = 0.55f), Offset(X(.775f), Y(.205f)), w * .075f)
}

/** 0.15.0：朱砂飞檐楼阁 + 暖褐崖壁 + 落日，三层楼阁逐层放大、立柱斜撑清晰可辨 */
private fun DrawScope.sceneXuankong(l: Float, t: Float, w: Float, h: Float, accent: Color, mid: Color, gold: Color, ink: Color) {
    fun X(v: Float) = l + v * w
    fun Y(v: Float) = t + v * h
    val dark = ink.luminance() < 0.35f
    // 落日与云气
    drawCircle(Color(0xFFE9A06A).copy(alpha = if (dark) 0.30f else 0.52f), w * 0.115f, Offset(X(.235f), Y(.215f)))
    drawCloud(gold.copy(alpha = if (dark) 0.60f else 0.70f), Offset(X(.23f), Y(.335f)), w * .075f)
    drawCloud(gold.copy(alpha = if (dark) 0.45f else 0.55f), Offset(X(.245f), Y(.585f)), w * .068f)
    // 远山
    drawPath(
        Path().apply {
            moveTo(X(0f), Y(.80f))
            quadraticTo(X(.22f), Y(.68f), X(.46f), Y(.78f))
            lineTo(X(.46f), Y(1f))
            lineTo(X(0f), Y(1f))
            close()
        },
        accent.copy(alpha = 0.12f),
    )
    // 右侧悬崖（标准牌用暖褐崖壁衬托朱砂楼阁；王卡金线剪影模式只留淡金轮廓）
    val cliff = Path().apply {
        moveTo(X(1.04f), Y(-.03f))
        lineTo(X(.70f), Y(.02f))
        lineTo(X(.60f), Y(.17f))
        lineTo(X(.67f), Y(.34f))
        lineTo(X(.57f), Y(.52f))
        lineTo(X(.64f), Y(.68f))
        lineTo(X(.53f), Y(.97f))
        lineTo(X(1.04f), Y(1.04f))
        close()
    }
    if (dark) {
        drawPath(cliff, accent.copy(alpha = 0.20f))
        drawPath(cliff, gold.copy(alpha = 0.58f), style = Stroke(w * 0.028f, join = StrokeJoin.Round))
    } else {
        drawPath(cliff, Brush.verticalGradient(listOf(Color(0xFF7B5548), Color(0xFFB08A76)), startY = Y(.02f), endY = Y(1f)))
        drawPath(cliff, Color(0xFF5E3E33).copy(alpha = 0.40f), style = Stroke(w * 0.024f, join = StrokeJoin.Round))
        // 崖壁皴线
        drawPath(Path().apply { moveTo(X(.78f), Y(.10f)); lineTo(X(.73f), Y(.34f)); lineTo(X(.79f), Y(.54f)); lineTo(X(.71f), Y(.82f)) }, Color(0xFF5E3E33).copy(alpha = 0.35f), style = Stroke(w * 0.018f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(X(.90f), Y(.09f)); lineTo(X(.86f), Y(.30f)); lineTo(X(.91f), Y(.52f)) }, Color(0xFF5E3E33).copy(alpha = 0.30f), style = Stroke(w * 0.015f, cap = StrokeCap.Round))
    }
    // 三层楼阁：下大上小，逐层错落贴崖
    val roofColor = if (dark) accent else Color(0xFF9C2B23)
    val trim = gold
    drawHangingPavilion(l, t, w, h, cx = .625f, baseY = .315f, pw = .28f, sh = .150f, roofColor = roofColor, wallColor = ink, trim = trim, ink = ink)
    drawHangingPavilion(l, t, w, h, cx = .555f, baseY = .510f, pw = .35f, sh = .165f, roofColor = roofColor, wallColor = ink, trim = trim, ink = ink)
    drawHangingPavilion(l, t, w, h, cx = .480f, baseY = .715f, pw = .43f, sh = .175f, roofColor = roofColor, wallColor = ink, trim = trim, ink = ink)
}

/** 0.15.0：深琥珀琉璃壁身 + 亮金蟠龙，强化金与暗底对比，小尺寸一眼看出「九龙壁」 */
private fun DrawScope.sceneJiulong(l: Float, t: Float, w: Float, h: Float, accent: Color, mid: Color, gold: Color, ink: Color) {
    fun X(v: Float) = l + v * w
    fun Y(v: Float) = t + v * h
    val bright = Color(0xFFF8DE94)
    // 背景流云
    drawCloud(accent.copy(alpha = 0.12f), Offset(X(.22f), Y(.135f)), w * .075f)
    drawCloud(accent.copy(alpha = 0.10f), Offset(X(.80f), Y(.125f)), w * .065f)
    // 琉璃瓦顶
    val ridgeY = .200f
    val eaveY = .345f
    drawPath(
        Path().apply {
            moveTo(X(.03f), Y(.295f))
            quadraticTo(X(.13f), Y(.285f), X(.23f), Y(ridgeY))
            lineTo(X(.77f), Y(ridgeY))
            quadraticTo(X(.87f), Y(.285f), X(.97f), Y(.295f))
            lineTo(X(.90f), Y(eaveY))
            quadraticTo(X(.50f), Y(.365f), X(.10f), Y(eaveY))
            close()
        },
        Brush.verticalGradient(listOf(mid, accent), startY = Y(.20f), endY = Y(.36f)),
    )
    // 瓦楞
    for (i in 0..8) {
        val fx = .21f + i * .0725f
        drawLine(Color(0xFF5C2B08).copy(alpha = 0.32f), Offset(X(fx), Y(.225f)), Offset(X(fx), Y(.328f)), strokeWidth = w * 0.018f, cap = StrokeCap.Round)
    }
    // 正脊金线与鸱吻
    drawLine(bright, Offset(X(.23f), Y(ridgeY)), Offset(X(.77f), Y(ridgeY)), strokeWidth = w * 0.034f, cap = StrokeCap.Round)
    drawArc(bright, 250f, 175f, false, Offset(X(.185f) - w * .052f, Y(.175f)), Size(w * .104f, w * .095f), style = Stroke(w * 0.026f, cap = StrokeCap.Round))
    drawArc(bright, 115f, 175f, false, Offset(X(.815f) - w * .052f, Y(.175f)), Size(w * .104f, w * .095f), style = Stroke(w * 0.026f, cap = StrokeCap.Round))
    // 影壁墙身：深琥珀釉面
    val wall = Path().apply {
        addRoundRect(RoundRect(Rect(X(.09f), Y(.350f), X(.91f), Y(.800f)), CornerRadius(w * .05f, w * .05f)))
    }
    drawPath(wall, Brush.verticalGradient(listOf(Color(0xFF6B3208), Color(0xFF9A5516)), startY = Y(.35f), endY = Y(.80f)))
    drawPath(wall, bright.copy(alpha = 0.90f), style = Stroke(w * 0.026f))
    // 壁心金框
    val inner = Path().apply {
        addRoundRect(RoundRect(Rect(X(.135f), Y(.385f), X(.865f), Y(.765f)), CornerRadius(w * .035f, w * .035f)))
    }
    drawPath(inner, bright.copy(alpha = 0.72f), style = Stroke(w * 0.020f))
    // 金色蟠龙：S 形龙身 + 龙首 + 角须爪 + 火焰宝珠
    drawPath(
        Path().apply {
            moveTo(X(.255f), Y(.635f))
            cubicTo(X(.325f), Y(.455f), X(.47f), Y(.495f), X(.475f), Y(.625f))
            cubicTo(X(.48f), Y(.765f), X(.665f), Y(.755f), X(.69f), Y(.605f))
            cubicTo(X(.705f), Y(.51f), X(.61f), Y(.47f), X(.565f), Y(.545f))
        },
        bright,
        style = Stroke(w * 0.078f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    // 龙首
    drawCircle(bright, w * 0.075f, Offset(X(.258f), Y(.602f)))
    drawCircle(Color(0xFF6B3208), w * 0.022f, Offset(X(.238f), Y(.590f)))
    // 龙角
    drawLine(bright, Offset(X(.252f), Y(.548f)), Offset(X(.205f), Y(.472f)), strokeWidth = w * 0.028f, cap = StrokeCap.Round)
    drawLine(bright, Offset(X(.286f), Y(.542f)), Offset(X(.300f), Y(.462f)), strokeWidth = w * 0.026f, cap = StrokeCap.Round)
    // 龙须
    drawPath(Path().apply { moveTo(X(.205f), Y(.605f)); quadraticTo(X(.150f), Y(.625f), X(.135f), Y(.690f)) }, bright, style = Stroke(w * 0.022f, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(X(.210f), Y(.640f)); quadraticTo(X(.165f), Y(.690f), X(.180f), Y(.748f)) }, bright, style = Stroke(w * 0.022f, cap = StrokeCap.Round))
    // 龙爪
    listOf(
        Offset(X(.592f), Y(.742f)) to Offset(X(.565f), Y(.792f)),
        Offset(X(.592f), Y(.742f)) to Offset(X(.625f), Y(.790f)),
        Offset(X(.585f), Y(.728f)) to Offset(X(.532f), Y(.752f)),
    ).forEach { (a, b) -> drawLine(bright, a, b, strokeWidth = w * 0.026f, cap = StrokeCap.Round) }
    // 火焰宝珠：双层光环
    drawCircle(bright.copy(alpha = 0.28f), w * 0.085f, Offset(X(.825f), Y(.500f)))
    drawCircle(bright, w * 0.050f, Offset(X(.825f), Y(.500f)))
    drawCircle(Color(0xFF9A5516), w * 0.020f, Offset(X(.825f), Y(.500f)))
    drawCloud(bright.copy(alpha = 0.62f), Offset(X(.775f), Y(.705f)), w * .060f)
    drawCloud(bright.copy(alpha = 0.48f), Offset(X(.305f), Y(.455f)), w * .055f)
    // 须弥座
    drawRect(Color(0xFF5A2A07), Offset(X(.05f), Y(.805f)), Size(w * .90f, h * .105f))
    drawRect(bright.copy(alpha = 0.88f), Offset(X(.05f), Y(.805f)), Size(w * .90f, h * .105f), style = Stroke(w * 0.024f))
    for (i in 0..5) {
        val xx = .14f + i * .148f
        drawRect(bright.copy(alpha = 0.60f), Offset(X(xx), Y(.840f)), Size(w * .070f, h * .032f))
    }
}

/** ♣ 大同古城：明月、城墙垛口、城门洞、重檐城楼与五层雁塔 */
private fun DrawScope.sceneGucheng(l: Float, t: Float, w: Float, h: Float, accent: Color, mid: Color, gold: Color, ink: Color) {
    fun X(v: Float) = l + v * w
    fun Y(v: Float) = t + v * h
    val deep = Color(0xFF173B2C)
    // 云中明月
    drawCircle(gold.copy(alpha = 0.30f), w * 0.122f, Offset(X(.25f), Y(.20f)))
    drawCircle(gold.copy(alpha = 0.72f), w * 0.122f, Offset(X(.25f), Y(.20f)), style = Stroke(w * 0.022f))
    // 远山
    drawPath(
        Path().apply {
            moveTo(X(0f), Y(.62f))
            quadraticTo(X(.22f), Y(.50f), X(.44f), Y(.60f))
            quadraticTo(X(.70f), Y(.48f), X(1f), Y(.58f))
            lineTo(X(1f), Y(1f))
            lineTo(X(0f), Y(1f))
            close()
        },
        accent.copy(alpha = 0.12f),
    )
    // 五层雁塔（右侧）
    val cx = .665f
    val tierH = .082f
    for (i in 0..4) {
        val bw = .275f - i * .033f
        val bodyW = bw * .62f
        val yb = .745f - i * tierH
        val yt = yb - tierH
        drawRect(accent, Offset(X(cx - bodyW / 2f), Y(yt + tierH * .28f)), Size(w * bodyW, h * tierH * .74f))
        val roof = Path().apply {
            moveTo(X(cx - bw * .62f), Y(yt + tierH * .42f))
            quadraticTo(X(cx - bw * .38f), Y(yt + tierH * .34f), X(cx - bw * .34f), Y(yt + tierH * .12f))
            lineTo(X(cx + bw * .34f), Y(yt + tierH * .12f))
            quadraticTo(X(cx + bw * .38f), Y(yt + tierH * .34f), X(cx + bw * .62f), Y(yt + tierH * .42f))
            lineTo(X(cx + bw * .44f), Y(yt + tierH * .48f))
            lineTo(X(cx - bw * .44f), Y(yt + tierH * .48f))
            close()
        }
        drawPath(roof, accent.copy(alpha = 0.96f))
        drawLine(gold.copy(alpha = 0.85f), Offset(X(cx - bw * .42f), Y(yt + tierH * .47f)), Offset(X(cx + bw * .42f), Y(yt + tierH * .47f)), strokeWidth = w * 0.015f, cap = StrokeCap.Round)
        drawLine(mid.copy(alpha = 0.95f), Offset(X(cx), Y(yt + tierH * .52f)), Offset(X(cx), Y(yt + tierH * .86f)), strokeWidth = w * 0.026f, cap = StrokeCap.Round)
    }
    val topY = .745f - 5 * tierH
    drawLine(accent, Offset(X(cx), Y(topY + .035f)), Offset(X(cx), Y(topY - .055f)), strokeWidth = w * 0.028f, cap = StrokeCap.Round)
    drawCircle(gold, w * 0.026f, Offset(X(cx), Y(topY - .068f)))
    // 城墙
    drawRect(Brush.verticalGradient(listOf(accent, deep), startY = Y(.70f), endY = Y(.93f)), Offset(X(.04f), Y(.70f)), Size(w * .92f, h * .21f))
    // 垛口
    for (i in 0..6) {
        val bx = .07f + i * .128f
        drawRect(accent, Offset(X(bx), Y(.655f)), Size(w * .072f, h * .055f))
    }
    // 城台与城门洞
    val gx = .40f
    drawRect(Brush.verticalGradient(listOf(accent, deep), startY = Y(.56f), endY = Y(.71f)), Offset(X(gx - .155f), Y(.56f)), Size(w * .31f, h * .15f))
    val gate = Path().apply {
        moveTo(X(gx - .055f), Y(.93f))
        lineTo(X(gx - .055f), Y(.825f))
        quadraticTo(X(gx - .055f), Y(.785f), X(gx), Y(.785f))
        quadraticTo(X(gx + .055f), Y(.785f), X(gx + .055f), Y(.825f))
        lineTo(X(gx + .055f), Y(.93f))
        close()
    }
    drawPath(gate, gold.copy(alpha = 0.90f))
    drawPath(gate, deep.copy(alpha = 0.55f), style = Stroke(w * 0.016f))
    // 重檐城楼
    drawChineseRoof(l, t, w, h, cx = gx, baseY = .575f, halfWNorm = .195f, roofHNorm = .080f, color = accent, gold = gold)
    drawRect(accent, Offset(X(gx - .115f), Y(.505f)), Size(w * .23f, h * .058f))
    drawChineseRoof(l, t, w, h, cx = gx, baseY = .515f, halfWNorm = .150f, roofHNorm = .070f, color = accent, gold = gold)
    drawRect(mid, Offset(X(gx - .060f), Y(.548f)), Size(w * .12f, h * .018f))
    // 墙基线
    drawLine(gold.copy(alpha = 0.60f), Offset(X(.04f), Y(.93f)), Offset(X(.96f), Y(.93f)), strokeWidth = w * 0.022f, cap = StrokeCap.Round)
    // 云气
    drawCloud(gold.copy(alpha = 0.50f), Offset(X(.23f), Y(.355f)), w * .065f)
}

/** 牌背：墨绿漆底 + 金线菱格 + 中心方胜（用于对家/上下家剩牌小牌背等） */
internal fun DrawScope.drawDatongCardBack(left: Float, top: Float, w: Float, h: Float) {
    if (w <= 0f || h <= 0f) return
    val rr = CornerRadius(w * 0.16f, w * 0.16f)
    val outline = Path().apply { addRoundRect(RoundRect(Rect(left, top, left + w, top + h), rr)) }
    clipPath(outline) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF235E49), Color(0xFF0C2E23)), startY = top, endY = top + h),
            Offset(left, top),
            Size(w, h),
        )
        val step = w * 0.30f
        var d = -h
        while (d < w + h) {
            drawLine(Color(0x2EE8C176), Offset(left + d, top), Offset(left + d + h, top + h), strokeWidth = w * 0.035f)
            drawLine(Color(0x2EE8C176), Offset(left + d + h, top), Offset(left + d, top + h), strokeWidth = w * 0.035f)
            d += step
        }
        drawRoundRect(
            Color(0xFFE8C176),
            Offset(left + w * 0.13f, top + w * 0.13f),
            Size(w * 0.74f, h - w * 0.26f),
            CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(w * 0.055f),
        )
        val cx = left + w / 2f
        val cy = top + h / 2f
        val d1 = w * 0.24f
        val diamond = Path().apply {
            moveTo(cx, cy - d1)
            lineTo(cx + d1 * 0.82f, cy)
            lineTo(cx, cy + d1)
            lineTo(cx - d1 * 0.82f, cy)
            close()
        }
        drawPath(diamond, Color(0xFFF3D082), style = Stroke(w * 0.06f))
        drawCircle(Color(0xFFF3D082), w * 0.075f, Offset(cx, cy))
    }
}