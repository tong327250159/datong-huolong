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
 * 0.22.0 三主题牌桌背景：A 墨玉鎏金（墨绿绒布+晋北黄昏）/ B 大同灯会（夜色灯影）/ C 云冈石青（宣纸墨线）。
 * 桌面、操作条与手牌仍叠在同一张背景上，切换主题时由动态调色板 Snapshot state 触发重绘。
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
            BackdropStyle.MOJING -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(scheme.TableCenter, scheme.TableMid, scheme.TableEdge),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = size.maxDimension * 0.80f,
                    ),
                )
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color(0x0EFFFFFF), Color.Transparent, Color(0x09FFFFFF), Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, Color(0x5A02120D)),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = size.maxDimension * 0.92f,
                    ),
                )
                // 晋北黄昏天际线，只贴顶边
                drawJinbeiDusk(alpha = if (compact) 0.82f else 0.88f, compact = compact, bandFraction = if (compact) 0.16f else 0.15f)
                drawTableDiamond(scheme.TablePattern, w, h, stepDp = if (compact) 26f else 34f)
                drawTableRings(scheme, cx, cy, ringR)
                drawTableFrame(scheme, w, h, compact, cx, cy)
            }

            BackdropStyle.LANTERN -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(scheme.TableCenter, scheme.TableMid, scheme.TableEdge),
                        center = Offset(w * 0.5f, h * 0.46f),
                        radius = size.maxDimension * 0.82f,
                    ),
                )
                // 顶部两盏暖灯晕染，中段微亮
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0x33F2A93B), Color.Transparent),
                        center = Offset(w * 0.02f, 0f),
                        radius = w * 0.45f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0x2AC83E33), Color.Transparent),
                        center = Offset(w * 0.98f, 0f),
                        radius = w * 0.42f,
                    ),
                )
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color(0x0CFFD9A0), Color.Transparent, Color(0x08FFD9A0), Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x22000000), Color(0x66000000)),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = size.maxDimension * 0.92f,
                    ),
                )
                drawLanternTopBand(scheme, w, h, compact)
                drawTableDiamond(Color(0x10FFD9A0), w, h, stepDp = if (compact) 28f else 36f)
                drawTableRings(scheme, cx, cy, ringR)
                drawTableFrame(scheme, w, h, compact, cx, cy)
            }

            BackdropStyle.STONE -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(scheme.TableCenter, scheme.TableMid, scheme.TableEdge),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = size.maxDimension * 0.90f,
                    ),
                )
                // 宣纸纤维：细横纹
                val step = (if (compact) 22.dp else 27.dp).toPx()
                var fy = step * 0.5f
                while (fy < h) {
                    drawLine(Color(0x0A2E5D6B), Offset(0f, fy), Offset(w, fy), strokeWidth = 0.7.dp.toPx())
                    fy += step
                }
                // 上沿极淡的云冈山形线稿
                drawStoneTopBand(scheme, w, h, compact)
                drawTableDiamond(Color(0x102E5D6B), w, h, stepDp = if (compact) 28f else 36f)
                drawTableRings(scheme, cx, cy, ringR)
                drawTableFrame(scheme, w, h, compact, cx, cy)
            }
        }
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
    drawCircle(ring, r, Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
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
        val tick = scheme.Gold.copy(alpha = if (scheme.isLight) 0.55f else 0.35f)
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

/** 灯会主题上沿：城楼剪影 + 几粒暖灯，不抢牌面。 */
private fun DrawScope.drawLanternTopBand(scheme: HuolongScheme, w: Float, h: Float, compact: Boolean) {
    val band = h * if (compact) 0.14f else 0.13f
    val base = band * 0.84f
    val ink = Color(0x66060E13)
    drawRect(ink, topLeft = Offset(0f, base), size = Size(w, band * 0.16f))
    val mw = w / 42f
    var x = 0f
    while (x < w) {
        drawRect(ink, topLeft = Offset(x, base - mw * 0.5f), size = Size(mw * 0.55f, mw * 0.5f))
        x += mw * 1.7f
    }
    // 两座城楼剪影
    listOf(w * 0.12f, w * 0.88f).forEach { px ->
        drawRect(ink, topLeft = Offset(px - w * 0.026f, base - band * 0.13f), size = Size(w * 0.052f, band * 0.13f))
        val roof = Path().apply {
            moveTo(px - w * 0.046f, base - band * 0.13f)
            lineTo(px, base - band * 0.25f)
            lineTo(px + w * 0.046f, base - band * 0.13f)
            close()
        }
        drawPath(roof, ink)
    }
    // 暖灯小点
    listOf(0.2f, 0.34f, 0.62f, 0.78f).forEach { fx ->
        drawCircle(scheme.Gold.copy(alpha = 0.30f), 2.2.dp.toPx(), Offset(w * fx, base * 0.62f))
    }
}

/** 石青主题上沿：极淡的云冈山形线稿。 */
private fun DrawScope.drawStoneTopBand(scheme: HuolongScheme, w: Float, h: Float, compact: Boolean) {
    val band = h * if (compact) 0.15f else 0.14f
    val path = Path().apply {
        moveTo(0f, band * 0.78f)
        lineTo(w * 0.12f, band * 0.42f)
        lineTo(w * 0.22f, band * 0.66f)
        lineTo(w * 0.36f, band * 0.28f)
        lineTo(w * 0.48f, band * 0.60f)
        lineTo(w * 0.62f, band * 0.36f)
        lineTo(w * 0.76f, band * 0.68f)
        lineTo(w * 0.88f, band * 0.44f)
        lineTo(w, band * 0.70f)
        lineTo(w, band)
        lineTo(0f, band)
        close()
    }
    drawPath(path, scheme.TablePattern.copy(alpha = 0.16f))
    // 一条山脊线
    val ridge = Path().apply {
        moveTo(0f, band * 0.78f)
        lineTo(w * 0.12f, band * 0.42f)
        lineTo(w * 0.22f, band * 0.66f)
        lineTo(w * 0.36f, band * 0.28f)
        lineTo(w * 0.48f, band * 0.60f)
        lineTo(w * 0.62f, band * 0.36f)
        lineTo(w * 0.76f, band * 0.68f)
        lineTo(w * 0.88f, band * 0.44f)
        lineTo(w, band * 0.70f)
    }
    drawPath(ridge, scheme.TableRing.copy(alpha = 0.34f), style = Stroke(width = 1.dp.toPx()))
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