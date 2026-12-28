package com.datong.huolong.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datong.huolong.data.GameStore
import com.datong.huolong.data.LinkState
import com.datong.huolong.data.Prefs
import com.datong.huolong.data.UiState

/**
 * 登录入口页（0.6.8）：干净的品牌启动页，只保留昵称与「进入游戏」。
 * 服务器地址与证书指纹内置默认值，不再展示测试服链接/技术说明。
 */
@Composable
fun ConnectScreen(state: UiState, store: GameStore) {
    var nick by remember { mutableStateOf(state.nickname) }
    val connecting = state.link == LinkState.CONNECTING || state.link == LinkState.RETRYING

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minH = maxHeight
        val shortLandscape = maxWidth > maxHeight && maxHeight < 520.dp
        if (shortLandscape) {
            // 手机横屏短屏：左右双栏，首屏不用滚动即可点「进入游戏」
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(0.9f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(listOf(HuolongPalette.Hint, HuolongPalette.PanelDeep)),
                                )
                                .border(1.5.dp, HuolongPalette.Gold, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "龙",
                                color = HuolongPalette.GoldBright,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Serif,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "大同攉龙",
                            fontSize = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif,
                            color = HuolongPalette.OnBackdropAccent,
                            letterSpacing = 3.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "晋北乡情  ·  三副牌  ·  四人联机",
                            fontSize = 10.5.sp,
                            color = HuolongPalette.OnBackdropMuted,
                            letterSpacing = 1.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.width(40.dp).height(1.dp).background(
                                    Brush.horizontalGradient(listOf(Color.Transparent, HuolongPalette.OnBackdropAccent)),
                                ),
                            )
                            Text(" ◆ ", fontSize = 8.sp, color = HuolongPalette.OnBackdropAccent, modifier = Modifier.padding(horizontal = 1.dp))
                            Box(
                                Modifier.width(40.dp).height(1.dp).background(
                                    Brush.horizontalGradient(listOf(HuolongPalette.OnBackdropAccent, Color.Transparent)),
                                ),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OrientationToggle()
                    }
                    Column(
                        modifier = Modifier.weight(1.1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OrnamentCard(modifier = Modifier.fillMaxWidth(), padding = 12) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "牌桌昵称",
                                    fontSize = 11.sp,
                                    color = HuolongPalette.Gold,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(5.dp))
                                OutlinedTextField(
                                    value = nick,
                                    onValueChange = { if (it.length <= 16) nick = it },
                                    placeholder = { Text("输入你的昵称", color = HuolongPalette.Muted.copy(alpha = 0.7f)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    enabled = !connecting,
                                    colors = connectFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                GoldButton(
                                    onClick = { store.connect(Prefs.DEFAULT_URL, nick.trim(), Prefs.DEFAULT_PIN) },
                                    enabled = !connecting && nick.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = if (connecting) "正在进入牌桌…" else "进入游戏",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 2.sp,
                                    )
                                }
                            }
                        }
                        if (connecting) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(HuolongPalette.Panel)
                                    .border(1.dp, HuolongPalette.PanelBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = HuolongPalette.Gold,
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    state.linkHint.ifBlank { "正在连接牌桌…" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HuolongPalette.Cream,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(7.dp))
                                GhostButton(
                                    onClick = { store.cancelConnect() },
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text("取消", fontSize = 11.sp)
                                }
                            }
                        } else if (state.linkHint.isNotBlank()) {
                            Text(
                                text = state.linkHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = HuolongPalette.OnBackdropMuted,
                                textAlign = TextAlign.Center,
                            )
                        }
                        state.notice?.let {
                            Box(Modifier.fillMaxWidth()) { NoticeBar(it) { store.clearNotice() } }
                        }
                    }
                }
            }
        } else {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minH)
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) { OrientationToggle() }

                // 品牌徽章：双层金环 + 龙纹字
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(HuolongPalette.Hint, HuolongPalette.PanelDeep)),
                        )
                        .border(2.dp, HuolongPalette.Gold, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "龙",
                            color = HuolongPalette.GoldBright,
                            fontSize = 46.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "大同攉龙",
                    style = MaterialTheme.typography.headlineLarge,
                    color = HuolongPalette.OnBackdropAccent,
                    textAlign = TextAlign.Center,
                    letterSpacing = 4.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "晋北乡情  ·  三副牌  ·  四人联机",
                    style = MaterialTheme.typography.bodySmall,
                    color = HuolongPalette.OnBackdropMuted,
                    textAlign = TextAlign.Center,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(64.dp).height(1.dp).background(
                            Brush.horizontalGradient(listOf(Color.Transparent, HuolongPalette.OnBackdropAccent)),
                        ),
                    )
                    Text(" ◆ ", fontSize = 9.sp, color = HuolongPalette.OnBackdropAccent, modifier = Modifier.padding(horizontal = 2.dp))
                    Box(
                        Modifier.width(64.dp).height(1.dp).background(
                            Brush.horizontalGradient(listOf(HuolongPalette.OnBackdropAccent, Color.Transparent)),
                        ),
                    )
                }

                Spacer(Modifier.height(18.dp))
                OrnamentCard(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(), padding = 18) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "牌桌昵称",
                            fontSize = 12.sp,
                            color = HuolongPalette.Gold,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = nick,
                            onValueChange = { if (it.length <= 16) nick = it },
                            placeholder = { Text("输入你的昵称", color = HuolongPalette.Muted.copy(alpha = 0.7f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            enabled = !connecting,
                            colors = connectFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        GoldButton(
                            onClick = { store.connect(Prefs.DEFAULT_URL, nick.trim(), Prefs.DEFAULT_PIN) },
                            enabled = !connecting && nick.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = if (connecting) "正在进入牌桌…" else "进入游戏",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp,
                            )
                        }
                    }
                }

                if (connecting) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(HuolongPalette.Panel)
                            .border(1.dp, HuolongPalette.PanelBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = HuolongPalette.Gold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.linkHint.ifBlank { "正在连接牌桌…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = HuolongPalette.Cream,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        GhostButton(
                            onClick = { store.cancelConnect() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("取消", fontSize = 12.sp)
                        }
                    }
                } else if (state.linkHint.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.linkHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = HuolongPalette.OnBackdropMuted,
                        textAlign = TextAlign.Center,
                    )
                }

                state.notice?.let {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.widthIn(max = 420.dp)) { NoticeBar(it) { store.clearNotice() } }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    text = "内测版 · 熟人相聚，轻松打牌",
                    fontSize = 11.sp,
                    color = HuolongPalette.OnBackdropMuted.copy(alpha = 0.75f),
                )
            }
        }
        }
    }
}

@Composable
private fun connectFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = HuolongPalette.Cream,
    unfocusedTextColor = HuolongPalette.Cream,
    disabledTextColor = HuolongPalette.Cream.copy(alpha = 0.6f),
    focusedBorderColor = HuolongPalette.PrimaryBright,
    unfocusedBorderColor = HuolongPalette.PanelBorder,
    disabledBorderColor = HuolongPalette.PanelBorder.copy(alpha = 0.5f),
    cursorColor = HuolongPalette.PrimaryBright,
    focusedContainerColor = HuolongPalette.PanelSoft,
    unfocusedContainerColor = HuolongPalette.PanelSoft,
    disabledContainerColor = HuolongPalette.PanelSoft.copy(alpha = 0.6f),
    focusedLabelColor = HuolongPalette.GoldBright,
    unfocusedLabelColor = HuolongPalette.Muted,
    focusedPlaceholderColor = HuolongPalette.Muted.copy(alpha = 0.8f),
    unfocusedPlaceholderColor = HuolongPalette.Muted.copy(alpha = 0.7f),
)