package com.datong.huolong.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datong.huolong.data.GameStore
import com.datong.huolong.data.PublicRoomInfo
import com.datong.huolong.data.UiState
import com.datong.huolong.data.phaseText
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * 0.22.0 方案 A 大厅：去「框套框」，把玩家身份、两种开局方式与最近公告按主次平铺；
 * 颜色全部走主题 token，B 大同灯会 / C 云冈石青切换后立即换肤。
 */
@Composable
fun LobbyScreen(state: UiState, store: GameStore) {
    var createPwd by remember { mutableStateOf("") }
    var roomCode by remember { mutableStateOf("") }
    var joinPwd by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf(state.nickname) }
    var showRules by remember { mutableStateOf(false) }
    var showRecords by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    val theme = themeById(state.themeId)

    // 0.24.0 自由联机：在大厅轮询 10 张公共牌桌的实时人数/状态（离开大厅自动停止）
    LaunchedEffect(state.link) {
        while (true) {
            store.refreshPublicRooms()
            delay(3000)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
        val wide = maxWidth >= 640.dp
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // ---- 品牌区：主题色直接落在背景上，不用重卡片包住 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(HuolongPalette.Primary)
                        .border(1.5.dp, HuolongPalette.PrimaryBright, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "龙",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = HuolongPalette.OnPrimary,
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "大同攉龙",
                        style = MaterialTheme.typography.headlineMedium,
                        color = HuolongPalette.OnBackdrop,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        "晋北牌局 · 好友联机大厅",
                        style = MaterialTheme.typography.bodySmall,
                        color = HuolongPalette.OnBackdropMuted,
                    )
                }
                if (!wide && !landscape) {
                    TextButton(
                        onClick = {
                            store.updateNickname(nick)
                            store.disconnect()
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                    ) {
                        Text("断开", fontSize = 12.sp, color = HuolongPalette.OnBackdropMuted)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LobbyActionPill("战绩", onClick = { showRecords = true })
                LobbyActionPill("主题 · ${theme.name}", highlight = true, onClick = { showThemes = true })
                LobbyActionPill("规则", onClick = { showRules = true })
                Spacer(Modifier.weight(1f))
                OrientationToggle()
                if (wide || landscape) {
                    TextButton(
                        onClick = {
                            store.updateNickname(nick)
                            store.disconnect()
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                    ) {
                        Text("断开", fontSize = 12.sp, color = HuolongPalette.OnBackdropMuted)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = HuolongPalette.Panel,
                border = BorderStroke(1.dp, HuolongPalette.PanelBorder),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("昵称", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.Gold)
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = nick,
                        onValueChange = {
                            nick = it
                            store.updateNickname(it)
                        },
                        placeholder = { Text("输入牌桌昵称", fontSize = 13.sp, color = HuolongPalette.Muted.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = lobbyFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            state.notice?.let {
                Spacer(Modifier.height(10.dp))
                NoticeBar(it) { store.clearNotice() }
            }

            // ---- 0.24.0 自由联机：免密码公共牌桌（固定 10 张，随时点一张上桌） ----
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = HuolongPalette.Panel,
                border = BorderStroke(1.dp, HuolongPalette.PanelBorder.copy(alpha = 0.7f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "自由联机 · 公共牌桌",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = HuolongPalette.GoldBright,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.publicRooms.isEmpty()) "正在获取…"
                            else "空位可加入 ${state.publicRooms.count { it.joinable }}/10",
                            fontSize = 10.5.sp,
                            color = HuolongPalette.Muted,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "刷新",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { store.refreshPublicRooms() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = HuolongPalette.Gold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (state.publicRooms.isEmpty()) {
                        Text(
                            "免密码上桌：拉上牌友各点同一张桌，进房后点准备，房主开局。",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = HuolongPalette.Muted,
                        )
                    } else {
                        val cols = if (wide) 5 else 2
                        state.publicRooms.chunked(cols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                rowItems.forEach { info ->
                                    PublicRoomCell(
                                        info = info,
                                        enabled = info.joinable && !state.busy,
                                        modifier = Modifier.weight(1f),
                                        onClick = { store.joinPublicRoom(info.roomCode) },
                                    )
                                }
                                repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "10 张公共牌桌免密码、可自由进出；对局中或坐满的桌暂时不可加入，空桌自动复位。",
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = HuolongPalette.Muted,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            val entryShape = RoundedCornerShape(18.dp)
            val createBlock: @Composable () -> Unit = {
                EntryCard(
                    seal = "建",
                    title = "创建房间",
                    subtitle = "当房主 · 可补机器人 / 踢人 / 解散 / 选规则",
                    shape = entryShape,
                ) {
                    OutlinedTextField(
                        value = createPwd,
                        onValueChange = { createPwd = it },
                        label = { Text("房间密码（4–32 位）") },
                        singleLine = true,
                        colors = lobbyFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    GoldButton(
                        onClick = { store.createRoom(createPwd) },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("建房并成为房主", fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "房间只靠 6 位房间码 + 密码进入；发牌后即可叫牌、埋底、扣王。",
                        style = MaterialTheme.typography.bodySmall,
                        color = HuolongPalette.Muted,
                    )
                }
            }
            val joinBlock: @Composable () -> Unit = {
                EntryCard(
                    seal = "入",
                    title = "加入房间",
                    subtitle = "输入好友发来的 6 位房间码",
                    shape = entryShape,
                ) {
                    OutlinedTextField(
                        value = roomCode,
                        onValueChange = { roomCode = it.uppercase(Locale.US) },
                        label = { Text("房间码") },
                        singleLine = true,
                        colors = lobbyFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = joinPwd,
                        onValueChange = { joinPwd = it },
                        label = { Text("房间密码") },
                        singleLine = true,
                        colors = lobbyFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(
                        onClick = { store.joinRoom(roomCode, joinPwd) },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("加入房间", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            if (wide && landscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1f)) { createBlock() }
                    Column(Modifier.weight(1f)) { joinBlock() }
                }
            } else {
                createBlock()
                Spacer(Modifier.height(12.dp))
                joinBlock()
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = HuolongPalette.PanelSoft,
                border = BorderStroke(1.dp, HuolongPalette.PanelBorder.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text("公告", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.Gold)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        state.log.lastOrNull()?.text ?: "暂无公告，开局后会显示牌桌动态",
                        style = MaterialTheme.typography.bodySmall,
                        color = HuolongPalette.Muted,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showRules) RulesDialog(fastLevel = true) { showRules = false }
    if (showRecords) {
        AlertDialog(
            onDismissRequest = { showRecords = false },
            containerColor = HuolongPalette.Dialog,
            title = { Text("本地战绩（共 ${state.records.size} 局）", color = HuolongPalette.GoldBright) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (state.records.isEmpty()) {
                        Text("还没有完赛记录，打一局就会记在这里。", color = HuolongPalette.Muted, fontSize = 13.sp)
                    } else {
                        state.records.forEach { line ->
                            Text(line, color = HuolongPalette.Cream, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (state.records.isNotEmpty()) {
                        TextButton(onClick = { store.clearRecords() }) { Text("清空", color = HuolongPalette.Muted) }
                    }
                    TextButton(onClick = { showRecords = false }) { Text("关闭", color = HuolongPalette.Gold) }
                }
            },
        )
    }
    if (showThemes) {
        ThemePickerDialog(
            currentThemeId = theme.id,
            onSelect = { store.selectTheme(it) },
            onDismiss = { showThemes = false },
        )
    }
}

/** 0.24.0 自由联机：一张公共牌桌卡片（人数、状态、点一下直接上桌） */
@Composable
private fun PublicRoomCell(
    info: PublicRoomInfo,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val accent = when {
        info.joinable -> HuolongPalette.Primary
        info.inRound -> HuolongPalette.Hint
        else -> HuolongPalette.Muted
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (enabled) HuolongPalette.PanelSoft else HuolongPalette.PanelSoft.copy(alpha = 0.55f),
            )
            .border(
                1.dp,
                if (enabled) HuolongPalette.Primary.copy(alpha = 0.55f) else HuolongPalette.PanelBorder.copy(alpha = 0.45f),
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                info.name.ifBlank { "自由牌桌" },
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) HuolongPalette.Cream else HuolongPalette.Muted,
                maxLines = 1,
            )
            Text(
                "${info.occupied}/${info.maxPlayers}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            when {
                info.inRound -> "对局中 · ${phaseText(info.phase)}"
                info.occupied >= info.maxPlayers -> "已坐满 · 等人离开"
                info.occupied == 0 -> "空桌 · 点一下上桌"
                else -> "等人 · 点一下上桌"
            },
            fontSize = 10.sp,
            color = if (enabled) HuolongPalette.Primary else HuolongPalette.Muted,
            maxLines = 1,
        )
        if (info.hostNickname.isNotBlank() && !info.inRound) {
            Text(
                "房主 ${info.hostNickname}",
                fontSize = 9.5.sp,
                color = HuolongPalette.Muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LobbyActionPill(
    text: String,
    onClick: () -> Unit,
    highlight: Boolean = false,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (highlight) HuolongPalette.Panel else HuolongPalette.PanelSoft)
            .border(1.dp, if (highlight) HuolongPalette.PrimaryBright.copy(alpha = 0.8f) else HuolongPalette.PanelBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlight) HuolongPalette.GoldBright else HuolongPalette.Cream,
            maxLines = 1,
        )
    }
}

@Composable
private fun EntryCard(
    seal: String,
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, HuolongPalette.PanelBorder),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(HuolongPalette.Panel, HuolongPalette.PanelSoft),
                    ),
                )
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(HuolongPalette.Primary.copy(alpha = 0.18f))
                        .border(1.dp, HuolongPalette.Primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        seal,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = HuolongPalette.GoldBright,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        color = HuolongPalette.GoldBright,
                    )
                    Text(
                        subtitle,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = HuolongPalette.Muted,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun lobbyFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = HuolongPalette.Cream,
    unfocusedTextColor = HuolongPalette.Cream,
    focusedBorderColor = HuolongPalette.PrimaryBright,
    unfocusedBorderColor = HuolongPalette.PanelBorder,
    focusedLabelColor = HuolongPalette.GoldBright,
    unfocusedLabelColor = HuolongPalette.Muted,
    focusedPlaceholderColor = HuolongPalette.Muted.copy(alpha = 0.7f),
    unfocusedPlaceholderColor = HuolongPalette.Muted.copy(alpha = 0.7f),
    cursorColor = HuolongPalette.GoldBright,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
)