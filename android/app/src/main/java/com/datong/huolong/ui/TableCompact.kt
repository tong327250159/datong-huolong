package com.datong.huolong.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.datong.huolong.data.Card
import com.datong.huolong.data.ChatEvent
import com.datong.huolong.data.CounterGrid
import com.datong.huolong.data.GameStore
import com.datong.huolong.data.RoomState
import com.datong.huolong.data.TrickPlay
import com.datong.huolong.data.UiState
import com.datong.huolong.data.XIAN_THRESHOLD
import com.datong.huolong.data.isTrumpCard
import com.datong.huolong.data.phaseText

/** 桌面分：只做展示，按 5/10/K 计分（与服务端规则口径一致，不参与任何判定） */
internal fun cardPointsOf(cards: List<Card>): Int = cards.sumOf { c: Card ->
    val pts: Int = when (c.rank) {
        "5" -> 5
        "10", "K" -> 10
        else -> 0
    }
    pts
}

internal fun trickPoints(trick: List<TrickPlay>): Int = trick.sumOf { cardPointsOf(it.cards) }

/**
 * 手机横屏紧凑牌桌（0.6.9）：专为 360-460dp 短高度设计。
 * 顶栏 28dp + 牌桌自适应 + 底部两行手牌托盘，四家座位收成「胶囊/竖牌」，
 * 中央状态压成两行，保证在 823×411dp 这类手机横屏上不重叠、不裁切。
 */
@Composable
internal fun CompactTableBox(
    room: RoomState,
    state: UiState,
    mySeat: Int,
    level: String,
    trumpSuit: String?,
    chat: ChatEvent?,
    showChat: Boolean,
    shownTrick: List<TrickPlay> = state.trick,
    shownLeader: Int? = state.leaderSeat,
    bonusSeat: Int? = null,
    bonusPoints: Int = 0,
    onReview: (() -> Unit)? = null,
    /** 0.17.0：档位与记牌条（紧凑横屏牌桌左上角常驻单行记牌条，点一下开完整记牌器） */
    bucket: TableBucket = TableBucket.HC,
    counter: CounterGrid? = null,
    onCounter: (() -> Unit)? = null,
    /** 0.13.0 横屏一体化：桌面透明（全屏 TableBackdrop 统一铺底），不再单独成框 */
    transparent: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val left = (mySeat + 3) % 4
    val opp = (mySeat + 2) % 4
    val right = (mySeat + 1) % 4
    val shape = RoundedCornerShape(14.dp)
    val m = tableMetrics(bucket)

    Surface(
        modifier = if (transparent) modifier else modifier.shadow(4.dp, shape, clip = false),
        shape = shape,
        color = Color.Transparent,
        border = if (transparent) null else BorderStroke(1.dp, HuolongPalette.Gold.copy(alpha = 0.55f)),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().then(
                if (transparent) Modifier
                else Modifier.background(
                    Brush.verticalGradient(listOf(Color(0xFF195544), Color(0xFF0F3D31), Color(0xFF0A2A21))),
                ),
            ),
        ) {
            val shortTable = maxHeight < 196.dp
            val trickW = m.trickW.dp

            if (!transparent) Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF2A7B62), Color(0xFF134737), Color(0xFF0A2C23)),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
                // 0.12.0 学欢乐斗地主场景化牌桌：上沿一道「晋北黄昏」天际线（横屏紧凑桌同款）
                drawJinbeiDusk(alpha = 0.9f, compact = true)
                // 细菱格纹
                val step = 26.dp.toPx()
                var y = -size.width
                while (y < size.height + size.width) {
                    drawLine(Color(0x0AFFFFFF), Offset(0f, y), Offset(size.width, y + size.width), strokeWidth = 0.7.dp.toPx())
                    drawLine(Color(0x07FFFFFF), Offset(0f, y), Offset(size.width, y - size.width), strokeWidth = 0.7.dp.toPx())
                    y += step
                }
                // 中央回纹环
                val cx = size.width / 2f
                val cy = size.height * 0.48f
                val r = minOf(size.width, size.height) * 0.34f
                drawCircle(Color(0x26E7B75A), r, Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
                drawCircle(Color(0x18E7B75A), r * 0.82f, Offset(cx, cy), style = Stroke(0.7.dp.toPx()))
                // 内框金线
                val inset = 4.5.dp.toPx()
                drawRoundRect(
                    color = Color(0x26E7B75A),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(11.dp.toPx()),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }

            // 0.20.2：紧凑横屏把记牌条与「第 N 轮」轮次牌放进左上同一个 Column 顺序竖排（间距 3dp），
// 不再用固定 top=22/24dp 叠放；记牌条行高随字体变化时轮次牌自动下移，绝不重叠。
            if (counter != null && m.counterInsideTable) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = m.hPad.dp, top = counterStripTopDp(bucket).dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    CounterStrip(
                        grid = counter,
                        twoRows = false,
                        compact = true,
                        onClick = onCounter,
                    )
                    if (room.phase == "PLAYING" && state.turn != null) {
                        RoundPlaque(
                            room, state,
                            compact = true,
                            deskTrick = shownTrick,
                            plaqueWidth = m.roundPlaqueWidth.dp,
                        )
                    }
                }
            }

            // 对家（顶部胶囊）
            CompactSeatPill(
                room, state, opp, "对家",
                modifier = Modifier.align(Alignment.TopCenter).padding(top = m.oppSeatTop.dp),
            )
            // 上家 / 下家（左右竖牌）
            CompactSeatSide(
                room, state, left, "上家",
                modifier = Modifier.align(Alignment.CenterStart).padding(start = m.sideSeatPad.dp).offset(y = m.sideSeatOffsetY.dp),
            )
            CompactSeatSide(
                room, state, right, "下家",
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = m.sideSeatPad.dp).offset(y = m.sideSeatOffsetY.dp),
            )
            // 自己（左下横牌）
            CompactSeatPill(
                room, state, mySeat, "我", isSelf = true,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = m.selfSeatPad.dp, bottom = m.selfSeatPad.dp),
            )

            // 0.15.0：出牌阶段「第 N 轮」轮次牌移到左上角，中央不再放深色状态块，把牌桌中心让给四家出的牌
            // 0.17.0：记牌条占左上首行，轮次牌排在其下方（top = roundPlaqueTop = 24dp）
            if (room.phase == "PLAYING" && state.turn != null) {
                // 紧凑横屏轮次牌已放进记牌条下方的左上 Column；仅在无记牌条时单独画
                if (!(counter != null && m.counterInsideTable)) {
                    RoundPlaque(
                        room, state,
                        compact = true,
                        deskTrick = shownTrick,
                        plaqueWidth = m.roundPlaqueWidth.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = m.hPad.dp, top = if (shortTable) 22.dp else m.roundPlaqueTop.dp),
                    )
                }
            } else {
                // 亮主/埋底/扣王等阶段提示仍居中（停留期桌面分继续显示刚结束那一轮）
                CompactCenterStatus(
                    room, state, shortTable,
                    Modifier.align(Alignment.Center).offset(y = 8.dp),
                    deskTrick = shownTrick,
                )
            }

            // 四家出牌：对家上、左右内收、自己底部居中（0.10.0：停留期保留上一墩 4 手 + 赢家「大」/「+X分」）
            shownTrick.lastOrNull { it.seat == opp }?.let { play ->
                Box(Modifier.align(Alignment.TopCenter).padding(top = m.oppPlayTop.dp)) {
                    TrickRow(play, level, trumpSuit, shownLeader == opp, bonus = if (bonusSeat == opp) bonusPoints else 0, identity = if (room.game.dealerSeat == opp) "庄" else "闲", cardW = trickW)
                }
            }
            shownTrick.lastOrNull { it.seat == left }?.let { play ->
                Box(
                    Modifier.align(Alignment.CenterStart)
                        .padding(start = m.sidePlayInset.dp)
                        .offset(y = m.sidePlayOffsetY.dp),
                ) {
                    TrickRow(play, level, trumpSuit, shownLeader == left, bonus = if (bonusSeat == left) bonusPoints else 0, identity = if (room.game.dealerSeat == left) "庄" else "闲", cardW = trickW)
                }
            }
            shownTrick.lastOrNull { it.seat == right }?.let { play ->
                Box(
                    Modifier.align(Alignment.CenterEnd)
                        .padding(end = m.sidePlayInset.dp)
                        .offset(y = m.sidePlayOffsetY.dp),
                ) {
                    TrickRow(play, level, trumpSuit, shownLeader == right, bonus = if (bonusSeat == right) bonusPoints else 0, identity = if (room.game.dealerSeat == right) "庄" else "闲", cardW = trickW)
                }
            }
            shownTrick.lastOrNull { it.seat == mySeat }?.let { play ->
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = m.selfPlayLift.dp)) {
                    TrickRow(play, level, trumpSuit, shownLeader == mySeat, bonus = if (bonusSeat == mySeat) bonusPoints else 0, identity = if (room.game.dealerSeat == mySeat) "庄" else "闲", cardW = trickW)
                }
            }

            // 0.10.0 学 QQ 攉龙：紧凑/竖版牌桌右下角也放一枚「上一轮」，一键看上一墩复盘
            if (onReview != null && room.phase == "PLAYING" && state.lastTrickPlays.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 4.dp, bottom = 4.dp),
                ) {
                    ReviewMiniButton("上一轮", onClick = onReview)
                }
            }

            if (showChat && chat != null) {
                val mine = chat.seat == mySeat
                ChatBubble(
                    text = if (mine) "我：${chat.text}" else "${chat.nick.take(6)}：${chat.text}",
                    modifier = if (mine) {
                        Modifier.align(Alignment.BottomStart).padding(start = 94.dp, bottom = 34.dp)
                    } else {
                        Modifier.align(Alignment.TopCenter).padding(top = if (shortTable) 36.dp else 38.dp)
                    }.zIndex(3f),
                )
            }
        }
    }
}

@Composable
internal fun ChatBubble(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .widthIn(max = 230.dp)
            .shadow(4.dp, RoundedCornerShape(10.dp), clip = false)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFDF8E7))
            .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1B2A24),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun seatGradient(isBot: Boolean): Brush = if (isBot) {
    Brush.linearGradient(listOf(HuolongPalette.HintBright, HuolongPalette.HintDeep))
} else {
    Brush.linearGradient(listOf(HuolongPalette.Gold, HuolongPalette.GoldDeep))
}

/** 紧凑横向座位胶囊：对家（顶部）/自己（左下） */
@Composable
private fun CompactSeatPill(
    room: RoomState,
    state: UiState,
    seat: Int,
    role: String,
    modifier: Modifier = Modifier,
    isSelf: Boolean = false,
) {
    val view = room.seat(seat)
    val isTurn = room.phase == "PLAYING" && state.turn?.seat == seat
    val isDealer = room.game.dealerSeat == seat
    val count = state.handCounts.getOrElse(seat) { if (isSelf) state.hand.size else 0 }
    val gotPoints = state.seatPoints.getOrElse(seat) { 0 }
    val remain = rememberRemainSeconds(state.turn?.deadline, 30)
    val nick = view?.nickname?.takeIf { it.isNotBlank() } ?: "座位$seat"
    val avatar = if (isSelf) 24.dp else 25.dp

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isTurn) HuolongPalette.TablePanel else HuolongPalette.TablePanel.copy(alpha = 0.82f))
            .border(
                1.dp,
                if (isTurn) HuolongPalette.GoldBright else HuolongPalette.Gold.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(avatar + 4.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(avatar)
                    .clip(CircleShape)
                    .background(seatGradient(view?.isBot == true))
                    .border(if (isTurn) 1.8.dp else 1.2.dp, if (isTurn) HuolongPalette.GoldBright else Color(0x88EAD7A8), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    nick.take(1),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.Cream,
                )
            }
            if (isDealer) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE39A), Color(0xFFD29A3B))))
                        .padding(horizontal = 2.dp),
                ) {
                    Text("庄", fontSize = 7.sp, lineHeight = 8.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.Ink)
                }
            }
            if (view?.autoPlay == true && view?.isBot != true) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .clip(RoundedCornerShape(4.dp))
                        .background(HuolongPalette.PanelDeep)
                        .padding(horizontal = 2.dp),
                ) {
                    Text("托", fontSize = 6.5.sp, lineHeight = 7.5.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.GoldBright)
                }
            }
            if (isTurn) {
                // 0.12.0 学欢乐斗地主：头像右下角金色小闹钟
                Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                    GoldAlarmClock(remain, size = 18.dp)
                }
            }
        }
        Spacer(Modifier.width(3.dp))
        Column(modifier = Modifier.widthIn(max = if (isSelf) 50.dp else 62.dp)) {
            Text(
                text = nick,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isTurn) HuolongPalette.GoldBright else HuolongPalette.Cream,
                fontWeight = if (isTurn) FontWeight.Bold else FontWeight.SemiBold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(role, fontSize = 8.sp, lineHeight = 9.sp, color = HuolongPalette.Muted)
                if (!isSelf) {
                    Text(" · 剩${count}张", fontSize = 8.sp, lineHeight = 9.sp, color = HuolongPalette.Muted, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(HuolongPalette.PanelDeep.copy(alpha = 0.8f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("抓", fontSize = 8.sp, lineHeight = 10.sp, color = HuolongPalette.Muted)
            Spacer(Modifier.width(2.dp))
            Text("$gotPoints", fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
        }
    }
}

/** 紧凑竖向座位：上家（左）/下家（右） */
@Composable
private fun CompactSeatSide(
    room: RoomState,
    state: UiState,
    seat: Int,
    role: String,
    modifier: Modifier = Modifier,
) {
    val view = room.seat(seat)
    val isTurn = room.phase == "PLAYING" && state.turn?.seat == seat
    val isDealer = room.game.dealerSeat == seat
    val count = state.handCounts.getOrElse(seat) { 0 }
    val gotPoints = state.seatPoints.getOrElse(seat) { 0 }
    val remain = rememberRemainSeconds(state.turn?.deadline, 30)
    val nick = view?.nickname?.takeIf { it.isNotBlank() } ?: "座位$seat"
    val avatar = 27.dp

    Column(
        modifier = modifier
            .width(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isTurn) HuolongPalette.TablePanel else HuolongPalette.TablePanel.copy(alpha = 0.72f))
            .border(
                1.dp,
                if (isTurn) HuolongPalette.GoldBright else HuolongPalette.Gold.copy(alpha = 0.25f),
                RoundedCornerShape(10.dp),
            )
            .padding(vertical = 3.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(avatar + 6.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(avatar)
                    .shadow(if (isTurn) 4.dp else 0.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(seatGradient(view?.isBot == true))
                    .border(if (isTurn) 1.8.dp else 1.2.dp, if (isTurn) HuolongPalette.GoldBright else Color(0x88EAD7A8), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    nick.take(1),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.Cream,
                )
            }
            if (isDealer) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE39A), Color(0xFFD29A3B))))
                        .padding(horizontal = 2.dp),
                ) {
                    Text("庄", fontSize = 7.sp, lineHeight = 8.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.Ink)
                }
            }
            if (view?.autoPlay == true && view?.isBot != true) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .clip(RoundedCornerShape(4.dp))
                        .background(HuolongPalette.PanelDeep)
                        .padding(horizontal = 2.dp),
                ) {
                    Text("托", fontSize = 6.5.sp, lineHeight = 7.5.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.GoldBright)
                }
            }
            if (isTurn) {
                Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                    GoldAlarmClock(remain, size = 18.dp)
                }
            }
        }
        Text(
            text = nick,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            color = if (isTurn) HuolongPalette.GoldBright else HuolongPalette.Cream,
            fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = "$role · 剩$count",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            color = HuolongPalette.Muted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(1.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(HuolongPalette.PanelDeep.copy(alpha = 0.8f))
                .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.28f), RoundedCornerShape(7.dp))
                .padding(horizontal = 4.dp, vertical = 0.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("抓", fontSize = 7.5.sp, lineHeight = 9.sp, color = HuolongPalette.Muted)
            Spacer(Modifier.width(2.dp))
            Text("$gotPoints", fontSize = 9.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
        }
    }
}

/** 紧凑中央状态：最多两行信息 + 一枚倒计时胶囊 */
@Composable
private fun CompactCenterStatus(
    room: RoomState,
    state: UiState,
    shortTable: Boolean,
    modifier: Modifier = Modifier,
    deskTrick: List<TrickPlay> = state.trick,
) {
    val phase = room.phase
    val mySeat = room.mySeat
    val remainWindow = rememberRemainSeconds(state.windowDeadline)
    val remainTurn = rememberRemainSeconds(state.turn?.deadline, 30)
    val muted = HuolongPalette.Muted

    Box(
        modifier = modifier
            .widthIn(min = 104.dp, max = 142.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(HuolongPalette.TablePanel)
            .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (phase) {
                "DECLARE" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("亮 主", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright, letterSpacing = 1.sp)
                        GoldAlarmClock(remainWindow, size = 22.dp)
                    }
                    Text(
                        if (state.hand.size < 39) "发牌中 ${state.hand.size}/39" else "选大王亮主",
                        fontSize = 8.5.sp, lineHeight = 11.sp, color = muted, maxLines = 1,
                    )
                }
                "BURY" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("庄家埋底", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                        GoldAlarmClock(remainWindow, size = 22.dp)
                    }
                    Text(
                        if (room.game.dealerSeat == mySeat) "请选 6 张埋底" else "等${nickOf(room, room.game.dealerSeat).take(4)}…",
                        fontSize = 8.5.sp, lineHeight = 11.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                "KOUWANG" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("扣王·摘星", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                        GoldAlarmClock(remainWindow, size = 22.dp)
                    }
                    Text(
                        if (state.zhaixingSubmittedCount > 0) "已表态 ${state.zhaixingSubmittedCount} 人" else "大王可扣入底牌",
                        fontSize = 8.5.sp, lineHeight = 11.sp, color = muted, maxLines = 1,
                    )
                }
                "PLAYING" -> {
                    val turn = state.turn
                    if (turn == null) {
                        Text("等待出牌…", fontSize = 10.sp, color = muted)
                    } else {
                        // 0.9.0：中央只留墩数与倒计时，不再显示「轮到你出牌/轮到谁」（提示移到底部操作条）
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "第 ${turn.trickIndex + 1} 轮",
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = HuolongPalette.Cream,
                                maxLines = 1,
                            )
                            GoldAlarmClock(remainTurn, size = 22.dp)
                        }
                        val tablePts = trickPoints(deskTrick)
                        // 0.7.0 桌面分脉冲：出到分牌时弹一下
                        val tablePulse = remember { Animatable(1f) }
                        LaunchedEffect(tablePts) {
                            if (tablePts > 0) {
                                tablePulse.snapTo(1.5f)
                                tablePulse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 260f))
                            } else {
                                tablePulse.snapTo(1f)
                            }
                        }
                        Row(
                            modifier = Modifier.padding(top = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text("桌面", fontSize = 8.5.sp, lineHeight = 10.sp, color = muted)
                            Text(
                                "$tablePts",
                                modifier = Modifier.graphicsLayer {
                                    scaleX = tablePulse.value
                                    scaleY = tablePulse.value
                                },
                                fontSize = 10.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (tablePts > 0) HuolongPalette.GoldBright else HuolongPalette.Cream,
                                maxLines = 1,
                            )
                            if (!shortTable) {
                                Text(
                                    "· 闲家 ${state.xianPoints}/$XIAN_THRESHOLD",
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    color = muted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                else -> Text(phaseText(phase), fontSize = 10.sp, color = muted)
            }
        }
    }
}

@Composable
private fun MiniTimer(remain: Int) {
    // 0.12.0：统一换成金色 3D 小闹钟（保留函数壳，旧调用不再使用）
    GoldAlarmClock(remain, size = 22.dp)
}

/**
 * 手机横屏底部托盘：一行操作条（提示/清除/出牌/托管状态）+ 两行手牌全显。
 * 手牌区高度随牌数自适应；托管中压暗手牌，操作条显示「取消托管」，点牌面也可取消。
 */
@Composable
internal fun CompactHandDock(
    room: RoomState,
    state: UiState,
    store: GameStore,
    hand: List<Card>,
    selected: Set<String>,
    selectedCards: List<Card>,
    enabled: Boolean,
    selectable: (Card) -> Boolean,
    level: String,
    trumpSuit: String?,
    isMyTurn: Boolean,
    hintNote: String?,
    canHint: Boolean,
    autoPlay: Boolean,
    /** 0.17.0：档位（紧凑横屏手牌尺寸与操作条尺寸） */
    bucket: TableBucket = TableBucket.HC,
    /** 0.13.0 横屏一体化：手牌直接铺在全屏牌桌背景上，不再套一层独立托盘框 */
    seamless: Boolean = false,
    onToggle: (Card) -> Unit,
    onHint: () -> Unit,
    onClear: () -> Unit,
    onCancelAuto: () -> Unit,
    voiceBar: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    // 0.9.0：轮到自己时托盘金边呼吸高亮
    val turnOn = isMyTurn && !autoPlay
    val dockPulse = if (turnOn) {
        val inf = rememberInfiniteTransition(label = "cdock-turn")
        val v by inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(620, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "cdock-turn-alpha",
        )
        v
    } else 0f
    Column(
        modifier = if (seamless) {
            Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelDeep)))
                .border(
                    if (turnOn) 1.8.dp else 1.dp,
                    HuolongPalette.GoldBright.copy(alpha = if (turnOn) 0.5f + 0.5f * dockPulse else 0.38f),
                    shape,
                )
                .padding(horizontal = 5.dp, vertical = 3.dp)
        },
    ) {
        ActionBar(
            room = room,
            state = state,
            store = store,
            selected = selectedCards,
            hand = hand,
            level = level,
            trumpSuit = trumpSuit,
            isMyTurn = isMyTurn,
            hintNote = hintNote,
            canHint = canHint,
            landscape = true,
            compact = true,
            bucket = bucket,
            autoPlay = autoPlay,
            onCancelAuto = onCancelAuto,
            onHint = onHint,
            onClear = onClear,
            voiceBar = voiceBar,
        )
        if (!seamless) Spacer(Modifier.height(1.dp))
        // 0.11.0：高度随自适应手牌收缩/展开（不再写死 116dp）
        Box(Modifier.fillMaxWidth()) {
            CompactHandGrid(
                hand = hand,
                selected = selected,
                enabled = enabled,
                selectable = selectable,
                level = level,
                trumpSuit = trumpSuit,
                bucket = bucket,
                modifier = Modifier.fillMaxWidth().alpha(if (autoPlay) 0.38f else 1f),
                onToggle = onToggle,
            )
            if (autoPlay) {
                // 0.11.0：只压暗不盖字，点牌面任意处也可取消托管（提示语在操作条）
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x33101814))
                        .clickable(onClick = onCancelAuto),
                )
            }
        }
    }
}

/**
 * 紧凑两行手牌（0.11.0）：交给 [handLayout] 自适应——单行时用 34~38dp 宽尽量铺满宽度；
 * 牌多拆两行，每行单独居中；超过容量才叠压并切换紧凑牌面。
 */
@Composable
private fun CompactHandGrid(
    hand: List<Card>,
    selected: Set<String>,
    enabled: Boolean,
    selectable: (Card) -> Boolean,
    level: String,
    trumpSuit: String?,
    bucket: TableBucket = TableBucket.HC,
    modifier: Modifier = Modifier,
    onToggle: (Card) -> Unit,
) {
    val sidePad = 2.dp
    val hm = tableMetrics(bucket).hand
    BoxWithConstraints(modifier) {
        // 0.17.0：紧凑横屏手牌尺寸统一来自 TableLayoutSpec（34~42dp，两行封顶 38dp）
        val layout = handLayout(
            availWidth = (maxWidth - sidePad * 2).value,
            count = hand.size,
            minCardW = hm.minCardW,
            maxCardW = hm.maxCardW,
            gap = hm.gap,
            maxGap = hm.maxGap,
            fanOverlap = hm.fanOverlap,
            twoRowMaxCardW = hm.twoRowMaxCardW,
        )
        val cardW = layout.cardW.dp
        val cardH = layout.cardH.dp
        val step = layout.step.dp
        val rowBoxH = cardH + 5.dp
        val availWidth = maxWidth - sidePad * 2
        val chunks = if (hand.isEmpty()) emptyList() else hand.chunked(layout.perRow.coerceAtLeast(1))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            chunks.forEachIndexed { chunkIndex, chunk ->
                val chunkWidth = step * (chunk.size - 1).coerceAtLeast(0) + cardW
                val startX = if (chunkWidth < availWidth) (availWidth - chunkWidth) / 2 else 0.dp
                Box(modifier = Modifier.fillMaxWidth().height(rowBoxH)) {
                    chunk.forEachIndexed { index, card ->
                        val isSel = card.id in selected
                        val canTap = enabled && selectable(card)
                        HandCardFace(
                            card = card,
                            selected = isSel,
                            trump = isTrumpCard(card, level, trumpSuit),
                            dense = layout.dense,
                            width = cardW,
                            height = cardH,
                            modifier = Modifier
                                .offset(x = sidePad + startX + step * index.toFloat(), y = 4.dp)
                                .alpha(if (enabled && !canTap) 0.78f else 1f)
                                .clickable(enabled = canTap) { onToggle(card) },
                        )
                    }
                }
                if (chunkIndex < chunks.lastIndex) Spacer(Modifier.height(0.dp))
            }
        }
    }
}