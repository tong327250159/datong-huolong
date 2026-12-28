package com.datong.huolong.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datong.huolong.data.CounterGrid
import com.datong.huolong.data.counterLevelLabel

/**
 * 0.12.0 学「欢乐斗地主」桌面版的三件视觉语言（纯展示，不参与任何规则判定）：
 * ① [GoldAlarmClock] 金色 3D 小闹钟倒计时（圆金表盘 + 双铃 + 提手 + 底脚，≤5 秒变红）；
 * ② [drawJinbeiDusk] 牌桌上沿的晋北黄昏天际线（暖霞 + 落日光斑 + 远山 + 古城墙/城楼/雁塔剪影）；
 * ③ [CounterStrip] 牌桌左上角半透明紧凑记牌条（点数 + 剩余张数，0 灰显，点一下打开完整记牌器）。
 */
@Composable
internal fun GoldAlarmClock(remain: Int, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val danger = remain in 1..5
    val rim = if (danger) Color(0xFF7C1D18) else Color(0xFF8A5A16)
    val bell = if (danger) Color(0xFFE8685E) else Color(0xFFFFD36B)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.56f
            val r = w * 0.33f
            val bellR = w * 0.14f
            // 双铃
            drawCircle(bell, bellR, Offset(cx - r * 0.86f, cy - r * 0.88f))
            drawCircle(rim, bellR, Offset(cx - r * 0.86f, cy - r * 0.88f), style = Stroke(w * 0.04f))
            drawCircle(bell, bellR, Offset(cx + r * 0.86f, cy - r * 0.88f))
            drawCircle(rim, bellR, Offset(cx + r * 0.86f, cy - r * 0.88f), style = Stroke(w * 0.04f))
            // 顶部小提手
            drawLine(
                rim,
                Offset(cx - w * 0.055f, cy - r - w * 0.10f),
                Offset(cx + w * 0.055f, cy - r - w * 0.10f),
                strokeWidth = w * 0.06f,
                cap = StrokeCap.Round,
            )
            // 底脚
            drawLine(rim, Offset(cx - r * 0.62f, cy + r * 0.84f), Offset(cx - r * 0.88f, cy + r * 1.22f), strokeWidth = w * 0.065f, cap = StrokeCap.Round)
            drawLine(rim, Offset(cx + r * 0.62f, cy + r * 0.84f), Offset(cx + r * 0.88f, cy + r * 1.22f), strokeWidth = w * 0.065f, cap = StrokeCap.Round)
            // 表盘（径向渐变金面 / 危急红面）
            val dial = if (danger) {
                Brush.radialGradient(
                    colors = listOf(Color(0xFFFFC9C0), Color(0xFFE4534A), Color(0xFF9C2A23)),
                    center = Offset(cx - r * 0.28f, cy - r * 0.32f),
                    radius = r * 2.1f,
                )
            } else {
                Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF7D2), Color(0xFFF6C04B), Color(0xFFC2821F)),
                    center = Offset(cx - r * 0.28f, cy - r * 0.32f),
                    radius = r * 2.1f,
                )
            }
            drawCircle(dial, r, Offset(cx, cy))
            drawCircle(if (danger) Color(0xFF6E1813) else Color(0xFF7D5112), r, Offset(cx, cy), style = Stroke(w * 0.05f))
            drawCircle(Color(0x55FFFFFF), r * 0.78f, Offset(cx, cy), style = Stroke(w * 0.03f))
            // 四个小刻度（12/3/6/9）
            val tick = if (danger) Color(0xAAFFE1DC) else Color(0x886B440E)
            listOf(0.0, 90.0, 180.0, 270.0).forEach { deg ->
                val a = Math.toRadians(deg)
                val c = kotlin.math.cos(a).toFloat()
                val s = kotlin.math.sin(a).toFloat()
                drawLine(
                    tick,
                    Offset(cx + c * r * 0.72f, cy + s * r * 0.72f),
                    Offset(cx + c * r * 0.88f, cy + s * r * 0.88f),
                    strokeWidth = w * 0.035f,
                    cap = StrokeCap.Round,
                )
            }
        }
        Text(
            text = "$remain",
            modifier = Modifier.padding(top = size * 0.10f),
            fontSize = (size.value * 0.38f).sp,
            lineHeight = (size.value * 0.44f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (danger) Color.White else Color(0xFF3A2206),
        )
    }
}

/**
 * 牌桌上沿的「晋北黄昏」装饰带：暖霞 + 落日光斑 + 远山 + 古城墙 / 城楼 / 雁塔剪影。
 * 透明度压得很低，只做绒布上的层次感，不抢牌面与座位。
 */
internal fun DrawScope.drawJinbeiDusk(alpha: Float = 1f, compact: Boolean = false, bandFraction: Float? = null) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val band = when {
        bandFraction != null -> h * bandFraction
        compact -> h * 0.36f
        else -> h * 0.30f
    }
    fun tint(hex: Long, a: Float) = Color(hex).copy(alpha = a * alpha)

    // ① 天空暖霞（顶边最浓，到 band 底部渐隐）
    drawRect(
        brush = Brush.verticalGradient(
            0f to tint(0xFFFFA25C, 0.26f),
            0.45f to tint(0xFFFFC77E, 0.14f),
            1f to tint(0xFFFFC77E, 0f),
            startY = 0f,
            endY = band,
        ),
        topLeft = Offset.Zero,
        size = Size(w, band),
    )
    // ② 右侧落日暖光
    val sun = Offset(w * 0.80f, band * 0.30f)
    val sunR = w * 0.30f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tint(0xFFFFD685, 0.34f), tint(0xFFFFD685, 0f)),
            center = sun,
            radius = sunR,
        ),
        radius = sunR,
        center = sun,
    )
    // ③ 远山（一层折线剪影）
    val far = Path().apply {
        moveTo(0f, band * 0.82f)
        lineTo(w * 0.10f, band * 0.62f)
        lineTo(w * 0.20f, band * 0.74f)
        lineTo(w * 0.34f, band * 0.52f)
        lineTo(w * 0.47f, band * 0.72f)
        lineTo(w * 0.60f, band * 0.58f)
        lineTo(w * 0.72f, band * 0.76f)
        lineTo(w * 0.86f, band * 0.60f)
        lineTo(w, band * 0.74f)
        lineTo(w, band)
        lineTo(0f, band)
        close()
    }
    drawPath(far, tint(0xFF0A2C23, 0.32f))
    // ④ 城墙基线
    drawRect(tint(0xFF071E18, 0.46f), topLeft = Offset(0f, band * 0.86f), size = Size(w, band * 0.14f))
    // 垛口
    val mw = w / 40f
    var x = 0f
    while (x < w) {
        drawRect(tint(0xFF071E18, 0.46f), topLeft = Offset(x, band * 0.86f - mw * 0.55f), size = Size(mw * 0.55f, mw * 0.55f))
        x += mw * 1.6f
    }
    // ⑤ 城楼（左侧，重檐）
    val gx = w * 0.14f
    val gy = band * 0.86f
    drawRect(tint(0xFF071E18, 0.52f), topLeft = Offset(gx - w * 0.034f, gy - band * 0.10f), size = Size(w * 0.068f, band * 0.10f))
    val roof1 = Path().apply {
        moveTo(gx - w * 0.055f, gy - band * 0.10f)
        lineTo(gx, gy - band * 0.19f)
        lineTo(gx + w * 0.055f, gy - band * 0.10f)
        close()
    }
    drawPath(roof1, tint(0xFF071E18, 0.54f))
    drawRect(tint(0xFF071E18, 0.52f), topLeft = Offset(gx - w * 0.018f, gy - band * 0.245f), size = Size(w * 0.036f, band * 0.06f))
    val roof2 = Path().apply {
        moveTo(gx - w * 0.036f, gy - band * 0.235f)
        lineTo(gx, gy - band * 0.31f)
        lineTo(gx + w * 0.036f, gy - band * 0.235f)
        close()
    }
    drawPath(roof2, tint(0xFF071E18, 0.54f))
    // ⑥ 雁塔（右中，六层递减屋檐）
    val px = w * 0.64f
    var ty = band * 0.86f
    var tw = w * 0.052f
    val th = band * 0.058f
    repeat(6) {
        drawRect(tint(0xFF071E18, 0.52f), topLeft = Offset(px - tw * 0.5f, ty - th * 0.72f), size = Size(tw, th * 0.72f))
        val roofP = Path().apply {
            moveTo(px - tw * 0.74f, ty - th * 0.72f)
            lineTo(px, ty - th)
            lineTo(px + tw * 0.74f, ty - th * 0.72f)
            close()
        }
        drawPath(roofP, tint(0xFF071E18, 0.52f))
        ty -= th * 0.94f
        tw *= 0.86f
    }
    drawLine(tint(0xFF071E18, 0.58f), Offset(px, ty), Offset(px, ty - band * 0.07f), strokeWidth = w * 0.006f, cap = StrokeCap.Round)
}

/**
 * 0.24.0 三套 UI 优化方案牌桌背景：
 * 方案一 晋北牌室（胡桃木框 + 松石绿绒布 + 黄铜包角）/ 方案二 纸本明信片（牛皮纸 + 墨线古城 + 邮戳）/
 * 方案三 灯下牌局（深色桌面 + 暖灯锥光 + 高对比铜环）。
 */
@Composable
internal fun TableBackdrop(modifier: Modifier = Modifier, compact: Boolean = false) {
    val scheme = HuolongPalette.scheme
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val cx = w / 2f
        val cy = h * if (compact) 0.42f else 0.43f
        val ringR = minOf(w, h) * if (compact) 0.33f else 0.30f
        when (scheme.style) {
            BackdropStyle.WOOD -> {
                // 松石绿绒布：中心微亮，四周压暗
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(scheme.TableCenter, scheme.TableMid, scheme.TableEdge),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = size.maxDimension * 0.86f,
                    ),
                )
                // 绒布细斜纹 + 顶部手作暖灯洗墙
                drawTableDiamond(scheme.TablePattern, w, h, stepDp = if (compact) 24f else 30f)
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0x24FFD9A0), Color.Transparent),
                        center = Offset(w * 0.5f, 0f),
                        radius = w * 0.72f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, Color(0x6604110C)),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = size.maxDimension * 0.94f,
                    ),
                )
                drawWoodTableFrame(scheme, w, h, compact)
                drawTableRings(scheme, cx, cy, ringR)
                drawTableFrame(scheme, w, h, compact, cx, cy)
            }

            BackdropStyle.POSTCARD -> {
                // 牛皮纸明信片桌面：暖棕黄纸面
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(scheme.TableCenter, scheme.TableMid, scheme.TableEdge),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = size.maxDimension * 0.92f,
                    ),
                )
                // 纸纤维细横纹
                val step = (if (compact) 19.dp else 24.dp).toPx()
                var fy = step * 0.5f
                var row = 0
                while (fy < h) {
                    drawLine(Color(0x124D3F2E), Offset(0f, fy), Offset(w, fy), strokeWidth = 0.7.dp.toPx())
                    if (row % 3 == 0) {
                        drawLine(Color(0x0A4D3F2E), Offset(w * 0.08f, fy + 2.5.dp.toPx()), Offset(w * 0.58f, fy + 1.8.dp.toPx()), strokeWidth = 0.6.dp.toPx())
                    }
                    fy += step
                    row += 1
                }
                // 内圈虚线裁切边（明信片齿孔感）
                val inset = (if (compact) 7.dp else 10.dp).toPx()
                drawRoundRect(
                    color = scheme.TableRing.copy(alpha = 0.55f),
                    topLeft = Offset(inset, inset),
                    size = Size(w - inset * 2, h - inset * 2),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(
                        1.1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())),
                    ),
                )
                drawPostcardTableLine(scheme, w, h, compact)
                drawTableRings(scheme, cx, cy, ringR)
                drawTableFrame(scheme, w, h, compact, cx, cy)
            }

            BackdropStyle.LAMP -> {
                // 深色牌桌 + 头顶一盏暖灯：中央亮、四周暗，高对比不刺眼
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(scheme.TableCenter, scheme.TableMid, scheme.TableEdge),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = size.maxDimension * 0.88f,
                    ),
                )
                // 顶部暖灯锥形光束
                val cone = Path().apply {
                    moveTo(w * 0.5f - w * 0.06f, 0f)
                    lineTo(w * 0.5f + w * 0.06f, 0f)
                    lineTo(w * 0.5f + w * 0.46f, h * 0.82f)
                    lineTo(w * 0.5f - w * 0.46f, h * 0.82f)
                    close()
                }
                drawPath(
                    cone,
                    Brush.verticalGradient(
                        colors = listOf(Color(0x2EFFD08A), Color(0x12FFD9A8), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.82f,
                    ),
                )
                // 中央暖光池（让牌面与文字更亮）
                drawCircle(
                    Brush.radialGradient(
                        colors = listOf(Color(0x22FFD79A), Color(0x0EFFD79A), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = ringR * 1.8f,
                    ),
                    radius = ringR * 1.8f,
                    center = Offset(cx, cy),
                )
                // 四周重暗角
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x77000000), Color(0xCC000000)),
                        center = Offset(cx, cy),
                        radius = size.maxDimension * 0.94f,
                    ),
                )
                // 铜色加粗双环 + 刻度，比默认主题更醒目
                drawCircle(scheme.TableRing.copy(alpha = 0.55f), ringR, Offset(cx, cy), style = Stroke(2.4.dp.toPx()))
                drawCircle(Color(0x33FFD08A), ringR * 1.03f, Offset(cx, cy), style = Stroke(4.dp.toPx()))
                drawTableRings(scheme, cx, cy, ringR)
                drawTableFrame(scheme, w, h, compact, cx, cy)
            }
        }
    }
}

/** 方案一：胡桃木包边 + 内斜边 + 黄铜包角铆钉。 */
private fun DrawScope.drawWoodTableFrame(scheme: HuolongScheme, w: Float, h: Float, compact: Boolean) {
    val band = (if (compact) 6.dp else 9.dp).toPx()
    val woodDark = Color(0xFF2A1A11)
    val woodLight = Color(0xFF4A3120)
    val brass = scheme.TableRing.copy(alpha = 0.9f)
    // 四边木框
    drawRect(woodDark, topLeft = Offset(0f, 0f), size = Size(w, band))
    drawRect(woodDark, topLeft = Offset(0f, h - band), size = Size(w, band))
    drawRect(woodDark, topLeft = Offset(0f, band), size = Size(band, h - band * 2))
    drawRect(woodDark, topLeft = Offset(w - band, band), size = Size(band, h - band * 2))
    // 木框高光 + 木纹
    drawLine(woodLight, Offset(0f, band * 0.28f), Offset(w, band * 0.28f), strokeWidth = 1.2.dp.toPx())
    drawLine(woodLight.copy(alpha = 0.55f), Offset(0f, h - band * 0.32f), Offset(w, h - band * 0.32f), strokeWidth = 1.dp.toPx())
    drawLine(woodLight.copy(alpha = 0.55f), Offset(band * 0.30f, band), Offset(band * 0.30f, h - band), strokeWidth = 1.dp.toPx())
    drawLine(woodLight.copy(alpha = 0.55f), Offset(w - band * 0.32f, band), Offset(w - band * 0.32f, h - band), strokeWidth = 1.dp.toPx())
    // 木框内缘黄铜细线（像嵌入绒布的铜条）
    val inner = band
    drawRect(
        color = brass.copy(alpha = 0.55f),
        topLeft = Offset(inner, inner),
        size = Size(w - inner * 2, h - inner * 2),
        style = Stroke(1.2.dp.toPx()),
    )
    // 四角黄铜包角（L 形铜片）+ 铆钉
    val plate = (if (compact) 13.dp else 17.dp).toPx()
    val plateT = band * 0.86f
    listOf(
        Pair(0f, 0f), Pair(w - plate, 0f), Pair(0f, h - plateT), Pair(w - plate, h - plateT),
    ).forEachIndexed { idx, (px, py) ->
        val top = idx < 2
        val left = idx % 2 == 0
        val x0 = if (left) 2.dp.toPx() else w - plate - 2.dp.toPx()
        val y0 = if (top) 2.dp.toPx() else h - plateT - 2.dp.toPx()
        drawRoundRect(
            color = Color(0xFFB98A47),
            topLeft = Offset(x0, y0),
            size = Size(plate + 12.dp.toPx(), plateT),
            cornerRadius = CornerRadius(2.2.dp.toPx()),
        )
        drawLine(Color(0x66FFF0C4), Offset(x0 + 3.dp.toPx(), y0 + 1.4.dp.toPx()), Offset(x0 + plate + 9.dp.toPx(), y0 + 1.4.dp.toPx()), strokeWidth = 0.8.dp.toPx())
        drawCircle(Color(0xFF6B4A22), 1.8.dp.toPx(), Offset(x0 + 5.dp.toPx(), y0 + plateT * 0.5f))
        drawCircle(Color(0x88FFE9B8), 1.0.dp.toPx(), Offset(x0 + 5.dp.toPx(), y0 + plateT * 0.5f))
    }
}

/** 方案二：牛皮纸上的墨线大同古城墙 + 华严寺木塔 + 邮戳，低透明度只做纸面层次。 */
private fun DrawScope.drawPostcardTableLine(scheme: HuolongScheme, w: Float, h: Float, compact: Boolean) {
    val ink = scheme.OnTable.copy(alpha = 0.16f)
    val band = h * if (compact) 0.15f else 0.14f
    val base = band * 0.86f
    // 城墙垛口
    val mw = w / 38f
    var x = 0f
    while (x < w) {
        drawRect(ink, topLeft = Offset(x, base - mw * 0.5f), size = Size(mw * 0.55f, mw * 0.5f))
        x += mw * 1.8f
    }
    drawLine(ink, Offset(0f, base), Offset(w, base), strokeWidth = 1.1.dp.toPx())
    // 城楼（左）+ 飞檐线稿
    val gx = w * 0.13f
    drawRect(ink, topLeft = Offset(gx - w * 0.028f, base - band * 0.12f), size = Size(w * 0.056f, band * 0.12f))
    val roof = Path().apply {
        moveTo(gx - w * 0.050f, base - band * 0.12f)
        quadraticTo(gx, base - band * 0.25f, gx + w * 0.050f, base - band * 0.12f)
        close()
    }
    drawPath(roof, ink, style = Stroke(1.1.dp.toPx()))
    // 华严寺木塔（右中，五层飞檐）
    val px = w * 0.84f
    var ty = base
    var tw = w * 0.048f
    val th = band * 0.13f
    repeat(5) {
        drawRect(ink, topLeft = Offset(px - tw * 0.5f, ty - th), size = Size(tw, th), style = Stroke(1.dp.toPx()))
        val eave = Path().apply {
            moveTo(px - tw * 0.82f, ty - th)
            quadraticTo(px - tw * 0.5f, ty - th - 3.dp.toPx(), px, ty - th - 5.dp.toPx())
            quadraticTo(px + tw * 0.5f, ty - th - 3.dp.toPx(), px + tw * 0.82f, ty - th)
            close()
        }
        drawPath(eave, ink, style = Stroke(0.9.dp.toPx()))
        ty -= th * 0.90f
        tw *= 0.88f
    }
    drawLine(ink, Offset(px, ty), Offset(px, ty - band * 0.09f), strokeWidth = 1.3.dp.toPx())
    // 邮戳：左上圆环 + 三道波浪销票线
    val pcx = w * 0.11f
    val pcy = band * 0.34f
    val pr = (if (compact) 13.dp else 17.dp).toPx()
    drawCircle(scheme.OnTable.copy(alpha = 0.14f), pr, Offset(pcx, pcy), style = Stroke(1.2.dp.toPx()))
    drawCircle(scheme.OnTable.copy(alpha = 0.10f), pr * 0.68f, Offset(pcx, pcy), style = Stroke(0.8.dp.toPx()))
    for (k in 0 until 3) {
        val y0 = pcy - pr * 0.5f + k * pr * 0.5f
        val wave = Path().apply {
            moveTo(pcx + pr * 1.25f, y0)
            cubicTo(pcx + pr * 1.8f, y0 - 4.dp.toPx(), pcx + pr * 2.2f, y0 + 4.dp.toPx(), pcx + pr * 2.8f, y0)
        }
        drawPath(wave, scheme.OnTable.copy(alpha = 0.13f), style = Stroke(0.9.dp.toPx()))
    }
}

private fun DrawScope.drawTableDiamond(color: Color, w: Float, h: Float, stepDp: Float) {
    val step = stepDp.dp.toPx()
    var y = -w
    while (y < h + w) {
        drawLine(color, Offset(0f, y), Offset(w, y + w), strokeWidth = 0.7.dp.toPx())
        drawLine(color.copy(alpha = color.alpha * 0.65f), Offset(0f, y), Offset(w, y - w), strokeWidth = 0.7.dp.toPx())
        y += step
    }
}

private fun DrawScope.drawTableRings(scheme: HuolongScheme, cx: Float, cy: Float, r: Float) {
    val ring = scheme.TableRing
    drawCircle(ring, r, Offset(cx, cy), style = Stroke(if (scheme.style == BackdropStyle.LAMP) 1.9.dp.toPx() else 1.4.dp.toPx()))
    drawCircle(ring.copy(alpha = ring.alpha * 0.7f), r * 0.88f, Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
    drawCircle(ring.copy(alpha = ring.alpha * 0.5f), r * 0.56f, Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
    for (i in 0 until 12) {
        val ang = Math.toRadians((i * 30).toDouble())
        val cos = kotlin.math.cos(ang).toFloat()
        val sin = kotlin.math.sin(ang).toFloat()
        drawLine(
            ring.copy(alpha = ring.alpha * 0.85f),
            Offset(cx + cos * r * 0.90f, cy + sin * r * 0.90f),
            Offset(cx + cos * r, cy + sin * r),
            strokeWidth = 1.2.dp.toPx(),
        )
        val d = 2.4.dp.toPx()
        val dx = cx + cos * r * 0.97f
        val dy = cy + sin * r * 0.97f
        val tick = scheme.Gold.copy(alpha = if (scheme.isLight) 0.55f else 0.42f)
        drawLine(tick, Offset(dx - d, dy), Offset(dx + d, dy), strokeWidth = 1.1.dp.toPx())
        drawLine(tick, Offset(dx, dy - d), Offset(dx, dy + d), strokeWidth = 1.1.dp.toPx())
    }
}

private fun DrawScope.drawTableFrame(scheme: HuolongScheme, w: Float, h: Float, compact: Boolean, cx: Float, cy: Float) {
    val line = scheme.TableRing
    val inset = (if (compact) 4.5f else 6f).dp.toPx()
    drawRoundRect(
        color = line.copy(alpha = line.alpha * 0.8f),
        topLeft = Offset(inset, inset),
        size = Size(w - inset * 2, h - inset * 2),
        cornerRadius = CornerRadius((if (compact) 11f else 15f).dp.toPx()),
        style = Stroke(width = 0.9.dp.toPx()),
    )
    val c = (if (compact) 14f else 16f).dp.toPx()
    val arm = 12.dp.toPx()
    val gap = 4.dp.toPx()
    val corner = scheme.TableRing.copy(alpha = scheme.TableRing.alpha * 1.15f)
    val cornerSoft = scheme.TableRing.copy(alpha = scheme.TableRing.alpha * 0.7f)
    listOf(
        Offset(c, c),
        Offset(w - c, c),
        Offset(c, h - c),
        Offset(w - c, h - c),
    ).forEach { p ->
        val sx = if (p.x < cx) 1f else -1f
        val sy = if (p.y < cy) 1f else -1f
        drawLine(corner, p, Offset(p.x + sx * arm, p.y), strokeWidth = 1.2.dp.toPx())
        drawLine(corner, p, Offset(p.x, p.y + sy * arm), strokeWidth = 1.2.dp.toPx())
        drawLine(cornerSoft, Offset(p.x + sx * gap, p.y + sy * gap), Offset(p.x + sx * (arm - gap), p.y + sy * gap), strokeWidth = 0.9.dp.toPx())
        drawLine(cornerSoft, Offset(p.x + sx * gap, p.y + sy * gap), Offset(p.x + sx * gap, p.y + sy * (arm - gap)), strokeWidth = 0.9.dp.toPx())
    }
}

/** 记牌条的一格：点数标签 + 剩余张数 */
internal data class CounterCell(val label: String, val count: Int, val point: Boolean = false)

/**
 * 把 [CounterGrid] 汇总成斗地主式的一排：大王 小王 级 2 A K Q J 10 9 8 7 6 5 4 3（共 15 格）。
 * 0.18.0 修复：级牌直接占据原本的点数位置，不再同时显示「级」和对应点数两格（原来合计会重复 12 张）。
 * 三副牌每个点数 12 张、王各 3 张；分牌 5/10/K 标金色。
 */
internal fun counterCells(grid: CounterGrid): List<CounterCell> {
    val map = grid.rows.associateBy { it.label }
    fun total(rank: String): Int = map[rank]?.cells?.sum() ?: 0
    val natural = listOf("2", "A", "K", "Q", "J", "10", "9", "8", "7", "6", "5", "4", "3")
        .filter { it != grid.level }
    return listOf(
        CounterCell("大王", grid.bigJokers),
        CounterCell("小王", grid.smallJokers),
        CounterCell(counterLevelLabel(grid.level), grid.levelCards, point = true),
    ) + natural.map { rank ->
        CounterCell(rank, total(rank), point = rank == "5" || rank == "10" || rank == "K")
    }
}

/**
 * 0.12.0 学欢乐斗地主顶栏记牌器：半透明深色条贴在牌桌左上角，上排点数、下排剩余张数
 * （有剩金色、为 0 灰显），实时刷新；点一下打开完整记牌器弹窗。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CounterStrip(
    grid: CounterGrid,
    modifier: Modifier = Modifier,
    twoRows: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val cells = remember(grid) { counterCells(grid) }
    val shape = RoundedCornerShape(if (compact) 6.dp else 8.dp)
    val labelSize = if (compact) 7.sp else 8.5.sp
    val countSize = if (compact) 8.sp else 9.5.sp
    val colMin = if (compact) 11.dp else 15.dp
    val hGap = if (compact) 1.5.dp else 3.5.dp
    val box = modifier
        .clip(shape)
        .background(HuolongPalette.TablePanel)
        .border(0.8.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.6f), shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 1.5.dp else 2.5.dp)

    if (twoRows) {
        Column(modifier = box, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            cells.chunked(8).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(hGap), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { CounterCellBox(it, labelSize, countSize, colMin) }
                }
            }
        }
    } else {
        // 0.21.1：横屏记牌条改用可换行的 FlowRow——窄横屏（640dp 左右）或系统大字号把 15 格撑宽时自动折成两行，
        // 不再被牌桌容器/对家头像裁掉右端几格（「横屏记牌器显示不全」）。
        FlowRow(
            modifier = box,
            horizontalArrangement = Arrangement.spacedBy(hGap),
            verticalArrangement = Arrangement.spacedBy(1.dp),
            maxItemsInEachRow = 15,
        ) {
            cells.forEach { CounterCellBox(it, labelSize, countSize, colMin) }
        }
    }
}

@Composable
private fun CounterCellBox(c: CounterCell, labelSize: TextUnit, countSize: TextUnit, colMin: Dp) {
    Column(
        modifier = Modifier.widthIn(min = colMin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = c.label,
            fontSize = labelSize,
            lineHeight = (labelSize.value + 1.5f).sp,
            fontWeight = FontWeight.Bold,
            color = if (c.point) HuolongPalette.GoldBright else HuolongPalette.Cream.copy(alpha = 0.72f),
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = "${c.count}",
            fontSize = countSize,
            lineHeight = (countSize.value + 1.5f).sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (c.count > 0) HuolongPalette.GoldBright else HuolongPalette.Muted.copy(alpha = 0.45f),
            maxLines = 1,
            softWrap = false,
        )
    }
}