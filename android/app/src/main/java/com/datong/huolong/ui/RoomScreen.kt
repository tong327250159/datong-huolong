package com.datong.huolong.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.datong.huolong.data.GameStore
import com.datong.huolong.data.RoomState
import com.datong.huolong.data.SeatView
import com.datong.huolong.data.UiState
import com.datong.huolong.data.phaseText
import com.datong.huolong.data.suitName
import com.datong.huolong.data.suitText

/**
 * 房间页总入口：
 * - 对局中（DEALING / DECLARE / BURY / KOUWANG / PLAYING / SETTLING）→ 牌桌页 [GameTableScreen]；
 * - WAITING / FINISHED → 准备大厅 [WaitingRoomScreen]。
 */
@Composable
fun RoomScreen(state: UiState, store: GameStore) {
    val room = state.room ?: return
    if (room.inRound) {
        GameTableScreen(state, store)
    } else {
        WaitingRoomScreen(state, store)
    }
}

/**
 * 0.14.0 等待房间页精简（一屏放下）：
 * - 删掉无意义的 S0/S1 座位英文编号、整块「对局信息」长列表和「系统公告」日志列表；
 * - 顶部「房间码 XXXX」加用途说明（点一下可复制），状态只用一个小胶囊；
 * - 四个座位改成紧凑横排小卡（头像 + 昵称 + 角色 + 准备状态 + 移出），2×2 两行；
 * - 级别/主/积分合成一行紧凑信息条；按钮分两行右对齐排布，竖屏/横屏都不用滚动一页放下。
 */
@Composable
private fun WaitingRoomScreen(state: UiState, store: GameStore) {
    val room = state.room ?: return
    val me = room.mySeat
    val amHost = room.hostSeat == me
    val myView = room.seat(me)
    val idle = room.phase == "WAITING" || room.phase == "FINISHED"
    val emptySeats = 4 - room.seats.count { it.occupied }
    var showRules by remember { mutableStateOf(false) }
    var inviteText by remember { mutableStateOf<String?>(null) }
    var pendingLiveVoice by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (store.setLiveVoiceEnabled(true)) {
                store.postNotice("实时连麦已开启：同桌 4 人可同时说话，牌桌操作条点「连麦」可静音")
            } else {
                store.postNotice("无法启动麦克风，实时连麦未开启；请检查是否被其他应用占用")
            }
        } else {
            store.postNotice("未授予麦克风权限，实时连麦不可用；可在系统设置中为本应用开启麦克风权限")
        }
        pendingLiveVoice = false
    }
    val toggleLiveVoice: () -> Unit = {
        if (state.liveVoiceEnabled) {
            store.setLiveVoiceEnabled(false)
            store.postNotice("实时连麦已关闭（按住说话语音消息仍可使用）")
        } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (store.setLiveVoiceEnabled(true)) {
                store.postNotice("实时连麦已开启：同桌 4 人可同时说话，牌桌操作条点「连麦」可静音")
            } else {
                store.postNotice("无法启动麦克风，实时连麦未开启；请检查是否被其他应用占用")
            }
        } else {
            pendingLiveVoice = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val inviteBody = remember(room.roomCode, state.roomPassword, state.serverUrl, room.isPublic, room.publicName) {
        if (room.isPublic) {
            "来「大同攉龙」自由联机！\n公共牌桌：${room.publicName.ifBlank { "自由牌桌" }}（桌号 ${room.roomCode}）\n免密码：打开大厅找到「自由联机 · 公共牌桌」里的同名牌桌，点一下直接上桌。\n服务器：${state.serverUrl.ifBlank { "wss://123.57.244.99:8080" }}"
        } else {
            buildInviteText(room.roomCode, state.roomPassword, state.serverUrl)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth > maxHeight && maxWidth >= 560.dp
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 14.dp else 10.dp, vertical = 8.dp),
        ) {
            // 顶栏：房间码（可点复制）+ 状态胶囊 + 规则/横竖屏/离开
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            if (room.isPublic) room.publicName.ifBlank { "自由牌桌" } else "房间码 ${room.roomCode}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif,
                            color = HuolongPalette.OnBackdropAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { copyRoomCode(ctx, room.roomCode) },
                        )
                        MiniBadge(
                            if (room.isPublic) "自由联机 · ${room.roomCode}" else "${phaseText(room.phase)} · 第${room.roundNo}局",
                            HuolongPalette.GoldBright,
                        )
                    }
                    Text(
                        if (room.isPublic) "公共牌桌 · 免密码 · 同桌 4 人可在等待页/牌桌直接实时连麦"
                        else "好友加入时填这个房间码（点房间码可复制）",
                        fontSize = 10.5.sp,
                        color = HuolongPalette.OnBackdropMuted,
                    )
                }
                TextButton(
                    onClick = { showRules = true },
                    contentPadding = PaddingValues(horizontal = 5.dp),
                ) { Text("规则", fontSize = 12.sp, color = HuolongPalette.OnBackdropAccent) }
                OrientationToggle()
                TextButton(
                    onClick = { store.leave() },
                    contentPadding = PaddingValues(horizontal = 5.dp),
                ) { Text("离开", fontSize = 12.sp, color = HuolongPalette.OnBackdropMuted) }
            }

            state.notice?.let {
                Spacer(Modifier.height(4.dp))
                NoticeBar(it) { store.clearNotice() }
            }

            Spacer(Modifier.height(4.dp))
            RuleModeBar(room, amHost, store)
            Spacer(Modifier.height(4.dp))
            LiveVoiceBar(
                enabled = state.liveVoiceEnabled,
                liveCount = room.liveSeats.size,
                muted = state.liveMuted,
                onToggle = toggleLiveVoice,
                onMuteToggle = { store.setLiveMuted(!state.liveMuted) },
            )

            if (room.phase == "FINISHED") {
                val s = state.settlement
                val text = if (s != null && s.matchOver && s.matchWinner != null) {
                    val winner = if (s.matchWinner == room.myTeam) "我方" else "对方"
                    "本场结束：$winner 在 A 级赢下本局，获得整场胜利（我方 ${s.scores[room.myTeam]} : 对方 ${s.scores[1 - room.myTeam]}）"
                } else {
                    "本场结束"
                }
                Spacer(Modifier.height(6.dp))
                OrnamentCard(modifier = Modifier.fillMaxWidth(), padding = 8) {
                    Text(text, fontSize = 12.sp, color = HuolongPalette.GoldBright)
                }
            }

            Spacer(Modifier.height(if (wide) 6.dp else 8.dp))
            val seatsBlock: @Composable () -> Unit = {
                // 0.20.2：每排两卡用 IntrinsicSize.Min 等高对齐，排间距 8dp；
                // 防止左侧「房主」卡（昵称+房主徽章）与下一排「机器人」卡名字在字体放大/窄屏时竖向叠字。
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SeatCard(room, room.seat(me), "我方", amHost, store, Modifier.weight(1f).fillMaxHeight())
                        SeatCard(room, room.seat((me + 3) % 4), "上家", amHost, store, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SeatCard(room, room.seat((me + 2) % 4), "对家", amHost, store, Modifier.weight(1f).fillMaxHeight())
                        SeatCard(room, room.seat((me + 1) % 4), "下家", amHost, store, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            val actionBlock: @Composable () -> Unit = {
                Column {
                    val canResume = room.phase == "WAITING" && room.roundNo > 0 &&
                        state.settlement != null && state.settlement?.matchOver == false
                    if (canResume) {
                        GoldButton(
                            onClick = { store.nextRound() },
                            enabled = state.pending == null,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("继续下一局（第 ${room.roundNo + 1} 局）", fontSize = 13.sp) }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (idle) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldButton(
                                onClick = { store.setReady(!(myView?.ready ?: false)) },
                                modifier = Modifier.weight(1f),
                            ) { Text(if (myView?.ready == true) "取消准备" else "准备", fontSize = 13.sp) }
                            GhostButton(
                                onClick = { inviteText = inviteBody },
                                modifier = Modifier.weight(1f),
                            ) { Text("邀请好友", fontSize = 13.sp) }
                        }
                        if (amHost) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GhostButton(
                                    onClick = { store.fillBots() },
                                    enabled = emptySeats > 0,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        if (emptySeats > 0) "机器人补位（$emptySeats）" else "已坐满 4/4",
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                    )
                                }
                                GoldButton(
                                    onClick = { store.startGame() },
                                    enabled = room.allOccupied && room.allReady,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        if (room.allOccupied && room.allReady) "开始对局" else "等待全部准备",
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    when {
                                        emptySeats > 0 -> "还差 $emptySeats 人：可点「机器人补位」凑桌，机器人会自动准备"
                                        !room.allReady -> "人已到齐，全部准备后即可开局"
                                        else -> "人齐且已准备，点「开始对局」发牌"
                                    },
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    color = HuolongPalette.Muted,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!room.isPublic) {
                                    TextButton(
                                        onClick = { store.dissolve() },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    ) { Text("解散房间", fontSize = 11.sp, color = Color(0xFFFFB4AB)) }
                                }
                            }
                        } else {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (room.allOccupied && room.allReady) "已全部准备，等房主点「开始对局」" else "人齐且都准备后，由房主开始对局",
                                fontSize = 10.5.sp,
                                color = HuolongPalette.Muted,
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "对局进行中：掉线会自动托管，重连回到原座位并补回手牌。",
                                fontSize = 10.5.sp,
                                color = HuolongPalette.Muted,
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(onClick = { store.leave() }) { Text("离开并转托管", fontSize = 12.sp) }
                        }
                    }
                }
            }

            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1.05f)) {
                        seatsBlock()
                        Spacer(Modifier.height(6.dp))
                        RoomInfoLine(room)
                    }
                    Column(Modifier.weight(0.95f)) {
                        OrnamentCard(modifier = Modifier.fillMaxWidth(), padding = 10) {
                            actionBlock()
                        }
                    }
                }
            } else {
                seatsBlock()
                Spacer(Modifier.height(6.dp))
                RoomInfoLine(room)
                Spacer(Modifier.height(8.dp))
                OrnamentCard(modifier = Modifier.fillMaxWidth(), padding = 10) {
                    actionBlock()
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    if (showRules) RulesDialog(room.fastLevel) { showRules = false }
    inviteText?.let { text ->
        AlertDialog(
            onDismissRequest = { inviteText = null },
            containerColor = HuolongPalette.Dialog,
            title = { Text("邀请好友", color = HuolongPalette.GoldBright) },
            text = {
                Text(
                    text,
                    color = HuolongPalette.Cream,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("大同攉龙邀请", text))
                    Toast.makeText(ctx, "已复制邀请文本，发给好友吧", Toast.LENGTH_SHORT).show()
                    inviteText = null
                }) { Text("复制邀请", color = HuolongPalette.GoldBright) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        shareInvite(ctx, text)
                        inviteText = null
                    }) { Text("系统分享", color = HuolongPalette.Gold) }
                    TextButton(onClick = { inviteText = null }) {
                        Text("关闭", color = HuolongPalette.Muted)
                    }
                }
            },
        )
    }
}

/** 0.20.0 玩法选择条：房主在等待页/整场结束后可切换「原规则 / 速升规则」，其余玩家只读 */
@Composable
private fun RuleModeBar(room: RoomState, amHost: Boolean, store: GameStore) {
    val canSwitch = amHost && (room.phase == "WAITING" || room.phase == "FINISHED")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("玩法", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.OnBackdropAccent)
        ModeChip("原规则", selected = !room.fastLevel, enabled = canSwitch) { store.setRuleMode("standard") }
        ModeChip("速升规则", selected = room.fastLevel, enabled = canSwitch) { store.setRuleMode("fast") }
        Text(
            text = when {
                canSwitch -> "房主点击切换，开局后锁定"
                amHost -> "开局后不可切换"
                else -> "由房主选择"
            },
            fontSize = 9.5.sp,
            color = HuolongPalette.OnBackdropMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 0.24.0 等待页实时连麦开关：4 人同时说话，进牌桌后继续连麦 */
@Composable
private fun LiveVoiceBar(
    enabled: Boolean,
    liveCount: Int,
    muted: Boolean,
    onToggle: () -> Unit,
    onMuteToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("实时连麦", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.OnBackdropAccent)
        ModeChip(
            label = if (enabled) "已开 · ${liveCount} 人在麦" else "关",
            selected = enabled,
            enabled = true,
            onClick = onToggle,
        )
        if (enabled) {
            ModeChip(if (muted) "静音中" else "可发言", selected = !muted, enabled = true, onClick = onMuteToggle)
        }
        Text(
            if (enabled) "4 人同时说话 · 免提外放；按住说话语音消息仍保留"
            else "点击开启，和同桌 4 人实时连麦（关着也可用牌桌「语音」发语音消息）",
            fontSize = 9.5.sp,
            color = HuolongPalette.OnBackdropMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val color = if (selected) HuolongPalette.GoldBright else HuolongPalette.Cream
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) HuolongPalette.TablePanel else HuolongPalette.PanelSoft)
            .border(
                0.9.dp,
                if (selected) HuolongPalette.PrimaryBright else HuolongPalette.PanelBorder.copy(alpha = 0.65f),
                RoundedCornerShape(7.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = color, maxLines = 1)
    }
}

private fun copyRoomCode(ctx: Context, code: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("房间码", code))
    Toast.makeText(ctx, "房间码 $code 已复制", Toast.LENGTH_SHORT).show()
}

/** 生成邀请文本：只含房间码/密码/内测服地址，不含下载链接（APK 仅私下分发） */
private fun buildInviteText(roomCode: String, password: String, serverUrl: String): String {
    val url = serverUrl.ifBlank { "wss://123.57.244.99:8080" }
    val pwd = password.ifBlank { "（请向房主询问）" }
    return "来「大同攉龙」一起打牌！\n房间码：$roomCode\n房间密码：$pwd\n服务器：$url\n（需已安装内测包；仅限私下内测，勿公开转发）"
}

private fun shareInvite(ctx: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "大同攉龙邀请")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { ctx.startActivity(Intent.createChooser(intent, "邀请好友")) }
        .onFailure { Toast.makeText(ctx, "没有可用的分享应用，可改用「复制邀请」", Toast.LENGTH_SHORT).show() }
}

/** 0.14.0 紧凑座位卡：一行放下头像 + 昵称/房主 + 角色·状态 + 移出（不再显示 S0/S1 等英文座位号） */
@Composable
private fun SeatCard(
    room: RoomState,
    seat: SeatView?,
    label: String,
    amHost: Boolean,
    store: GameStore,
    modifier: Modifier = Modifier,
) {
    val occupied = seat?.occupied == true
    val isSelf = seat?.seat == room.mySeat && occupied
    val title = if (occupied) seat!!.nickname.ifBlank { "（未命名）" } else "空位"
    // 房主在未开局时可移出他人；自己不能被移出
    val kickableSeat = if (amHost && occupied && !room.inRound) {
        seat?.seat?.takeIf { it != room.hostSeat }
    } else null
    val border = BorderStroke(
        if (isSelf) 1.2.dp else 1.dp,
        if (isSelf) HuolongPalette.Gold.copy(alpha = 0.78f) else HuolongPalette.Line,
    )
    val avatarColors = when {
        !occupied -> listOf(Color(0xFF223B32), Color(0xFF162A23))
        seat?.isBot == true -> listOf(Color(0xFF2A6A58), Color(0xFF143D32))
        else -> listOf(Color(0xFFB1843D), Color(0xFF6E4C1C))
    }
    OrnamentCardSurface(modifier = modifier, border = border) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(avatarColors)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (occupied) title.take(1) else "空",
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = if (occupied) HuolongPalette.Cream else HuolongPalette.Muted.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.width(7.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        title,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (occupied) HuolongPalette.Cream else HuolongPalette.Muted.copy(alpha = 0.7f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (seat?.isHost == true) MiniBadge("房主", HuolongPalette.GoldBright)
                    if (seat != null && seat.seat in room.liveSeats) MiniBadge("连麦", HuolongPalette.HintBright)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        label,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = HuolongPalette.Gold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        "· ${seatStatus(seat)}",
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = seatStatusColor(seat),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (kickableSeat != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.8.dp, HuolongPalette.Gold.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .clickable { store.kick(kickableSeat) }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Text(
                        if (seat?.isBot == true) "移出" else "请出",
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = HuolongPalette.Gold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun OrnamentCardSurface(
    modifier: Modifier = Modifier,
    border: BorderStroke = BorderStroke(1.dp, HuolongPalette.Line),
    content: @Composable () -> Unit,
) {
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = HuolongPalette.Panel,
        border = border,
        tonalElevation = 0.dp,
        content = content,
    )
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(HuolongPalette.Panel)
            .border(0.6.dp, color.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(text, fontSize = 9.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1, softWrap = false)
    }
}

private fun seatStatus(seat: SeatView?): String {
    if (seat == null || !seat.occupied) return "等待加入"
    val parts = ArrayList<String>(3)
    parts.add(if (seat.ready) "已准备" else "未准备")
    if (seat.isBot) parts.add("机器人")
    else if (!seat.connected) parts.add("离线")
    else if (seat.autoPlay) parts.add("托管")
    return parts.joinToString(" · ")
}

private fun seatStatusColor(seat: SeatView?): Color = when {
    seat == null || !seat.occupied -> HuolongPalette.Muted.copy(alpha = 0.75f)
    seat.ready -> HuolongPalette.GoldBright
    else -> HuolongPalette.Muted
}

/** 0.14.0 一行紧凑对局信息：级别 / 主花色 / 双方级别 / 积分（替代原来的 9 行「对局信息」面板） */
@Composable
private fun RoomInfoLine(room: RoomState) {
    val g = room.game
    val myTeam = room.myTeam
    val text = buildString {
        append("级牌 ${g.level}")
        g.trumpSuit?.let { append(" · 主 ${suitText(it)}${suitName(it)}") }
        append(" · 级别 我${g.levels[myTeam]} : 对${g.levels[1 - myTeam]}")
        append(" · 积分 ${g.scores[myTeam]} : ${g.scores[1 - myTeam]}")
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = HuolongPalette.Cream,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(HuolongPalette.TablePanel)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}