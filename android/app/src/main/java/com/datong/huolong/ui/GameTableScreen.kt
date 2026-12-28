package com.datong.huolong.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.datong.huolong.data.BURY_COUNT
import com.datong.huolong.data.Card
import com.datong.huolong.data.CardCounter
import com.datong.huolong.data.ChatEvent
import com.datong.huolong.data.CounterGrid
import com.datong.huolong.data.GameStore
import com.datong.huolong.data.LogLine
import com.datong.huolong.data.MAX_PLAY_CARDS
import com.datong.huolong.data.PatternKind
import com.datong.huolong.data.PlayRelation
import com.datong.huolong.data.RoomState
import com.datong.huolong.data.Settlement
import com.datong.huolong.data.TrickPlay
import com.datong.huolong.data.UiState
import com.datong.huolong.data.VoiceEvent
import com.datong.huolong.data.XIAN_THRESHOLD
import com.datong.huolong.data.HintContext
import com.datong.huolong.data.analyzeSelection
import com.datong.huolong.data.autoDeclareCards
import com.datong.huolong.data.buryBlockReason
import com.datong.huolong.data.buryWarning
import com.datong.huolong.data.declareActionLabel
import com.datong.huolong.data.declareHint
import com.datong.huolong.data.declareReady
import com.datong.huolong.data.declareSubmitIds
import com.datong.huolong.data.isTrumpCard
import com.datong.huolong.data.kouwangBlockReason
import com.datong.huolong.data.patternLabel
import com.datong.huolong.data.patternOf
import com.datong.huolong.data.phaseText
import com.datong.huolong.data.playHint
import com.datong.huolong.data.relativeLabel
import com.datong.huolong.data.smartHints
import com.datong.huolong.data.sortHand
import com.datong.huolong.data.suitName
import com.datong.huolong.data.suitText
import kotlinx.coroutines.delay

// 动态调色板：必须是 getter，主题切换后才会读到当前主题色
private val AccentGold: Color get() = HuolongPalette.Gold
private val DealerGold: Color get() = HuolongPalette.GoldDeep
private val WarnAmber: Color get() = HuolongPalette.Warn
private val DialogBg: Color get() = HuolongPalette.Dialog

internal fun nickOf(room: RoomState, seat: Int): String =
    room.seat(seat)?.nickname?.takeIf { it.isNotBlank() } ?: "座位$seat"

// 0.22.0 按钮语义：主操作（金/主题主色）、出牌（朱砂/主题行动色）、提示（次主色）、次要 Dark、危险 Danger
private enum class PillKind { Gold, Action, Green, Blue, Dark, Danger }

/**
 * 牌桌页（0.6.8）：学习同城游/QQ 攉龙的牌桌布置 —— 横屏手牌固定贴底两行全显，
 * 四家头像围桌摆开，中间是墩数/倒计时/桌面分，功能键收进「更多」菜单；
 * 竖屏按同样结构纵向排布，底部操作区做成圆角托盘。
 */
@Composable
fun GameTableScreen(state: UiState, store: GameStore) {
    val room = state.room ?: return
    val mySeat = room.mySeat
    val g = room.game
    val phase = room.phase
    val level = g.level
    val trumpSuit = g.trumpSuit

    // 排序只是展示顺序，不改变 state.hand 本身
    val sortedHand = remember(state.hand, level, trumpSuit) { sortHand(state.hand, level, trumpSuit) }
    // 0.12.0 学欢乐斗地主顶栏记牌器：实时汇总未露面的牌，贴牌桌左上角常驻显示（点一下开完整记牌器）
    val counterGrid = remember(state.hand, state.playedCards, state.bottomRevealed, state.bottomCards, level, trumpSuit) {
        CardCounter.compute(
            hand = state.hand,
            played = state.playedCards,
            bottomRevealed = if (state.bottomRevealed) state.bottomCards else emptyList(),
            level = level,
            trumpSuit = trumpSuit,
        )
    }

    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmLeave by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showScores by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    var showBottom by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var showCounter by remember { mutableStateOf(false) }
    var showChatBubble by remember { mutableStateOf(false) }
    var recordingVoice by remember { mutableStateOf(false) }
    var voicePlaying by remember { mutableStateOf<VoiceEvent?>(null) }
    var handledVoiceId by remember { mutableStateOf(0L) }
    var hintNote by remember { mutableStateOf<String?>(null) }
    var hintCursor by remember { mutableStateOf(0) }
    val lastChat = state.lastChat
    val myAuto = room.seat(mySeat)?.autoPlay == true
    val toggleAuto: () -> Unit = { store.setAutoPlay(room.seat(mySeat)?.autoPlay != true) }
    // 0.10.0 学 QQ 攉龙「墩停留」：一墩 4 手出完后，四家的牌在桌上多停留 TRICK_LINGER_MS
    // （服务端 game.trickEnd 后立刻下发下一墩 game.turn，原本会瞬间清桌，第 4 张牌一闪而过）
    var lingerOn by remember(room.roundNo) { mutableStateOf(false) }
    val lastTrickNo = state.lastTrick?.trickIndex
    LaunchedEffect(lastTrickNo, phase) {
        if (lastTrickNo != null && phase == "PLAYING") {
            lingerOn = true
            delay(TRICK_LINGER_MS)
            lingerOn = false
        } else {
            lingerOn = false
        }
    }
    val shownTrick = displayTrick(state.trick, state.lastTrickPlays, lingerOn)
    val shownLeader = displayLeader(state.trick, state.leaderSeat, lingerOn, state.lastTrick?.winnerSeat)
    val shownBonusSeat = lingerWinnerSeat(state.trick, lingerOn, state.lastTrick?.winnerSeat)
    val shownBonusPoints = lingerBonusPoints(state.trick, lingerOn, state.lastTrick?.points)
    LaunchedEffect(lastChat?.id) {
        if (lastChat != null) {
            showChatBubble = true
            delay(3600)
            showChatBubble = false
        }
    }

    // 0.21.0 智能提示：把当前牌墩（谁大、桌面多少分）带进提示排序——
    // 队友领先先垫分、不抢队友；对手领先先给最省的压牌，再给垫小牌
    val hintWinCards = state.trick.lastOrNull { it.seat == state.leaderSeat }?.cards
    val hintTablePoints = trickPoints(state.trick)
    val hintCandidates = remember(
        sortedHand, phase, state.turn?.trickIndex, state.turn?.leadSuit, state.turn?.leadCount,
        level, trumpSuit, state.leaderSeat, hintWinCards, hintTablePoints, state.handCounts,
    ) {
        if (phase == "PLAYING") {
            smartHints(
                hand = sortedHand,
                leadSuit = state.turn?.leadSuit,
                leadCount = state.turn?.leadCount,
                level = level,
                trumpSuit = trumpSuit,
                context = HintContext(
                    mySeat = mySeat,
                    winnerSeat = state.leaderSeat,
                    winningCards = hintWinCards,
                    tablePoints = hintTablePoints,
                    handCounts = state.handCounts,
                ),
            )
        } else {
            emptyList()
        }
    }

    // 手牌变化（出牌 / 埋底 / 摘星退还）后去掉不在手里的选中项
    LaunchedEffect(sortedHand) {
        val ids = sortedHand.map { it.id }.toSet()
        val kept = selected.filter { it in ids }.toSet()
        if (kept.size != selected.size) selected = kept
    }
    // 换阶段 / 换局 / 换墩：清空选择与提示游标
    LaunchedEffect(phase, room.roundNo) {
        selected = emptySet()
        hintNote = null
        hintCursor = 0
    }
    LaunchedEffect(state.turn?.trickIndex, state.turn?.leadSuit, state.turn?.leadCount) {
        selected = emptySet()
        hintNote = null
        hintCursor = 0
    }

    val selectedCards = remember(selected, sortedHand) { sortedHand.filter { it.id in selected } }

    val isMyTurn = phase == "PLAYING" && state.turn?.seat == mySeat
    val turnRemain = rememberRemainSeconds(state.turn?.deadline, 30)
    val iAmDealer = g.dealerSeat == mySeat
    val canSelect = when (phase) {
        "DECLARE" -> true
        "BURY" -> iAmDealer
        "KOUWANG" -> !state.zhaixingSubmitted
        "PLAYING" -> true
        else -> false
    }
    val selectable: (Card) -> Boolean = when (phase) {
        "DECLARE", "KOUWANG" -> { c -> c.rank == "BJ" }
        else -> { _ -> true }
    }
    val maxSelect = when (phase) {
        "BURY" -> BURY_COUNT
        "DECLARE", "KOUWANG" -> MAX_PLAY_CARDS
        "PLAYING" -> MAX_PLAY_CARDS
        else -> 0
    }
    val ctx = LocalContext.current
    // ---- 0.23.0 局内语音对话（按住说话、松开发送；默认关闭，菜单/设置可开关） ----
    val voiceRecorder = remember { VoiceChatRecorder(ctx) }
    val voicePlayer = remember { VoiceChatPlayer(ctx) }
    var pendingVoiceEnable by remember { mutableStateOf(false) }
    var pendingLiveVoice by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            when {
                pendingLiveVoice -> {
                    pendingLiveVoice = false
                    if (store.setLiveVoiceEnabled(true)) {
                        store.postNotice("实时连麦已开启：同桌 4 人可同时说话，点操作条「连麦」可静音")
                    } else {
                        store.postNotice("无法启动麦克风，实时连麦未开启；请检查是否被其他应用占用")
                    }
                }
                pendingVoiceEnable -> {
                    pendingVoiceEnable = false
                    store.setVoiceChatEnabled(true)
                    store.postNotice("局内语音已开启：牌桌按住「语音」键说话，松开发送")
                }
            }
        } else {
            val wasLive = pendingLiveVoice
            pendingVoiceEnable = false
            pendingLiveVoice = false
            store.postNotice(
                if (wasLive) "未授予麦克风权限，实时连麦不可用；可在系统设置中为本应用开启麦克风权限"
                else "未授予麦克风权限，局内语音不可用；可在系统设置中为本应用开启麦克风权限",
            )
        }
    }
    val hasMicPermission: () -> Boolean = {
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val requestMicForVoice: (Boolean) -> Unit = { enableAfterGrant ->
        pendingVoiceEnable = enableAfterGrant
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    val toggleVoiceChat: () -> Unit = {
        if (state.voiceChatEnabled) {
            store.setVoiceChatEnabled(false)
            store.setLivePaused(false)
            voiceRecorder.cancel()
            recordingVoice = false
            voicePlayer.stop()
            voicePlaying = null
            store.postNotice("局内语音已关闭")
        } else if (hasMicPermission()) {
            store.setVoiceChatEnabled(true)
            store.postNotice("局内语音已开启：按住「语音」键说话，松开发送")
        } else {
            requestMicForVoice(true)
        }
    }
    // 0.24.0 四人实时连麦开关：与按住说话语音消息并存
    val toggleLiveVoice: () -> Unit = {
        if (state.liveVoiceEnabled) {
            store.setLiveVoiceEnabled(false)
            store.postNotice("实时连麦已关闭（按住说话语音消息仍可使用）")
        } else if (hasMicPermission()) {
            if (store.setLiveVoiceEnabled(true)) {
                store.postNotice("实时连麦已开启：同桌 4 人可同时说话，点操作条「连麦」可静音")
            } else {
                store.postNotice("无法启动麦克风，实时连麦未开启；请检查是否被其他应用占用")
            }
        } else {
            pendingLiveVoice = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val finishVoiceRecording: (Boolean) -> Unit = { send ->
        if (recordingVoice) {
            recordingVoice = false
            store.setLivePaused(false)
            if (send) {
                val res = voiceRecorder.stop()
                if (res == null || res.durationMs < 450) {
                    store.postNotice("说话时间太短，按住「语音」键多说一会儿再松开")
                } else {
                    val b64 = Base64.encodeToString(res.bytes, Base64.NO_WRAP)
                    store.sendVoice("audio/amr", b64, res.durationMs.coerceIn(300, 10_000))
                }
            } else {
                voiceRecorder.cancel()
            }
        }
    }
    val startVoiceRecording: () -> Unit = {
        if (!state.voiceChatEnabled) {
            store.postNotice("局内语音已关闭，可在「更多 → 设置」或牌桌菜单里开启")
        } else if (!hasMicPermission()) {
            requestMicForVoice(false)
        } else if (!recordingVoice) {
            voicePlayer.stop()
            voicePlaying = null
            // 按住说话期间暂停实时连麦采集，松手即恢复（仍能听牌友连麦）
            store.setLivePaused(true)
            if (voiceRecorder.start()) {
                recordingVoice = true
            } else {
                store.setLivePaused(false)
                store.postNotice("无法启动麦克风，请检查是否被其他应用占用")
            }
        }
    }
    LaunchedEffect(recordingVoice) {
        if (recordingVoice) {
            delay(10_000)
            if (recordingVoice) finishVoiceRecording(true)
        }
    }
    LaunchedEffect(state.lastVoice?.id, state.voiceChatEnabled) {
        val v = state.lastVoice ?: return@LaunchedEffect
        if (v.id == handledVoiceId) return@LaunchedEffect
        handledVoiceId = v.id
        if (!state.voiceChatEnabled || recordingVoice) return@LaunchedEffect
        voicePlaying = v
        voicePlayer.play(v.data, v.mime) {
            if (voicePlaying?.id == v.id) voicePlaying = null
        }
    }
    LaunchedEffect(state.voiceChatEnabled) {
        if (!state.voiceChatEnabled) {
            voicePlayer.stop()
            voicePlaying = null
            voiceRecorder.cancel()
            store.setLivePaused(false)
            recordingVoice = false
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            store.setLivePaused(false)
            voiceRecorder.cancel()
            voicePlayer.release()
        }
    }
    val voiceBar: @Composable () -> Unit = {
        if (state.liveVoiceEnabled || state.voiceChatEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (state.liveVoiceEnabled) {
                    LiveVoiceChip(muted = state.liveMuted) { store.setLiveMuted(!state.liveMuted) }
                }
                if (state.voiceChatEnabled) {
                    VoiceMicButton(
                        recording = recordingVoice,
                        onPressStart = startVoiceRecording,
                        onRelease = { finishVoiceRecording(true) },
                        onCancel = { finishVoiceRecording(false) },
                    )
                }
            }
        }
    }
    val onToggle: (Card) -> Unit = { card ->
        if (canSelect && selectable(card)) {
            hintNote = null
            if (state.sfxEnabled) GameSound.play(ctx, com.datong.huolong.R.raw.sfx_select, 0.55f)
            selected = when {
                card.id in selected -> selected - card.id
                selected.size < maxSelect -> selected + card.id
                else -> selected
            }
        }
    }
    val onHint: () -> Unit = {
        if (hintCandidates.isNotEmpty()) {
            val idx = hintCursor % hintCandidates.size
            val cand = hintCandidates[idx]
            selected = cand.ids.toSet()
            hintNote = "提示 ${idx + 1}/${hintCandidates.size} · ${cand.label}"
            hintCursor += 1
        } else {
            hintNote = null
        }
    }

    KeepScreenOn()
    TurnAlert(isMyTurn = isMyTurn, remainTurn = turnRemain, sfxEnabled = state.sfxEnabled)

    // 0.7.0 牌桌音效（学同城游 / 欢乐斗地主）：发牌、出牌、得分、结算各有独立音色，受「游戏音效」开关控制
    LaunchedEffect(Unit) { GameSound.init(ctx) }
    var prevHandCount by remember(room.roundNo) { mutableStateOf(-1) }
    LaunchedEffect(state.hand.size, phase, state.sfxEnabled) {
        if (phase == "DECLARE" && prevHandCount >= 0 && state.hand.size > prevHandCount && state.sfxEnabled) {
            GameSound.play(ctx, com.datong.huolong.R.raw.sfx_deal, 0.45f)
        }
        prevHandCount = state.hand.size
    }
    var prevPlayKey by remember(room.roundNo) {
        mutableStateOf((state.turn?.trickIndex ?: 0) to state.trick.size)
    }
    LaunchedEffect(state.turn?.trickIndex ?: 0, state.trick.size, state.sfxEnabled) {
        val key = (state.turn?.trickIndex ?: 0) to state.trick.size
        if (key != prevPlayKey && key.second > 0 && key.first == prevPlayKey.first && key.second > prevPlayKey.second) {
            if (state.sfxEnabled) GameSound.play(ctx, com.datong.huolong.R.raw.sfx_play, 0.8f)
        }
        prevPlayKey = key
    }
    var prevScoredTrick by remember(room.roundNo) { mutableStateOf(state.lastTrick?.trickIndex ?: -1) }
    LaunchedEffect(state.lastTrick?.trickIndex, state.sfxEnabled) {
        val t = state.lastTrick
        if (t != null && t.trickIndex != prevScoredTrick) {
            if (state.sfxEnabled && t.points > 0) GameSound.play(ctx, com.datong.huolong.R.raw.sfx_score, 0.7f)
        }
        if (t != null) prevScoredTrick = t.trickIndex
    }
    var prevSettledRound by remember { mutableStateOf(state.settlement?.roundNo ?: -1) }
    LaunchedEffect(state.settlement?.roundNo, state.sfxEnabled) {
        val s = state.settlement
        if (s != null && s.roundNo != prevSettledRound) {
            if (state.sfxEnabled) {
                val win = s.winnerTeam == room.myTeam
                GameSound.play(
                    ctx,
                    if (win) com.datong.huolong.R.raw.sfx_win else com.datong.huolong.R.raw.sfx_lose,
                    0.8f,
                )
            }
        }
        if (s != null) prevSettledRound = s.roundNo
    }

    // 语音播报（0.9.0）：牌桌播报全部走内置人声语音包（普通话/大同话 × 男声/女声），
    // 只在关键节点发声，避免频繁打扰：亮主 / 埋底 / 扣王 / 开始出牌 / 轮到你出牌 / 大牌出牌 / 杀·溜 / 报警 / 结算
    val voice = rememberVoiceSpeaker()
    val voiceVariant = VoiceKeys.variant(state.voiceLang, state.voiceGender)
    LaunchedEffect(voiceVariant) { voice.setVariant(voiceVariant) }
    val say: (String) -> Unit = { key -> if (state.voiceEnabled) runCatching { voice.play(key) } }
    // 0.18.0 同桌多声线：出牌播报按出牌座位换声线（自己=设置音色包，其余三席=另外三套音色）
    val sayFor: (String, Int) -> Unit = { key, seat ->
        if (state.voiceEnabled) runCatching { voice.play(key, VoiceKeys.seatVariant(voiceVariant, mySeat, seat)) }
    }
    var lastPhaseKey by remember { mutableStateOf("") }
    LaunchedEffect(phase, room.roundNo, state.voiceEnabled) {
        val key = "$phase#${room.roundNo}"
        if (lastPhaseKey != key) {
            val clip = when (phase) {
                "DECLARE" -> VoiceKeys.DECLARE
                "BURY" -> if (iAmDealer) VoiceKeys.BURY else VoiceKeys.BURY_WAIT
                "KOUWANG" -> VoiceKeys.KOUWANG
                "PLAYING" -> if (lastPhaseKey.startsWith("BURY") || lastPhaseKey.startsWith("KOUWANG")) VoiceKeys.PLAY_START else null
                else -> null
            }
            if (clip != null) say(clip)
        }
        lastPhaseKey = key
    }
    // 0.14.0 轮到你出牌语音降频：每局只播一次；之后连续 3 个回合超时/托管没手动出牌，才再提醒一次
    val turnGate = remember(room.roundNo) { TurnVoiceGate() }
    var awaitingTurnResult by remember(room.roundNo) { mutableStateOf(false) }
    var pendingTurnIdx by remember(room.roundNo) { mutableStateOf(-1) }
    LaunchedEffect(isMyTurn, phase, room.roundNo) {
        if (isMyTurn && phase == "PLAYING") {
            awaitingTurnResult = true
            pendingTurnIdx = state.turn?.trickIndex ?: -1
            if (!myAuto && turnGate.onTurnStart()) say(VoiceKeys.TURN)
        }
    }
    LaunchedEffect(state.trick, state.lastTrickPlays, state.turn?.trickIndex, awaitingTurnResult) {
        if (!awaitingTurnResult) return@LaunchedEffect
        val inTrick = state.trick.lastOrNull { it.seat == mySeat }
        val nowIdx = state.turn?.trickIndex ?: 0
        val inLast = state.lastTrickPlays.lastOrNull { it.seat == mySeat }
        when {
            inTrick != null && (nowIdx == pendingTurnIdx || !isMyTurn) -> {
                awaitingTurnResult = false
                turnGate.onTurnEnd(inTrick.auto)
            }
            inLast != null && nowIdx > pendingTurnIdx -> {
                awaitingTurnResult = false
                turnGate.onTurnEnd(inLast.auto)
            }
        }
    }
    // 出牌语音（0.14.0 全量）：所有单张/对子/三张都报牌名，跟牌不成牌型报「跟上」，杀/溜优先
    var annTrick by remember(room.roundNo) { mutableStateOf(-2) }
    var annCount by remember(room.roundNo) { mutableStateOf(0) }
    LaunchedEffect(state.trick, state.turn?.trickIndex, state.voiceEnabled, voiceVariant, level, trumpSuit) {
        val ti = state.turn?.trickIndex ?: return@LaunchedEffect
        val trick = state.trick
        if (ti != annTrick) {
            // 首次进入（重连/中途加入）不重播本墩已有的牌
            annCount = if (annTrick == -2) trick.size else 0
            annTrick = ti
        }
        while (annCount < trick.size) {
            val idx = annCount
            val play = trick[idx]
            annCount += 1
            val key = announceKey(idx, trick, play.cards, level, trumpSuit)
            if (key != null) sayFor(key, play.seat)
        }
    }
    var settleSpokenRound by remember { mutableStateOf(-1) }
    LaunchedEffect(state.settlement?.roundNo, state.voiceEnabled, voiceVariant) {
        val s = state.settlement ?: return@LaunchedEffect
        if (s.roundNo != settleSpokenRound) {
            settleSpokenRound = s.roundNo
            say(if (s.winnerTeam == room.myTeam) VoiceKeys.WIN else VoiceKeys.LOSE)
        }
    }

    // 快捷语：任意文本走系统中文 TTS（大同话口音时用方言词改写），不占用语音包
    LaunchedEffect(lastChat?.id, state.voiceEnabled) {
        val c = lastChat ?: return@LaunchedEffect
        if (state.voiceEnabled) runCatching { voice.speak(if (state.voiceLang == "datong") dialectize(c.text) else c.text) }
    }
    // 报警：对家/上下家只剩 1–2 张时用语音包喊一次（不再念「下家只剩 2 张牌了」长句）
    var prevCounts by remember(room.roundNo) { mutableStateOf(listOf(-1, -1, -1, -1)) }
    val warnedLow = remember(room.roundNo) { mutableStateOf(setOf<Int>()) }
    LaunchedEffect(state.handCounts, phase, state.voiceEnabled, room.roundNo, voiceVariant) {
        if (phase == "PLAYING") {
            val prev = prevCounts
            val curr = state.handCounts
            if (prev.all { it >= 0 }) {
                for (s in 0..3) {
                    if (s == mySeat) continue
                    val c = curr.getOrElse(s) { 0 }
                    val p = prev.getOrElse(s) { 0 }
                    if (c in 1..2 && c < p && s !in warnedLow.value) {
                        warnedLow.value = warnedLow.value + s
                        sayFor(if (c == 1) VoiceKeys.LOW1 else VoiceKeys.LOW2, s)
                    }
                }
            }
            prevCounts = curr
        } else {
            prevCounts = listOf(-1, -1, -1, -1)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 0.17.0：横竖屏分档统一由 TableLayoutSpec 决定，各组件只读同一份规格
        val bucket = remember(maxWidth.value, maxHeight.value) { tableBucketOf(maxWidth.value, maxHeight.value) }
        val metrics = remember(bucket) { tableMetrics(bucket) }
        val landscape = metrics.landscape
        val compact = metrics.compactLandscape
        val hPad = metrics.hPad.dp
        val clearSelection: () -> Unit = {
            selected = emptySet()
            hintNote = null
        }
        Box(Modifier.fillMaxSize()) {
        // 0.14.0 横竖屏一体化：整屏只铺一张牌桌背景（绒布 + 晋北黄昏 + 回纹环），
        // 桌面与底部操作条/手牌都透明浮在同一张背景上，横竖屏都不再各占一个框（参考欢乐斗地主）。
        if (phase != "SETTLING") {
            TableBackdrop(Modifier.fillMaxSize(), compact = compact)
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = hPad, end = hPad, top = if (compact) 1.dp else 2.dp, bottom = metrics.bottomPad.dp),
        ) {
            GameTopBar(room, state, landscape, compact, myAuto, toggleAuto) { showMenu = true }
            if (!compact) {
                state.notice?.let { NoticeBar(it) { store.clearNotice() } }
            }
            if (phase == "SETTLING") {
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                Column(Modifier.fillMaxWidth().weight(1f)) {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        SettlementPanel(
                            state, room, store,
                            Modifier.widthIn(max = metrics.settlementMaxW.dp).fillMaxSize(),
                            bucket = bucket,
                            showNextButton = !compact,
                        )
                    }
                    if (compact && state.settlement?.matchOver != true) {
                        // 0.22.0：紧凑横屏的续局区落在牌桌背景上，统一套一层深色主题面板，
                        // 避免 C 云冈石青（浅色牌桌）下浅色文字与深绿胶囊底色对比不足。
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = HuolongPalette.Panel,
                            border = BorderStroke(1.dp, HuolongPalette.PanelBorder),
                        ) {
                            SettlementReadyBlock(
                                room, state, store,
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                                dense = true,
                            )
                        }
                    }
                }
            } else if (compact) {
                CompactTableBox(
                    room, state, mySeat, level, trumpSuit, lastChat, showChatBubble,
                    shownTrick = shownTrick,
                    shownLeader = shownLeader,
                    bonusSeat = shownBonusSeat,
                    bonusPoints = shownBonusPoints,
                    onReview = { showReview = true },
                    bucket = bucket,
                    counter = counterGrid,
                    onCounter = { showCounter = true },
                    transparent = true,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                Spacer(Modifier.height(1.dp))
                CompactHandDock(
                    room = room,
                    state = state,
                    store = store,
                    hand = sortedHand,
                    selected = selected,
                    selectedCards = selectedCards,
                    enabled = canSelect,
                    selectable = selectable,
                    level = level,
                    trumpSuit = trumpSuit,
                    isMyTurn = isMyTurn,
                    hintNote = hintNote,
                    canHint = hintCandidates.isNotEmpty(),
                    autoPlay = myAuto,
                    seamless = true,
                    bucket = bucket,
                    onToggle = onToggle,
                    onHint = onHint,
                    onClear = clearSelection,
                    onCancelAuto = { store.setAutoPlay(false) },
                    voiceBar = voiceBar,
                )
            } else {
                // 0.17.0：竖屏记牌条改为独立带（在顶栏下、牌桌上方），不再贴牌桌左上与对家头像相撞
                if (!landscape && metrics.counterBand) {
                    CounterStrip(
                        grid = counterGrid,
                        twoRows = metrics.counterTwoRows,
                        compact = metrics.counterCompact,
                        onClick = { showCounter = true },
                        modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 1.dp),
                    )
                }
                Spacer(Modifier.height(if (landscape) 2.dp else 2.dp))
                TableBox(
                    room, state, mySeat, level, trumpSuit, lastChat, showChatBubble, landscape,
                    shownTrick = shownTrick,
                    shownLeader = shownLeader,
                    bonusSeat = shownBonusSeat,
                    bonusPoints = shownBonusPoints,
                    onReview = { showReview = true },
                    counter = if (metrics.counterInsideTable) counterGrid else null,
                    onCounter = { showCounter = true },
                    bucket = bucket,
                    bucketMetrics = metrics,
                    transparent = true,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                Spacer(Modifier.height(if (landscape) 1.dp else 2.dp))
                HandDock(
                    room = room,
                    state = state,
                    store = store,
                    hand = sortedHand,
                    selected = selected,
                    selectedCards = selectedCards,
                    enabled = canSelect,
                    selectable = selectable,
                    level = level,
                    trumpSuit = trumpSuit,
                    isMyTurn = isMyTurn,
                    hintNote = hintNote,
                    canHint = hintCandidates.isNotEmpty(),
                    landscape = landscape,
                    seamless = true,
                    autoPlay = myAuto,
                    bucket = bucket,
                    onToggle = onToggle,
                    onHint = onHint,
                    onClear = clearSelection,
                    onCancelAuto = { store.setAutoPlay(false) },
                    voiceBar = voiceBar,
                )
            }
        }
        }
        if (compact) {
            state.notice?.let { n ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 32.dp, start = 18.dp, end = 18.dp)
                        .zIndex(5f)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                ) { NoticeBar(n) { store.clearNotice() } }
            }
        }
        if (phase != "SETTLING" && (recordingVoice || voicePlaying != null || state.liveVoiceEnabled)) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (compact) 56.dp else 68.dp, start = 18.dp, end = 18.dp)
                    .zIndex(6f),
            ) {
                VoiceStatusPill(
                    recording = recordingVoice,
                    playingText = voicePlaying?.let { "${it.nick} · ${"%.1f".format(it.durationMs / 1000f)} 秒" },
                    liveText = if (state.liveVoiceEnabled) {
                        "实时连麦 ${room.liveSeats.size}/4" + (if (state.liveMuted) " · 你已静音" else " · 可发言")
                    } else {
                        null
                    },
                )
            }
        }
    }

    if (showMenu) {
        GameMenuDialog(
            room = room,
            state = state,
            onDismiss = { showMenu = false },
            onScores = { showMenu = false; showScores = true },
            onReview = { showMenu = false; showReview = true },
            onBottom = { showMenu = false; showBottom = true },
            onChat = { showMenu = false; showChat = true },
            onSettings = { showMenu = false; showSettings = true },
            onRules = { showMenu = false; showRules = true },
            onCounter = { showMenu = false; showCounter = true },
            onLeave = { showMenu = false; confirmLeave = true },
            onToggleVoice = {
                showMenu = false
                toggleVoiceChat()
            },
            onToggleLiveVoice = {
                showMenu = false
                toggleLiveVoice()
            },
            onToggleAuto = {
                showMenu = false
                toggleAuto()
            },
        )
    }
    if (showChat) {
        ChatDialog(
            onDismiss = { showChat = false },
            onSend = { phrase ->
                store.sendQuickChat(phrase)
                showChat = false
            },
        )
    }
    if (showRules) RulesDialog(room.fastLevel) { showRules = false }
    if (showCounter) {
        // 0.21.1：横屏宽屏用 780dp 宽对话框 + 双栏布局（左记牌网格、右汇总与 AI 算牌），不再因 450dp 窄框滚成长条
        TableInfoDialog(
            title = "记牌器 · AI 算牌",
            onDismiss = { showCounter = false },
            contentMaxHeight = 480.dp,
            maxDialogWidth = 780.dp,
        ) {
            CardCounterContent(room, state)
        }
    }
    if (showSettings) {
        TableInfoDialog(title = "设置", onDismiss = { showSettings = false }) {
            SettingsToggleRow("背景音乐", state.musicEnabled) { store.setMusic(!state.musicEnabled) }
            SettingsToggleRow("游戏音效", state.sfxEnabled) { store.setSfx(!state.sfxEnabled) }
            SettingsToggleRow("语音播报", state.voiceEnabled) { store.setVoice(!state.voiceEnabled) }
            SettingsToggleRow("局内语音对话（按住说话）", state.voiceChatEnabled) { toggleVoiceChat() }
            SettingsToggleRow("实时连麦（4 人同时说话）", state.liveVoiceEnabled) { toggleLiveVoice() }
            Text(
                "两个语音功能可同时开启：①「按住说话」发语音消息（最长 10 秒，其他已开启的牌友自动播放）；②「实时连麦」像免提电话会议，同桌最多 4 人同时说话，牌桌操作条出现绿色「连麦」键，点一下可本地静音；按住说话时会自动暂停连麦采集，松手恢复。两项默认关闭。",
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = HuolongPalette.Muted,
            )
            SettingsChoiceRow("语音口音", VoiceKeys.LANGS, state.voiceLang) { lang ->
                store.setVoiceLang(lang)
                voice.setVariant(VoiceKeys.variant(lang, state.voiceGender))
                if (state.voiceEnabled) voice.play(VoiceKeys.TURN)
            }
            SettingsChoiceRow("播报音色", VoiceKeys.GENDERS, state.voiceGender) { gender ->
                store.setVoiceGender(gender)
                voice.setVariant(VoiceKeys.variant(state.voiceLang, gender))
                if (state.voiceEnabled) voice.play(VoiceKeys.BJ)
            }
            Text(
                "0.21.1 大同话语音：男声（大同本地牌友）、女声（大同本地大姐）两套大同话音色，已改用抖音真实大同方言口语音频做口音参考逐句重制，统一做牌桌空间感母带；对局中自己用所选音色，其余三席自动分配另外三套声线，每次播报带轻微语速/音量随机变化与按句长压低音乐；出牌全量报牌，「轮到你出牌」每局只提醒一次，连续超时 3 次再提醒。",
                fontSize = 11.sp,
                color = HuolongPalette.Muted,
            )
        }
    }
    if (showScores) {
        TableInfoDialog(title = "本局得分", onDismiss = { showScores = false }) {
            Text(
                "闲家 ${state.xianPoints} 分 · 庄家 ${state.dealerPoints} 分（闲家 ≥ $XIAN_THRESHOLD 过线）",
                fontSize = 13.sp,
                color = HuolongPalette.Cream,
            )
            Text("桌面分与各家累计抓分：", fontSize = 11.sp, color = HuolongPalette.Muted)
            (0..3).forEach { seat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${relativeLabel(room.mySeat, seat)}·${nickOf(room, seat)}",
                        modifier = Modifier.weight(1f),
                        fontSize = 12.sp,
                        color = if (seat % 2 == room.myTeam) HuolongPalette.GoldBright else HuolongPalette.Cream,
                    )
                    Text(
                        "抓 ${state.seatPoints.getOrElse(seat) { 0 }} 分",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = HuolongPalette.Cream,
                    )
                }
            }
        }
    }
    if (showReview) {
        val last = state.lastTrick
        TableInfoDialog(title = "上一轮复盘", onDismiss = { showReview = false }) {
            if (last == null || state.lastTrickPlays.isEmpty()) {
                Text("还没有已结束的上一轮", fontSize = 13.sp, color = HuolongPalette.Muted)
            } else {
                Text(
                    "第 ${last.trickIndex} 轮 · ${nickOf(room, last.winnerSeat)} 拿下" +
                        if (last.points > 0) " +${last.points} 分" else "",
                    fontSize = 12.sp,
                    color = HuolongPalette.GoldBright,
                )
                state.lastTrickPlays.forEach { play ->
                    val win = play.seat == last.winnerSeat
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            nickOf(room, play.seat).take(6),
                            modifier = Modifier.width(58.dp),
                            fontSize = 11.sp,
                            fontWeight = if (win) FontWeight.Bold else FontWeight.Normal,
                            color = if (win) HuolongPalette.GoldBright else HuolongPalette.Cream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            play.cards.forEach { card ->
                                DisplayCardFace(card, trump = isTrumpCard(card, level, trumpSuit))
                            }
                        }
                    }
                }
            }
        }
    }
    if (showBottom) {
        TableInfoDialog(title = "公开底牌", onDismiss = { showBottom = false }) {
            Text(
                "有人栽王（大王入底），按规则底牌对所有人可见；共 ${state.bottomCards.size} 张。" +
                    "当前底牌 ${state.bottomJokers} 个大王的底分按结算规则计算。",
                fontSize = 12.sp,
                color = HuolongPalette.Cream,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                state.bottomCards.forEach { card ->
                    DisplayCardFace(card, trump = isTrumpCard(card, level, trumpSuit))
                }
            }
        }
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            containerColor = DialogBg,
            title = { Text("离开房间？", color = HuolongPalette.GoldBright) },
            text = {
                Text(
                    "对局中离开会立刻转托管，座位保留；重连后回到原座位并补回手牌。",
                    color = HuolongPalette.Cream,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    store.leave()
                }) { Text("离开", color = Color(0xFFFFB4AB)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("继续打牌", color = HuolongPalette.Gold) }
            },
        )
    }
}

// ------------------------------------------------------------------ 顶栏与菜单

@Composable
private fun PhaseChip(text: String, compact: Boolean = false) {
    val shape = RoundedCornerShape(if (compact) 6.dp else 8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(HuolongPalette.TablePanel)
            .border(1.dp, HuolongPalette.TablePanelBorder, shape)
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 1.dp else 2.dp),
    ) {
        Text(
            text,
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            lineHeight = if (compact) 11.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            color = HuolongPalette.GoldBright,
            maxLines = 1,
        )
    }
}

@Composable
private fun TopBarButton(
    text: String,
    onClick: () -> Unit,
    compact: Boolean = false,
    active: Boolean = false,
) {
    val shape = RoundedCornerShape(if (compact) 9.dp else 14.dp)
    val bg = if (active) {
        Brush.verticalGradient(listOf(HuolongPalette.PrimaryBright, HuolongPalette.Primary, HuolongPalette.PrimaryDeep))
    } else {
        Brush.verticalGradient(listOf(HuolongPalette.TablePanel, HuolongPalette.PanelDeep))
    }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, if (active) HuolongPalette.PrimaryBright else HuolongPalette.TablePanelBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = if (compact) 3.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = if (compact) 11.sp else 12.sp,
            lineHeight = if (compact) 13.sp else 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) HuolongPalette.OnPrimary else HuolongPalette.Cream,
            maxLines = 1,
        )
    }
}

@Composable
private fun GameTopBar(
    room: RoomState,
    state: UiState,
    landscape: Boolean,
    compact: Boolean,
    myAuto: Boolean,
    onToggleAuto: () -> Unit,
    onMenu: () -> Unit,
) {
    val g = room.game
    val myTeam = room.myTeam
    val oppTeam = 1 - myTeam
    val autoLabel = if (myAuto) "取消托管" else "托管"
    // 0.17.0 顶栏精简：去掉独立的「庄」「级牌」胶囊（庄显示在座位/RoundPlaque，级牌并入「主」），
    // 统一为 级别 / 闲家分 / 主+级牌（+底王）3~4 枚关键胶囊，竖屏不再横向滚动。
    val mainChip = (if (g.trumpSuit == null) "主 未定" else "主 ${suitText(g.trumpSuit)}${suitName(g.trumpSuit)}") +
        "·级${g.level}" +
        if (state.bottomJokers > 0) "·王${state.bottomJokers}" else ""
    val levelChip = "级别 我${g.levels[myTeam]}:对${g.levels[oppTeam]}"
    val xianChip = "闲家 ${state.xianPoints}/$XIAN_THRESHOLD"
    Column(Modifier.fillMaxWidth()) {
        if (compact) {
            Row(
                modifier = Modifier.fillMaxWidth().height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "大同攉龙",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.OnTableAccent,
                    letterSpacing = 0.5.sp,
                )
                Spacer(Modifier.width(4.dp))
                PhaseChip("${phaseText(room.phase)}·第${room.roundNo}局", compact = true)
                Spacer(Modifier.width(4.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfoChip("房${room.roomCode}", compact = true)
                    InfoChip("级${g.levels[myTeam]}:${g.levels[oppTeam]}", highlight = true, compact = true)
                    InfoChip("闲${state.xianPoints}/$XIAN_THRESHOLD", highlight = state.xianPoints > 0, compact = true)
                    InfoChip(mainChip, highlight = true, compact = true)
                }
                Spacer(Modifier.width(3.dp))
                TopBarButton(autoLabel, onToggleAuto, compact = true, active = myAuto)
                Spacer(Modifier.width(3.dp))
                TopBarButton("更多 ▾", onMenu, compact = true)
            }
        } else if (landscape) {
            Row(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "大同攉龙",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.OnTableAccent,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.width(7.dp))
                Text("房 ${room.roomCode}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.OnTable)
                Spacer(Modifier.width(6.dp))
                PhaseChip("${phaseText(room.phase)} · 第 ${room.roundNo} 局")
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfoChip(levelChip, highlight = true)
                    InfoChip(xianChip, highlight = state.xianPoints > 0)
                    InfoChip(mainChip, highlight = true)
                }
                Spacer(Modifier.width(6.dp))
                TopBarButton(autoLabel, onToggleAuto, compact = true, active = myAuto)
                Spacer(Modifier.width(4.dp))
                TopBarButton("更多 ▾", onMenu, compact = true)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(HuolongPalette.Panel)
                        .border(1.dp, HuolongPalette.Gold, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("龙", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Serif, color = HuolongPalette.GoldBright)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    "大同攉龙",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.OnTableAccent,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.width(7.dp))
                PhaseChip("${phaseText(room.phase)} · 第 ${room.roundNo} 局")
                Spacer(Modifier.weight(1f))
                TopBarButton(autoLabel, onToggleAuto, compact = true, active = myAuto)
                Spacer(Modifier.width(5.dp))
                TopBarButton("更多 ▾", onMenu, compact = true)
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(24.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoChip("房间 ${room.roomCode}")
                InfoChip(levelChip, highlight = true)
                InfoChip(xianChip, highlight = state.xianPoints > 0)
                InfoChip(mainChip, highlight = true)
            }
        }
    }
}

@Composable
private fun MenuCell(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val borderColor = when {
        !enabled -> HuolongPalette.PanelBorder.copy(alpha = 0.25f)
        accent -> Color(0x99FF9A92)
        active -> HuolongPalette.PrimaryBright
        else -> HuolongPalette.Gold.copy(alpha = 0.45f)
    }
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(
                when {
                    !enabled -> HuolongPalette.PanelSoft.copy(alpha = 0.45f)
                    accent -> Color(0x99521B1B)
                    active -> HuolongPalette.Primary
                    else -> HuolongPalette.Panel
                },
            )
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                !enabled -> HuolongPalette.Muted.copy(alpha = 0.45f)
                accent -> Color(0xFFFFB4AB)
                active -> HuolongPalette.OnPrimary
                else -> HuolongPalette.GoldBright
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 自绘紧凑对话框外壳：横竖屏自动适配安全区，内容超长时可滚动并显式提示，底部按钮/说明不再被裁掉 */
@Composable
internal fun TableInfoDialog(
    title: String,
    onDismiss: () -> Unit,
    contentMaxHeight: Dp = 480.dp,
    maxDialogWidth: Dp = 450.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // 自己按 safeDrawing 让出系统栏；若交给 Window 再让一次，横屏矮屏会出现双倍 inset 把内容挤没
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            // 0.21.1：targetSdk 35 强制 edge-to-edge 后，自绘 Dialog 是独立窗口、不继承主界面的 safeDrawingPadding，
            // 横屏时标题栏会被状态栏/挖孔盖住、底部被导航条/手势条截断（记牌器「显示不全」的根因）。
            // 0.23.0：Dialog 改为 decorFitsSystemWindows=false + 本层 safeDrawing，避免双倍 inset；内容区按屏高自适应。
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val tight = maxHeight < 340.dp
            val headerAndPadding = if (tight) 68.dp else 80.dp
            val hintReserve = 18.dp
            val scrollMaxH = (maxHeight - headerAndPadding - hintReserve).coerceAtLeast(72.dp)
                .let { if (contentMaxHeight < it) contentMaxHeight else it }
            val scroll = rememberScrollState()
            Surface(
                modifier = Modifier.widthIn(max = maxDialogWidth).fillMaxWidth().heightIn(max = maxHeight),
                shape = RoundedCornerShape(18.dp),
                color = DialogBg,
                border = BorderStroke(1.dp, HuolongPalette.Gold.copy(alpha = 0.5f)),
                shadowElevation = 12.dp,
            ) {
                Column(Modifier.padding(if (tight) 10.dp else 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f),
                            fontSize = if (tight) 15.sp else 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif,
                            color = HuolongPalette.GoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "关闭",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HuolongPalette.Panel)
                                .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HuolongPalette.GoldBright,
                        )
                    }
                    Spacer(Modifier.height(if (tight) 6.dp else 8.dp))
                    Column(
                        modifier = Modifier
                            .verticalScroll(scroll)
                            .heightIn(max = scrollMaxH),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        content = content,
                    )
                    if (scroll.maxValue > 0) {
                        Text(
                            text = "↕ 上下滑动查看全部",
                            modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                            fontSize = 10.sp,
                            color = HuolongPalette.Muted.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameMenuDialog(
    room: RoomState,
    state: UiState,
    onDismiss: () -> Unit,
    onScores: () -> Unit,
    onReview: () -> Unit,
    onBottom: () -> Unit,
    onChat: () -> Unit,
    onSettings: () -> Unit,
    onRules: () -> Unit,
    onCounter: () -> Unit,
    onLeave: () -> Unit,
    onToggleVoice: () -> Unit,
    onToggleLiveVoice: () -> Unit,
    onToggleAuto: () -> Unit,
) {
    val myAuto = room.seat(room.mySeat)?.autoPlay == true
    val (orientationLabel, switchOrientation) = rememberOrientationSwitcher()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(max = maxHeight),
                shape = RoundedCornerShape(18.dp),
                color = DialogBg,
                border = BorderStroke(1.dp, HuolongPalette.Gold.copy(alpha = 0.5f)),
                shadowElevation = 12.dp,
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "牌桌菜单",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif,
                            color = HuolongPalette.GoldBright,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("房间 ${room.roomCode}", fontSize = 11.sp, color = HuolongPalette.Muted)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "关闭",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HuolongPalette.Panel)
                                .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HuolongPalette.GoldBright,
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    // 0.7.0：新增「记牌器」（学主流棋牌记牌器），3 列 4 行 + 离开独占一行
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MenuCell("记牌器", Modifier.weight(1f), onClick = onCounter)
                        MenuCell("看分", Modifier.weight(1f), onClick = onScores)
                        MenuCell("上轮", Modifier.weight(1f), onClick = onReview)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MenuCell(
                            if (state.bottomRevealed) "看底" else "底·未开",
                            Modifier.weight(1f),
                            enabled = state.bottomRevealed,
                            onClick = onBottom,
                        )
                        MenuCell(if (myAuto) "取消托管" else "托管", Modifier.weight(1f), active = myAuto, onClick = onToggleAuto)
                        MenuCell("快语", Modifier.weight(1f), onClick = onChat)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MenuCell("设置", Modifier.weight(1f), onClick = onSettings)
                        MenuCell("规则", Modifier.weight(1f), onClick = onRules)
                        MenuCell(orientationLabel, Modifier.weight(1f), onClick = switchOrientation)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MenuCell(
                            if (state.voiceChatEnabled) "语音消息·开" else "语音消息·关",
                            Modifier.weight(1f),
                            active = state.voiceChatEnabled,
                            onClick = onToggleVoice,
                        )
                        MenuCell(
                            if (state.liveVoiceEnabled) "实时连麦·开" else "实时连麦·关",
                            Modifier.weight(1f),
                            active = state.liveVoiceEnabled,
                            onClick = onToggleLiveVoice,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MenuCell("离开房间", Modifier.weight(1f), accent = true, onClick = onLeave)
                    }
                }
            }
        }
    }
}

private val QUICK_PHRASES = listOf(
    "别啰嗦，赶紧的",
    "我去，这牌太好了",
    "鼻都气出血了",
    "钢铁巨副",
    "好好个牌，打个细碎",
    "你扣王！我牌好！",
    "不好意思，出错咧",
    "再来一局！",
)

@Composable
private fun ChatDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth().heightIn(max = maxHeight),
                shape = RoundedCornerShape(18.dp),
                color = DialogBg,
                border = BorderStroke(1.dp, HuolongPalette.Gold.copy(alpha = 0.5f)),
                shadowElevation = 12.dp,
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "快捷语",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif,
                            color = HuolongPalette.GoldBright,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "关闭",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HuolongPalette.Panel)
                                .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HuolongPalette.GoldBright,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    QUICK_PHRASES.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { phrase ->
                                val shape = RoundedCornerShape(10.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(shape)
                                        .background(HuolongPalette.Panel)
                                        .border(1.dp, HuolongPalette.PanelBorder.copy(alpha = 0.7f), shape)
                                        .clickable { onSend(phrase) }
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        phrase,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HuolongPalette.Cream,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text("大同方言快捷语，点击发送到牌桌并语音播报", fontSize = 10.sp, color = HuolongPalette.Muted)
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(label: String, on: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 13.sp, color = HuolongPalette.Cream)
        TextButton(onClick = onToggle) {
            Text(
                if (on) "开" else "关",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (on) HuolongPalette.GoldBright else HuolongPalette.Muted,
            )
        }
    }
}

/** 设置项：单选（如 普通话 / 大同话、男声 / 女声），选中项金色胶囊 */
@Composable
private fun SettingsChoiceRow(
    label: String,
    options: List<Pair<String, String>>,
    current: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 13.sp, color = HuolongPalette.Cream)
        options.forEach { (value, text) ->
            val on = value == current
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (on) Brush.verticalGradient(listOf(HuolongPalette.PrimaryBright, HuolongPalette.Primary))
                        else Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelDeep)),
                    )
                    .border(
                        1.dp,
                        if (on) HuolongPalette.GoldBright else HuolongPalette.Gold.copy(alpha = 0.45f),
                        RoundedCornerShape(50),
                    )
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = text,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (on) HuolongPalette.OnPrimary else HuolongPalette.GoldBright,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun InfoChip(text: String, highlight: Boolean = false, compact: Boolean = false) {
    val shape = RoundedCornerShape(if (compact) 6.dp else 8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (highlight) HuolongPalette.TablePanel else HuolongPalette.TablePanel.copy(alpha = 0.78f))
            .border(
                1.dp,
                if (highlight) HuolongPalette.TablePanelBorder else HuolongPalette.TablePanelBorder.copy(alpha = 0.45f),
                shape,
            )
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 1.dp else 2.dp),
    ) {
        Text(
            text = text,
            fontSize = if (compact) 9.sp else 10.sp,
            lineHeight = if (compact) 11.sp else 12.sp,
            maxLines = 1,
            color = if (highlight) HuolongPalette.GoldBright else HuolongPalette.Cream,
        )
    }
}

// ------------------------------------------------------------------ 牌桌区

@Composable
private fun TableBox(
    room: RoomState,
    state: UiState,
    mySeat: Int,
    level: String,
    trumpSuit: String?,
    chat: ChatEvent?,
    showChat: Boolean,
    landscape: Boolean,
    shownTrick: List<TrickPlay> = state.trick,
    shownLeader: Int? = state.leaderSeat,
    bonusSeat: Int? = null,
    bonusPoints: Int = 0,
    onReview: (() -> Unit)? = null,
    /** 0.12.0 学欢乐斗地主顶栏记牌器：左上角常驻的半透明记牌条数据（null 不显示） */
    counter: CounterGrid? = null,
    onCounter: (() -> Unit)? = null,
    /** 0.17.0：统一档位与尺寸（来自 TableLayoutSpec） */
    bucket: TableBucket = TableBucket.H,
    bucketMetrics: TableMetrics = tableMetrics(bucket),
    /** 0.13.0 横屏一体化：桌面透明（背景由全屏 TableBackdrop 统一绘制），不再有独立金边/阴影/底板 */
    transparent: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val left = (mySeat + 3) % 4
    val opp = (mySeat + 2) % 4
    val right = (mySeat + 1) % 4
    val shape = RoundedCornerShape(20.dp)

    Surface(
        modifier = if (transparent) modifier else modifier.shadow(8.dp, shape, clip = false),
        shape = shape,
        color = Color.Transparent,
        border = if (transparent) null else BorderStroke(1.2.dp, HuolongPalette.Gold.copy(alpha = 0.55f)),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .then(
                    if (transparent) Modifier
                    else Modifier.background(Brush.verticalGradient(listOf(Color(0xFF1A5A47), Color(0xFF0F3F32), Color(0xFF0A2C23)))),
                ),
        ) {
            val compact = bucketMetrics.compactLandscape
            val large = bucketMetrics.largePortrait
            // 矮桌（横屏手机等 maxHeight<520dp）同样使用紧凑状态条，避免压住对家出的牌
            val slimCenter = large || maxHeight < 520.dp
            // 0.17.0：出牌区牌面由 TableLayoutSpec 统一定（竖屏 44dp / 小竖屏 36dp / 横屏 44dp / 紧凑 30dp）
            val trickW = bucketMetrics.trickW.dp
            val m = bucketMetrics
            if (!transparent) Canvas(Modifier.fillMaxSize()) {
                // 0.8.0 绒布纵深：聚光 + 斜向缎面高光 + 四周暗角
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF2F8A6E), Color(0xFF154B3A), Color(0xFF0A2C23)),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.maxDimension * 0.78f,
                    ),
                )
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color(0x00FFFFFF), Color(0x0EFFFFFF), Color(0x00FFFFFF), Color(0x09FFFFFF), Color(0x00FFFFFF)),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0x00000000), Color(0x00000000), Color(0x5A02120D)),
                        center = Offset(size.width * 0.5f, size.height * 0.48f),
                        radius = size.maxDimension * 0.88f,
                    ),
                )
                // 0.12.0 学欢乐斗地主场景化牌桌：上沿画一道「晋北黄昏」天际线（暖霞 + 落日 + 远山 + 城墙城楼雁塔剪影）
                drawJinbeiDusk(compact = compact)
                // 菱形细格暗纹（真实绒布方向感）
                val step = 34.dp.toPx()
                var y = -size.width
                while (y < size.height + size.width) {
                    drawLine(Color(0x0CFFFFFF), Offset(0f, y), Offset(size.width, y + size.width), strokeWidth = 0.7.dp.toPx())
                    drawLine(Color(0x08FFFFFF), Offset(0f, y), Offset(size.width, y - size.width), strokeWidth = 0.7.dp.toPx())
                    y += step
                }
                // 中央回纹双环 + 八向刻度
                val cx = size.width / 2f
                val cy = size.height * 0.47f
                val r = minOf(size.width, size.height) * if (large) 0.355f else 0.30f
                drawCircle(Color(0x3DE7B75A), r, Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
                drawCircle(Color(0x28E7B75A), r * 0.88f, Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
                drawCircle(Color(0x1CE7B75A), r * 0.56f, Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
                // 环间小菱形钉（12 个）
                for (i in 0 until 12) {
                    val ang = Math.toRadians((i * 30).toDouble())
                    val cos = kotlin.math.cos(ang).toFloat()
                    val sin = kotlin.math.sin(ang).toFloat()
                    drawLine(
                        Color(0x36E7B75A),
                        Offset(cx + cos * r * 0.90f, cy + sin * r * 0.90f),
                        Offset(cx + cos * r, cy + sin * r),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                    val d = 2.4.dp.toPx()
                    val dx = cx + cos * r * 0.97f
                    val dy = cy + sin * r * 0.97f
                    drawLine(Color(0x40F3D28A), Offset(dx - d, dy), Offset(dx + d, dy), strokeWidth = 1.1.dp.toPx())
                    drawLine(Color(0x40F3D28A), Offset(dx, dy - d), Offset(dx, dy + d), strokeWidth = 1.1.dp.toPx())
                }
                // 内框金线 + 四角回纹压角
                val inset = 6.dp.toPx()
                drawRoundRect(
                    color = Color(0x33E7B75A),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(15.dp.toPx()),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
                val c = 16.dp.toPx()
                val arm = 12.dp.toPx()
                val gap = 4.dp.toPx()
                listOf(
                    Offset(c, c),
                    Offset(size.width - c, c),
                    Offset(c, size.height - c),
                    Offset(size.width - c, size.height - c),
                ).forEach { p ->
                    val sx = if (p.x < cx) 1f else -1f
                    val sy = if (p.y < cy) 1f else -1f
                    drawLine(Color(0x4DE7B75A), p, Offset(p.x + sx * arm, p.y), strokeWidth = 1.2.dp.toPx())
                    drawLine(Color(0x4DE7B75A), p, Offset(p.x, p.y + sy * arm), strokeWidth = 1.2.dp.toPx())
                    drawLine(
                        Color(0x33E7B75A),
                        Offset(p.x + sx * gap, p.y + sy * gap),
                        Offset(p.x + sx * (arm - gap), p.y + sy * gap),
                        strokeWidth = 0.9.dp.toPx(),
                    )
                    drawLine(
                        Color(0x33E7B75A),
                        Offset(p.x + sx * gap, p.y + sy * gap),
                        Offset(p.x + sx * gap, p.y + sy * (arm - gap)),
                        strokeWidth = 0.9.dp.toPx(),
                    )
                }
            }
            // 绒布水印
            Text(
                "大同攉龙",
                modifier = Modifier.align(Alignment.Center).offset(y = if (large) (-4).dp else (-4).dp),
                fontSize = if (large) 25.sp else if (compact) 22.sp else 30.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.ExtraBold,
                color = HuolongPalette.scheme.TableWatermark,
                letterSpacing = if (large) 7.sp else 4.sp,
            )

            // 0.20.2：横屏记牌条与「第 N 轮」轮次牌放进同一个左上 Column 顺序竖排（间距 5dp/3dp），
// 不再各自用固定 top padding 定位；字体放大或行高变化时自动顺延，彻底避免两者叠在一起。
            if (counter != null && m.counterInsideTable) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = if (compact) 4.dp else 6.dp, top = counterStripTopDp(bucket).dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    CounterStrip(
                        grid = counter,
                        twoRows = m.counterTwoRows,
                        compact = m.counterCompact,
                        onClick = onCounter,
                    )
                    if (room.phase == "PLAYING" && state.turn != null) {
                        RoundPlaque(
                            room, state,
                            compact = m.roundPlaqueCompact,
                            deskTrick = shownTrick,
                            plaqueWidth = m.roundPlaqueWidth.dp,
                        )
                    }
                }
            }

            // 对家（上方）
            SeatTile(room, state, opp, "对家", Modifier.align(Alignment.TopCenter).padding(top = m.oppSeatTop.dp), large = large)
            // 上家（左侧）
            SeatTile(
                room, state, left, "上家",
                Modifier.align(Alignment.CenterStart).padding(start = m.sideSeatPad.dp).offset(y = m.sideSeatOffsetY.dp),
                large = large,
            )
            // 下家（右侧）
            SeatTile(
                room, state, right, "下家",
                Modifier.align(Alignment.CenterEnd).padding(end = m.sideSeatPad.dp).offset(y = m.sideSeatOffsetY.dp),
                large = large,
            )
            // 自己（左下头像 + 抓分）：竖屏大屏用横向铭牌，避免竖长占位
            if (large) {
                SelfSeatPlate(
                    room, state, mySeat,
                    Modifier.align(Alignment.BottomStart).padding(start = m.selfSeatPad.dp, bottom = m.selfSeatPad.dp),
                )
            } else {
                SeatTile(
                    room, state, mySeat, "我",
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = m.selfSeatPad.dp, bottom = m.selfSeatPad.dp),
                    isSelf = true,
                )
            }

            // 0.15.0：轮次牌移出牌桌中央——出牌阶段改为左上角（竖屏在记牌条独立带下方）的金边「第 N 轮」小牌，
            // 牌桌正中留给四家出的牌，不再被一块深色大卡片压住；亮主/埋底/扣王等阶段提示仍居中。
            if (room.phase == "PLAYING" && state.turn != null) {
                // 横屏已把轮次牌放进左上 Column（记牌条下方）；这里只画竖屏（记牌条在牌桌外独立带）
                if (!(counter != null && m.counterInsideTable)) {
                    RoundPlaque(
                        room, state,
                        compact = m.roundPlaqueCompact,
                        deskTrick = shownTrick,
                        plaqueWidth = m.roundPlaqueWidth.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = m.hPad.dp,
                                top = m.roundPlaqueTop.dp,
                            ),
                    )
                }
            } else {
                CenterStatus(room, state, Modifier.align(Alignment.Center).offset(y = if (large) (-6).dp else (-2).dp), large = slimCenter, deskTrick = shownTrick)
            }

            // 出牌区：四家朝中央摆（0.10.0：停留期继续显示上一墩 4 手，并保留赢家「大」标记与「+X分」金标）
            // 0.17.0：位置由 TableLayoutSpec 锚点化；竖屏自己出牌 bottom = 自己铭牌上方（selfPlayLift=84/78dp）
            shownTrick.lastOrNull { it.seat == opp }?.let { play ->
                Box(Modifier.align(Alignment.TopCenter).padding(top = m.oppPlayTop.dp)) {
                    TrickRow(play, level, trumpSuit, shownLeader == opp, bonus = if (bonusSeat == opp) bonusPoints else 0, cardW = trickW, identity = if (room.game.dealerSeat == opp) "庄" else "闲")
                }
            }
            shownTrick.lastOrNull { it.seat == left }?.let { play ->
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = m.sidePlayInset.dp)
                        .offset(y = m.sidePlayOffsetY.dp),
                ) {
                    TrickRow(play, level, trumpSuit, shownLeader == left, bonus = if (bonusSeat == left) bonusPoints else 0, cardW = trickW, identity = if (room.game.dealerSeat == left) "庄" else "闲")
                }
            }
            shownTrick.lastOrNull { it.seat == right }?.let { play ->
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = m.sidePlayInset.dp)
                        .offset(y = m.sidePlayOffsetY.dp),
                ) {
                    TrickRow(play, level, trumpSuit, shownLeader == right, bonus = if (bonusSeat == right) bonusPoints else 0, cardW = trickW, identity = if (room.game.dealerSeat == right) "庄" else "闲")
                }
            }
            shownTrick.lastOrNull { it.seat == mySeat }?.let { play ->
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = m.selfPlayLift.dp)) {
                    TrickRow(play, level, trumpSuit, shownLeader == mySeat, bonus = if (bonusSeat == mySeat) bonusPoints else 0, cardW = trickW, identity = if (room.game.dealerSeat == mySeat) "庄" else "闲")
                }
            }

            // 0.17.0：最新日志改为牌桌内悬浮 toast（2.2s 自动消失），不再常驻占一行高度
            if (room.phase == "PLAYING" && state.log.isNotEmpty()) {
                LogToast(
                    state = state,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = m.logToastBottom.dp)
                        .zIndex(2f),
                )
            }

            // 0.10.0 学 QQ 攉龙牌桌右下角的「上一轮」：一键打开上一墩复盘
            if (onReview != null && room.phase == "PLAYING" && state.lastTrickPlays.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = if (large) 10.dp else 8.dp, bottom = if (large) 10.dp else 8.dp),
                ) {
                    ReviewMiniButton("上一轮", onClick = onReview)
                }
            }

            if (showChat && chat != null) {
                val rel = if (chat.seat < 0) -1 else (chat.seat - mySeat + 4) % 4
                val bubbleModifier = when (rel) {
                    0 -> Modifier.align(Alignment.BottomStart).padding(start = if (large) 110.dp else 94.dp, bottom = if (large) 46.dp else 26.dp)
                    3 -> Modifier.align(Alignment.CenterStart).padding(start = if (large) 106.dp else 92.dp).offset(y = 6.dp)
                    1 -> Modifier.align(Alignment.CenterEnd).padding(end = if (large) 106.dp else 92.dp).offset(y = 6.dp)
                    else -> Modifier.align(Alignment.TopCenter).padding(top = if (large) 114.dp else 96.dp)
                }.zIndex(3f)
                ChatBubble(
                    text = if (rel == 0) "我：${chat.text}" else "${chat.nick.take(7)}：${chat.text}",
                    modifier = bubbleModifier,
                )
            }
        }
    }
}

/** 竖屏大尺寸下的自己座位：横向铭牌（头像 + 昵称 + 抓分），比竖排紧凑精致 */
@Composable
private fun SelfSeatPlate(room: RoomState, state: UiState, seat: Int, modifier: Modifier = Modifier) {
    val view = room.seat(seat)
    val isTurn = room.phase == "PLAYING" && state.turn?.seat == seat
    val isDealer = room.game.dealerSeat == seat
    val gotPoints = state.seatPoints.getOrElse(seat) { 0 }
    val remain = rememberRemainSeconds(state.turn?.deadline, 30)
    val nick = view?.nickname?.takeIf { it.isNotBlank() } ?: "座位$seat"
    val shape = RoundedCornerShape(16.dp)
    val avatar = 44.dp
    val ring = when {
        isTurn -> HuolongPalette.GoldBright
        isDealer -> HuolongPalette.Gold
        else -> Color(0x99EAD7A8)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    if (isTurn) listOf(HuolongPalette.TablePanel, HuolongPalette.PanelDeep)
                    else listOf(HuolongPalette.TablePanel.copy(alpha = 0.86f), HuolongPalette.PanelDeep),
                ),
            )
            .border(if (isTurn) 1.5.dp else 1.dp, if (isTurn) HuolongPalette.GoldBright else HuolongPalette.TablePanelBorder, shape)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(avatar + 8.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(avatar)
                    .shadow(if (isTurn) 6.dp else 2.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(HuolongPalette.Gold, HuolongPalette.GoldDeep)))
                    .border(if (isTurn) 2.2.dp else 1.4.dp, ring, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = nick.take(1),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.Cream,
                )
            }
            if (isDealer) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE39A), Color(0xFFD29A3B))))
                        .border(1.dp, Color(0xFFFFF3CF), RoundedCornerShape(5.dp))
                        .padding(horizontal = 3.dp, vertical = 0.5.dp),
                ) {
                    Text("庄", fontSize = 9.5.sp, lineHeight = 11.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.Ink)
                }
            }
            if (view?.autoPlay == true) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .clip(RoundedCornerShape(5.dp))
                        .background(HuolongPalette.PanelDeep)
                        .border(1.dp, HuolongPalette.HintBright.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 3.dp),
                ) {
                    Text("托", fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.GoldBright)
                }
            }
            if (isTurn) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF10251D))
                        .border(1.dp, HuolongPalette.GoldBright, RoundedCornerShape(8.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        "${remain}s",
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (remain in 1..5) Color(0xFFFF9A92) else HuolongPalette.GoldBright,
                    )
                }
            }
        }
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                text = nick,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isTurn) HuolongPalette.GoldBright else HuolongPalette.Cream,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("我", fontSize = 10.sp, lineHeight = 12.sp, color = HuolongPalette.Muted)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(HuolongPalette.PanelDeep.copy(alpha = 0.82f))
                        .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.32f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("抓 ", fontSize = 10.sp, lineHeight = 12.sp, color = HuolongPalette.Muted)
                    Text("$gotPoints", fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                }
            }
        }
    }
}

@Composable
private fun SeatTile(
    room: RoomState,
    state: UiState,
    seat: Int,
    role: String,
    modifier: Modifier = Modifier,
    isSelf: Boolean = false,
    large: Boolean = false,
) {
    val view = room.seat(seat)
    val isTurn = room.phase == "PLAYING" && state.turn?.seat == seat
    val isDealer = room.game.dealerSeat == seat
    val count = state.handCounts.getOrElse(seat) { if (isSelf) state.hand.size else 0 }
    val gotPoints = state.seatPoints.getOrElse(seat) { 0 }
    val remain = rememberRemainSeconds(state.turn?.deadline, 30)
    val nick = view?.nickname?.takeIf { it.isNotBlank() } ?: "座位$seat"
    val avatarSize = when {
        large && isSelf -> 44.dp
        large -> 48.dp
        isSelf -> 34.dp
        else -> 40.dp
    }
    val boxSize = avatarSize + 8.dp
    val avatarBg = if (view?.isBot == true) {
        Brush.linearGradient(listOf(HuolongPalette.HintBright, HuolongPalette.HintDeep))
    } else {
        Brush.linearGradient(listOf(HuolongPalette.Gold, HuolongPalette.GoldDeep))
    }
    val avatarRing = when {
        isTurn -> HuolongPalette.GoldBright
        isDealer -> HuolongPalette.Gold
        else -> Color(0x88EAD7A8)
    }
    val selfPlate = isSelf && large
    Column(
        modifier = modifier
            .width(
                when {
                    large && isSelf -> 78.dp
                    large -> 86.dp
                    isSelf -> 64.dp
                    else -> 82.dp
                },
            )
            .then(
                if (selfPlate) {
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(HuolongPalette.TablePanel.copy(alpha = 0.82f))
                        .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                } else {
                    Modifier
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(boxSize), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .shadow(if (isTurn) 6.dp else 2.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(avatarBg)
                    .border(if (isTurn) 2.2.dp else 1.4.dp, avatarRing, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = nick.take(1),
                    fontSize = when {
                        large && isSelf -> 19.sp
                        large -> 21.sp
                        isSelf -> 14.sp
                        else -> 17.sp
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.Cream,
                )
            }
            if (isDealer) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFE39A), Color(0xFFD29A3B))))
                        .border(1.dp, Color(0xFFFFF3CF), RoundedCornerShape(5.dp))
                        .padding(horizontal = 3.dp, vertical = 0.5.dp),
                ) {
                    Text(
                        "庄",
                        fontSize = if (large) 9.5.sp else 8.sp,
                        lineHeight = if (large) 11.sp else 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HuolongPalette.Ink,
                    )
                }
            }
            if (view?.autoPlay == true && view?.isBot != true) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .clip(RoundedCornerShape(5.dp))
                        .background(HuolongPalette.PanelDeep)
                        .border(1.dp, HuolongPalette.HintBright.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 3.dp),
                ) {
                    Text(
                        "托",
                        fontSize = if (large) 9.sp else 8.sp,
                        lineHeight = if (large) 11.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = HuolongPalette.GoldBright,
                    )
                }
            }
            if (isTurn) {
                // 0.12.0 学欢乐斗地主：轮到谁，谁头像右下角挂一只金色 3D 小闹钟（≤5s 变红）
                Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                    GoldAlarmClock(remain, size = if (large) 25.dp else 21.dp)
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = nick,
            fontSize = if (large) 12.5.sp else if (isSelf) 10.sp else 11.sp,
            lineHeight = if (large) 15.sp else 13.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = if (selfPlate) {
                if (isTurn) HuolongPalette.GoldBright else HuolongPalette.Cream
            } else if (isTurn) {
                HuolongPalette.OnTableAccent
            } else {
                HuolongPalette.OnTable
            },
            fontWeight = if (isTurn || large) FontWeight.Bold else FontWeight.Medium,
        )
        Spacer(Modifier.height(1.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                role,
                fontSize = if (large) 9.5.sp else 8.5.sp,
                lineHeight = if (large) 11.sp else 10.sp,
                color = if (selfPlate) HuolongPalette.Muted else HuolongPalette.OnTableMuted,
                maxLines = 1,
                softWrap = false,
            )
            if (!isSelf) CardCountChip(count, large)
            if (view?.connected == false) MiniTag("离", if (HuolongPalette.scheme.isLight) Color(0xFF9B2F27) else Color(0xFFFFB4AB))
        }
        Spacer(Modifier.height(1.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(HuolongPalette.PanelDeep.copy(alpha = 0.82f))
                .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.3f), RoundedCornerShape(9.dp))
                .padding(horizontal = if (large) 8.dp else 6.dp, vertical = if (large) 2.dp else 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("抓 ", fontSize = if (large) 10.5.sp else 9.sp, lineHeight = if (large) 12.sp else 11.sp, color = HuolongPalette.Muted)
            Text("$gotPoints", fontSize = if (large) 12.sp else 10.5.sp, lineHeight = if (large) 14.sp else 12.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
        }
    }
}

/** 对家/上家/下家剩牌：小牌背图标 + 张数徽章（0.8.0 参考主流棋牌的剩牌提示） */
@Composable
private fun CardCountChip(count: Int, large: Boolean) {
    val h = if (large) 12.dp else 10.dp
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(HuolongPalette.TablePanel)
            .border(0.8.dp, HuolongPalette.Gold.copy(alpha = 0.34f), RoundedCornerShape(5.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // 0.15.0：剩牌小牌背用「云中四景」墨绿金线牌背，和主牌背同一套视觉
        MiniCardBack(width = h * 0.74f, height = h)
        Text(
            "$count",
            fontSize = if (large) 10.sp else 8.5.sp,
            lineHeight = if (large) 12.sp else 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (count in 1..5) Color(0xFFFFB86B) else HuolongPalette.Cream,
        )
    }
}

@Composable
private fun MiniTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(color.copy(alpha = 0.22f))
            .padding(horizontal = 2.5.dp),
    ) {
        Text(text, fontSize = 8.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
internal fun TrickRow(
    play: TrickPlay?,
    level: String,
    trumpSuit: String?,
    isLeader: Boolean = false,
    /** 0.12.0 起大标固定挂左上角；参数保留仅为兼容旧调用 */
    badgeAtBottom: Boolean = false,
    bonus: Int = 0,
    /** 0.11.0：出牌区牌宽可调（竖屏大桌 38dp、横屏 32dp、紧凑 28dp），高度按 1.42 纵横比自动算 */
    cardW: Dp = 28.dp,
    /** 0.12.0 学欢乐斗地主出牌行右上角身份折角缎带：「庄」橙金 / 「闲」天蓝，null 不显示 */
    identity: String? = null,
) {
    if (play == null) {
        Spacer(Modifier.height(40.dp))
        return
    }
    // 两张并排留 2dp；四张及以上（连牌/甩牌）按牌宽 26% 叠压，露出左上索引与更完整画窗，同时避免一排太长
    val spacing = if (play.cards.size >= 4) -(cardW * 0.26f) else 2.dp
    // 0.7.0 出牌入场动效：新的一手牌从略小、半透明「弹」到正常大小
    // 0.10.0：动效只按「座位 + 牌面」重放；停留期切到上一墩快照（auto 标志可能不同）时不重复弹跳
    val popKey = play.seat to play.cards
    val pop = remember(popKey) { Animatable(0f) }
    LaunchedEffect(popKey) {
        pop.snapTo(0f)
        pop.animateTo(1f, tween(durationMillis = 190, easing = FastOutSlowInEasing))
    }
    val s = (cardW.value / 28f).coerceIn(0.85f, 1.45f)
    Box(
        modifier = Modifier.graphicsLayer {
            val p = pop.value
            scaleX = 0.72f + 0.28f * p
            scaleY = 0.72f + 0.28f * p
            alpha = p
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
            play.cards.forEach { card ->
                MiniCardFace(card, isTrumpCard(card, level, trumpSuit), width = cardW)
            }
        }
        if (isLeader) {
            // 0.12.0 学欢乐斗地主出牌行角标：0.15.0 起「大」标挂在牌左侧外沿，不再压住左上角点数
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = -(8.6f * s + 9f).dp, y = (-3).dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF2D7FF9))
                    .border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(5.dp))
                    .padding(horizontal = 3.dp),
            ) {
                Text("大", fontSize = (8f * s).sp, lineHeight = (10f * s).sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            // 0.21.0 学欢乐斗地主「出牌牌型标」：领先的对子/三张在「大」标下方挂一个金色小胶囊，一眼看清本墩在比什么
            val leaderPattern = patternOf(play.cards)
            if (leaderPattern == PatternKind.PAIR || leaderPattern == PatternKind.TRIPLE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = -(8.6f * s + 9f).dp, y = (13.5f * s).dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(HuolongPalette.TablePanel)
                        .border(0.9.dp, HuolongPalette.TablePanelBorder, RoundedCornerShape(5.dp))
                        .padding(horizontal = 2.6.dp),
                ) {
                    Text(
                        patternLabel(leaderPattern),
                        fontSize = (7.2f * s).sp,
                        lineHeight = (9f * s).sp,
                        fontWeight = FontWeight.Bold,
                        color = HuolongPalette.GoldBright,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        // 0.15.0：身份小标签挂在牌右上侧外沿（只压住牌边 1.6dp），完全不遮挡画窗与点数
        if (!identity.isNullOrBlank()) {
            val dealer = identity == "庄"
            val tagShape = RoundedCornerShape(topStart = 3.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 6.dp)
            val tagW = (7.2f * s + 4.8f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = tagW - 1.6.dp, y = 0.8.dp)
                    .clip(tagShape)
                    .background(
                        if (dealer) Brush.verticalGradient(listOf(Color(0xFFFFC15A), Color(0xFFE07A1F)))
                        else Brush.verticalGradient(listOf(Color(0xFF7FD0FF), Color(0xFF2E86DB))),
                    )
                    .border(0.8.dp, if (dealer) Color(0xFFFFE9B8) else Color(0xFFD3EEFF), tagShape)
                    .padding(horizontal = 2.4.dp, vertical = 0.2.dp),
            ) {
                Text(
                    identity,
                    fontSize = (7.2f * s).sp,
                    lineHeight = (8.4f * s).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (dealer) Color(0xFF3A1D04) else Color.White,
                )
            }
        }
        // 0.15.0：墩停留期赢家「+X分」金标挂在牌底外沿（没分不挂），不再压住画窗下缘
        if (bonus > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (9.2f * s).dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFE39A), Color(0xFFD99B35))))
                    .border(1.dp, Color(0xFFFFF3CF), RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp),
            ) {
                Text("+${bonus}分", fontSize = (8f * s).sp, lineHeight = (10f * s).sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2A1D08))
            }
        }
    }
}

/** 0.10.0 学 QQ 攉龙牌桌右下角小按钮：上一轮（一键打开上一墩复盘） */
@Composable
internal fun ReviewMiniButton(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(HuolongPalette.TablePanel)
            .border(1.dp, HuolongPalette.TablePanelBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text("↺", fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
        Text(text, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.Cream)
    }
}

@Composable
private fun TimerBadge(remain: Int) {
    GoldAlarmClock(remain, size = 30.dp)
}

/** 0.8.0 竖屏中央紧凑状态条：只占约 150×48dp，标题+倒计时同一行，不再挡住对家/上下家出的牌 */
@Composable
private fun SlimCenterStatus(room: RoomState, state: UiState, modifier: Modifier = Modifier, deskTrick: List<TrickPlay> = state.trick) {
    val phase = room.phase
    val mySeat = room.mySeat
    val remainWindow = rememberRemainSeconds(state.windowDeadline)
    val remainTurn = rememberRemainSeconds(state.turn?.deadline, 30)
    val muted = HuolongPalette.Muted
    val shape = RoundedCornerShape(15.dp)
    val myTurnNow = phase == "PLAYING" && state.turn?.seat == mySeat
    Box(
        modifier = modifier
            .widthIn(min = 104.dp, max = 172.dp)
            .shadow(4.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(HuolongPalette.TablePanel, HuolongPalette.PanelDeep)))
            .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = if (myTurnNow) 0.95f else 0.55f), shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            when (phase) {
                "DECLARE" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "亮 主",
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HuolongPalette.GoldBright,
                            letterSpacing = 1.sp,
                        )
                        GoldAlarmClock(remainWindow, size = 26.dp)
                    }
                    Text(
                        text = buildString {
                            append(if (state.hand.size < 39) "发牌中 ${state.hand.size}/39" else "选大王亮主")
                            if (state.declaredCount > 0) append(" · 最高${state.declaredCount}张")
                        },
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                "BURY" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("庄家埋底", fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                        GoldAlarmClock(remainWindow, size = 26.dp)
                    }
                    Text(
                        text = if (room.game.dealerSeat == mySeat) "请选 6 张埋底" else "等待${nickOf(room, room.game.dealerSeat).take(5)}…",
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                "KOUWANG" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("扣王·摘星", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                        GoldAlarmClock(remainWindow, size = 26.dp)
                    }
                    Text(
                        text = if (state.zhaixingSubmittedCount > 0) "已表态 ${state.zhaixingSubmittedCount} 人" else "大王可扣入底牌",
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = muted,
                    )
                }
                "PLAYING" -> {
                    val turn = state.turn
                    if (turn != null) {
                        // 0.9.0：中央只显示墩数与倒计时，不再写「轮到你出牌」（该提示移到下方手牌/操作区）
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "第 ${turn.trickIndex + 1} 轮",
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = HuolongPalette.Cream,
                                maxLines = 1,
                            )
                            GoldAlarmClock(remainTurn, size = 26.dp)
                        }
                        val deskPts = trickPoints(deskTrick)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("桌面", fontSize = 9.5.sp, lineHeight = 12.sp, color = muted)
                            Text(
                                "$deskPts",
                                fontSize = 11.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (deskPts > 0) HuolongPalette.GoldBright else HuolongPalette.Cream,
                            )
                            Text("· 闲家 ${state.xianPoints}/$XIAN_THRESHOLD", fontSize = 9.5.sp, lineHeight = 12.sp, color = muted)
                        }
                    } else {
                        Text("等待出牌…", fontSize = 12.sp, color = muted)
                    }
                }
                else -> Text(phaseText(phase), fontSize = 11.sp, color = muted)
            }
        }
    }
}

/**
 * 0.15.0 轮次牌（左上角）：出牌阶段显示「第 N 轮」+ 小闹钟 + 桌面分/闲家分（+ 上轮结果）。
 * 从牌桌正中挪到左上角记牌条下方（紧凑桌在左上角），中央只留四家出的牌；
 * 文案统一用「轮」，不再出现「墩」。
 */
@Composable
internal fun RoundPlaque(
    room: RoomState,
    state: UiState,
    compact: Boolean,
    deskTrick: List<TrickPlay> = state.trick,
    modifier: Modifier = Modifier,
    /** 0.17.0：轮次牌宽度由 TableLayoutSpec 统一定（竖屏 128 / 小竖屏 116 / 横屏 136dp） */
    plaqueWidth: Dp = 142.dp,
) {
    val turn = state.turn ?: return
    val remainTurn = rememberRemainSeconds(turn.deadline, 30)
    val deskPts = trickPoints(deskTrick)
    val last = state.lastTrick
    if (compact) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(HuolongPalette.TablePanel, HuolongPalette.PanelDeep)))
                .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.85f), RoundedCornerShape(50))
                .padding(start = 8.dp, end = 9.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .rotate(45f)
                    .background(HuolongPalette.GoldBright),
            )
            Text(
                text = "第 ${turn.trickIndex + 1} 轮",
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Serif,
                color = HuolongPalette.Cream,
                maxLines = 1,
            )
            GoldAlarmClock(remainTurn, size = 21.dp)
            Text(
                text = "桌面 $deskPts",
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (deskPts > 0) HuolongPalette.GoldBright else HuolongPalette.Cream.copy(alpha = 0.86f),
                maxLines = 1,
            )
        }
    } else {
        val shape = RoundedCornerShape(12.dp)
        Column(
            modifier = modifier
                .width(plaqueWidth)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(HuolongPalette.TablePanel, HuolongPalette.PanelDeep)))
                .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.85f), shape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(5.5.dp)
                        .rotate(45f)
                        .background(HuolongPalette.GoldBright),
                )
                Text(
                    text = "第 ${turn.trickIndex + 1} 轮",
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    color = HuolongPalette.Cream,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
                GoldAlarmClock(remainTurn, size = 24.dp)
            }
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, HuolongPalette.Gold.copy(alpha = 0.55f), Color.Transparent))),
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                // 0.17.0：闲家分已在顶栏常驻，轮次牌只留「桌面分」，不再重复
                Text("桌面分", fontSize = 9.5.sp, lineHeight = 12.sp, color = HuolongPalette.Muted)
                Text(
                    text = "$deskPts",
                    fontSize = 12.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (deskPts > 0) HuolongPalette.GoldBright else HuolongPalette.Cream,
                )
            }
            if (last != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "上轮 ${nickOf(room, last.winnerSeat).take(4)} 拿下" + if (last.points > 0) " +${last.points}" else "",
                    fontSize = 8.5.sp,
                    lineHeight = 10.5.sp,
                    color = HuolongPalette.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CenterStatus(room: RoomState, state: UiState, modifier: Modifier = Modifier, large: Boolean = false, deskTrick: List<TrickPlay> = state.trick) {
    // 竖屏（large）：改用紧凑状态条，避免大卡片挡住对家出的牌
    if (large) {
        SlimCenterStatus(room, state, modifier, deskTrick)
        return
    }
    val phase = room.phase
    val mySeat = room.mySeat
    val remainWindow = rememberRemainSeconds(state.windowDeadline)
    val remainTurn = rememberRemainSeconds(state.turn?.deadline, 30)
    val muted = HuolongPalette.Muted
    val cardShape = RoundedCornerShape(if (large) 20.dp else 16.dp)

    Box(
        modifier = modifier
            .widthIn(min = if (large) 162.dp else 128.dp, max = if (large) 186.dp else 172.dp)
            .shadow(if (large) 8.dp else 0.dp, cardShape, clip = false)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(HuolongPalette.TablePanel, HuolongPalette.PanelDeep),
                ),
            )
            .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = if (large) 0.85f else 0.6f), cardShape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (large) 13.dp else 9.dp, vertical = if (large) 8.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部小菱形装饰 + 金色细线
            if (large) {
                Box(
                    Modifier
                        .width(56.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, HuolongPalette.Gold, Color.Transparent))),
                )
                Spacer(Modifier.height(4.dp))
            }
            when (phase) {
                "DECLARE" -> {
                    Text(
                        "亮 主",
                        fontSize = if (large) 18.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HuolongPalette.GoldBright,
                        letterSpacing = 2.sp,
                    )
                    TimerBadge(remainWindow)
                    if (state.hand.size < 39) {
                        Text("发牌中 ${state.hand.size}/39", fontSize = if (large) 11.5.sp else 10.sp, color = HuolongPalette.GoldBright)
                    } else {
                        Text("选大王亮主", fontSize = if (large) 11.5.sp else 10.sp, color = muted)
                    }
                    if (state.declaredCount > 0) {
                        Text("最高 ${state.declaredCount} 张大王", fontSize = 9.5.sp, color = muted)
                    }
                }
                "BURY" -> {
                    Text("庄家埋底", fontSize = if (large) 18.sp else 14.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                    TimerBadge(remainWindow)
                    Text(
                        if (room.game.dealerSeat == mySeat) "请选 6 张埋底" else "等待${nickOf(room, room.game.dealerSeat).take(5)}…",
                        fontSize = if (large) 11.5.sp else 10.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                "KOUWANG" -> {
                    Text("扣王 · 摘星", fontSize = if (large) 16.sp else 13.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.GoldBright)
                    TimerBadge(remainWindow)
                    if (state.zhaixingSubmittedCount > 0) {
                        Text("已表态 ${state.zhaixingSubmittedCount} 人", fontSize = 9.5.sp, color = muted)
                    } else {
                        Text("大王可扣入底牌", fontSize = 9.5.sp, color = muted)
                    }
                }
                "PLAYING" -> {
                    val turn = state.turn
                    if (turn != null) {
                        Text("第 ${turn.trickIndex + 1} 轮", fontSize = if (large) 17.sp else 13.sp, fontWeight = FontWeight.ExtraBold, color = HuolongPalette.Cream)
                        // 0.12.0 学欢乐斗地主：倒计时换成金色 3D 小闹钟
                        GoldAlarmClock(remainTurn, size = 30.dp, modifier = Modifier.padding(top = if (large) 5.dp else 3.dp, bottom = 2.dp))
                    } else {
                        Text("等待出牌…", fontSize = if (large) 14.sp else 12.sp, color = muted)
                    }
                    val deskPts = trickPoints(deskTrick)
                    // 0.7.0 桌面分变化时弹一下，提示「这一手带分了」
                    val deskPulse = remember { Animatable(1f) }
                    LaunchedEffect(deskPts) {
                        if (deskPts > 0) {
                            deskPulse.snapTo(1.55f)
                            deskPulse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 260f))
                        } else {
                            deskPulse.snapTo(1f)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "桌面分",
                            fontSize = if (large) 11.sp else 10.sp,
                            color = muted,
                        )
                        Text(
                            text = "$deskPts",
                            modifier = Modifier.graphicsLayer {
                                scaleX = deskPulse.value
                                scaleY = deskPulse.value
                            },
                            fontSize = if (large) 15.sp else 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (deskPts > 0) HuolongPalette.GoldBright else HuolongPalette.Cream,
                        )
                    }
                    if (large) {
                        // 闲家抓分进度条
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x55051712))
                                .border(0.8.dp, HuolongPalette.Gold.copy(alpha = 0.3f), RoundedCornerShape(50)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((state.xianPoints.toFloat() / XIAN_THRESHOLD).coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFFD99B35), Color(0xFFFFE7A0)))),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        text = "闲家分 ${state.xianPoints} / $XIAN_THRESHOLD",
                        fontSize = if (large) 11.5.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = HuolongPalette.GoldBright,
                    )
                    val last = state.lastTrick
                    if (last != null) {
                        Text(
                            text = "上轮 ${nickOf(room, last.winnerSeat).take(4)} 拿下" +
                                if (last.points > 0) " +${last.points}" else "",
                            fontSize = 9.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                else -> Text(phaseText(phase), fontSize = 12.sp, color = muted)
            }
        }
    }
}

/**
 * 0.17.0：最新日志悬浮 toast —— 只在出牌阶段有新日志时显示 2.2 秒后自动淡出，不常驻占用牌桌高度；
 * 发牌/亮主/埋底/扣王阶段中央状态已有文案，不再重复显示。
 */
@Composable
private fun LogToast(state: UiState, modifier: Modifier = Modifier) {
    val line = state.log.lastOrNull() ?: return
    val key = "${line.text}#${state.log.size}"
    var visibleText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(key, state.room?.phase) {
        if (state.room?.phase == "PLAYING") {
            visibleText = humanLogText(line.text, state.room)
            kotlinx.coroutines.delay(2200)
            visibleText = null
        } else {
            visibleText = null
        }
    }
    val text = visibleText ?: return
    val tint = when (line.kind) {
        LogLine.Kind.BAD -> Color(0xFFFFB4AB)
        LogLine.Kind.GOOD -> HuolongPalette.GoldBright
        else -> Color(0xFFD9E5DE)
    }
    Text(
        text = text,
        modifier = modifier
            .widthIn(max = 320.dp)
            .clip(RoundedCornerShape(50))
            .background(HuolongPalette.TablePanel)
            .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 3.dp),
        fontSize = 10.sp,
        lineHeight = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = tint,
    )
}

@Composable
private fun LatestLogLine(state: UiState) {
    val line = state.log.lastOrNull()
    val tint = when (line?.kind) {
        LogLine.Kind.BAD -> Color(0xFFFFB4AB)
        LogLine.Kind.GOOD -> HuolongPalette.GoldBright
        else -> Color(0xFFD9E5DE)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = line?.let { humanLogText(it.text, state.room) } ?: "牌局开始",
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(HuolongPalette.TablePanel)
                .border(1.dp, HuolongPalette.TablePanelBorder.copy(alpha = 0.5f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 3.dp),
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = tint,
        )
    }
}

// ------------------------------------------------------------------ 底部手牌托盘

/** 0.14.0：服务端日志里的英文座位号（如「P1(S0)」）对玩家没意义，显示时删掉/换成昵称 */
internal fun humanLogText(text: String, room: RoomState?): String {
    var s = Regex("[（(]\\s*S\\d+\\s*[)）]").replace(text, "")
    s = Regex("S(\\d+)").replace(s) { m ->
        val seat = m.groupValues[1].toIntOrNull()
        val nick = seat?.let { room?.seat(it)?.nickname }?.takeIf { it.isNotBlank() }
        nick ?: seat?.let { "座位$it" } ?: m.value
    }
    return s.replace(Regex("\\s{2,}"), " ").trim()
}

@Composable
private fun HandDock(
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
    landscape: Boolean,
    /** 0.17.0：档位（区分竖屏标准/小屏与横屏） */
    bucket: TableBucket = if (landscape) TableBucket.H else TableBucket.V,
    /** 0.13.0 横屏一体化：不再单独成框，操作条/手牌直接铺在整张牌桌背景上（参考欢乐斗地主） */
    seamless: Boolean = false,
    autoPlay: Boolean,
    onToggle: (Card) -> Unit,
    onHint: () -> Unit,
    onClear: () -> Unit,
    onCancelAuto: () -> Unit,
    voiceBar: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    // 0.9.0：轮到自己时托盘金边呼吸高亮（和操作条的「轮到你出牌」呼应）
    val turnOn = isMyTurn && !autoPlay
    val dockPulse = if (turnOn) {
        val inf = rememberInfiniteTransition(label = "dock-turn")
        val v by inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(620, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "dock-turn-alpha",
        )
        v
    } else 0f
    Column(
        modifier = if (seamless) {
            Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .shadow(if (turnOn) 12.dp else 8.dp, shape, clip = false, ambientColor = if (turnOn) Color(0xFFFFC94A) else Color.Black, spotColor = if (turnOn) Color(0xFFFFC94A) else Color.Black)
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(Color(0xF5164739), Color(0xFA082119))),
                )
                .border(
                    if (turnOn) 2.dp else 1.2.dp,
                    HuolongPalette.GoldBright.copy(alpha = if (turnOn) 0.5f + 0.5f * dockPulse else if (autoPlay) 0.6f else 0.42f),
                    shape,
                )
                .padding(horizontal = 5.dp, vertical = 4.dp)
        },
    ) {
        if (!seamless) {
            // 托盘顶部一抹金色高光，让手牌区更有层次
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 46.dp)
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, HuolongPalette.Gold.copy(alpha = 0.62f), Color.Transparent),
                        ),
                    ),
            )
        }
        HandInfoRow(room, state, hand, selectedCards, level, trumpSuit)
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
            landscape = landscape,
            slim = seamless && landscape,
            bucket = bucket,
            autoPlay = autoPlay,
            onCancelAuto = onCancelAuto,
            onHint = onHint,
            onClear = onClear,
            voiceBar = voiceBar,
        )
        // 0.11.0：手牌区不再写死 82dp/164dp 的死高度，托盘高度随 HandGrid 自适应牌高收缩/展开
        Box(modifier = Modifier.fillMaxWidth().padding(top = if (seamless) 0.dp else 2.dp)) {
            HandGrid(
                hand = hand,
                selected = selected,
                enabled = enabled && !autoPlay,
                selectable = selectable,
                level = level,
                trumpSuit = trumpSuit,
                landscape = landscape,
                bucket = bucket,
                denseRows = seamless,
                modifier = Modifier.fillMaxWidth().alpha(if (autoPlay) 0.36f else 1f),
                onToggle = onToggle,
            )
            if (autoPlay) {
                // 0.11.0：只压暗不盖字，点牌面任意处也可取消托管（提示语已挪到操作条）
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33101814))
                        .clickable(onClick = onCancelAuto),
                )
            }
        }
    }
}

@Composable
private fun HandInfoRow(
    room: RoomState,
    state: UiState,
    hand: List<Card>,
    selected: List<Card>,
    level: String,
    trumpSuit: String?,
) {
    val trumpCount = hand.count { isTrumpCard(it, level, trumpSuit) }
    val handPoints = hand.sumOf { CardCounter.pointOf(it.rank) }
    val turn = state.turn
    // 0.21.0：选中牌后立即给「牌型 + 压牌关系」结论（如「对子 · 压过桌面」），替代原「已选 N 张」占位
    val winCards = state.trick.lastOrNull { it.seat == state.leaderSeat }?.cards
    val advice = if (selected.isNotEmpty() && room.phase == "PLAYING" && turn != null) {
        analyzeSelection(hand, selected, turn.leadSuit, turn.leadCount, level, trumpSuit, winCards)
    } else {
        null
    }
    Row(
        // 0.17.0：手牌信息压缩为「34张·主16」+ 跟牌/已选 chip，不再重复顶栏已有「主/级牌」
        // 0.21.0：补上「分P」（手牌分牌分），选牌后 chip 直接显示选牌判断
        modifier = Modifier.fillMaxWidth().heightIn(min = 17.dp).padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "${hand.size}张 · 主${trumpCount} · 分${handPoints}",
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = HuolongPalette.OnTableMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (advice != null) {
            val ok = advice.legal
            val strong = advice.relation == PlayRelation.BEATS || advice.relation == PlayRelation.LEAD
            val chipShape = RoundedCornerShape(7.dp)
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .background(
                        when {
                            !ok -> HuolongPalette.TablePanel
                            strong -> HuolongPalette.TablePanel
                            else -> HuolongPalette.TablePanel.copy(alpha = 0.74f)
                        },
                    )
                    .border(1.dp, if (!ok) WarnAmber else HuolongPalette.Gold.copy(alpha = 0.5f), chipShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = if (ok) advice.summary else "不合规 · 看下方提示",
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (!ok) WarnAmber else HuolongPalette.GoldBright,
                    maxLines = 1,
                )
            }
        } else if (room.phase == "PLAYING" && turn?.leadSuit != null) {
            val leadLabel = if (turn.leadSuit == "TRUMP") {
                "跟主牌 ${turn.leadCount ?: 0} 张"
            } else {
                "跟 ${suitText(turn.leadSuit)}${suitName(turn.leadSuit)} ${turn.leadCount ?: 0} 张"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(HuolongPalette.TablePanel)
                    .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(leadLabel, fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, color = HuolongPalette.GoldBright, maxLines = 1)
            }
        }
        if (selected.isNotEmpty()) {
            Text(
                text = "已选 ${selected.size} 张",
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                color = HuolongPalette.OnTableAccent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HandGrid(
    hand: List<Card>,
    selected: Set<String>,
    enabled: Boolean,
    selectable: (Card) -> Boolean,
    level: String,
    trumpSuit: String?,
    landscape: Boolean,
    /** 0.17.0：档位手牌尺寸（横屏两行封顶 62dp / 竖屏 56dp） */
    bucket: TableBucket = if (landscape) TableBucket.H else TableBucket.V,
    /** 0.13.0 横屏一体化：行盒更贴牌（少留上下空），手牌直接压在牌桌背景上 */
    denseRows: Boolean = false,
    modifier: Modifier = Modifier,
    onToggle: (Card) -> Unit,
) {
    val sidePad = 3.dp
    val hm = tableMetrics(bucket).hand
    BoxWithConstraints(modifier) {
        // 0.17.0 自适应手牌：牌宽上下限与扇形叠压统一来自 TableLayoutSpec，拆两行时用 twoRowMaxCardW 封顶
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
        val cardTop = if (denseRows) 4.dp else 10.dp
        val rowBoxH = cardH + if (denseRows) 5.dp else 12.dp
        val availWidth = maxWidth - sidePad * 2
        val chunks = if (hand.isEmpty()) emptyList() else hand.chunked(layout.perRow.coerceAtLeast(1))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            chunks.forEachIndexed { chunkIndex, row ->
                // 每行单独居中：奇数张时最后一行比上一行短，也保持左右对称
                val chunkWidth = step * (row.size - 1).coerceAtLeast(0) + cardW
                val startX = if (chunkWidth < availWidth) (availWidth - chunkWidth) / 2 else 0.dp
                Box(modifier = Modifier.fillMaxWidth().height(rowBoxH)) {
                    row.forEachIndexed { index, card ->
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
                                .offset(x = sidePad + startX + step * index.toFloat(), y = cardTop)
                                .alpha(if (enabled && !canTap) 0.82f else 1f)
                                .clickable(enabled = canTap) { onToggle(card) },
                        )
                    }
                }
                if (chunkIndex < chunks.lastIndex) Spacer(Modifier.height(if (denseRows) 0.dp else 2.dp))
            }
        }
    }
}

// ------------------------------------------------------------------ 操作栏

/** 0.23.0 局内语音：按住说话、松开发送；横向滑动取消 */
@Composable
private fun VoiceMicButton(
    recording: Boolean,
    onPressStart: () -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
    size: Dp = 36.dp,
) {
    val start by rememberUpdatedState(onPressStart)
    val release by rememberUpdatedState(onRelease)
    val cancel by rememberUpdatedState(onCancel)
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                if (recording) {
                    Brush.verticalGradient(listOf(HuolongPalette.ActionBright, HuolongPalette.ActionDeep))
                } else {
                    Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelDeep))
                },
            )
            .border(
                if (recording) 1.8.dp else 1.1.dp,
                if (recording) HuolongPalette.GoldBright else HuolongPalette.Gold.copy(alpha = 0.62f),
                shape,
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        start()
                        val released = try {
                            tryAwaitRelease()
                        } catch (_: Exception) {
                            false
                        }
                        if (released) release() else cancel()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (recording) "松开" else "语音",
            fontSize = if (recording) 9.5.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (recording) HuolongPalette.OnAction else HuolongPalette.GoldBright,
            maxLines = 1,
        )
    }
}

/** 0.24.0 实时连麦圆钮：绿色=可发言，灰色=已本地静音；点一下切换静音（仍能听牌友） */
@Composable
private fun LiveVoiceChip(muted: Boolean, size: Dp = 36.dp, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                if (muted) {
                    Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelDeep))
                } else {
                    Brush.verticalGradient(listOf(HuolongPalette.HintBright, HuolongPalette.Hint, HuolongPalette.HintDeep))
                },
            )
            .border(
                if (muted) 1.1.dp else 1.8.dp,
                if (muted) HuolongPalette.PanelBorder else HuolongPalette.OnHint.copy(alpha = 0.85f),
                shape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (muted) "静音" else "连麦",
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (muted) HuolongPalette.Muted else HuolongPalette.OnHint,
            maxLines = 1,
        )
    }
}

@Composable
private fun VoiceStatusPill(recording: Boolean, playingText: String?, liveText: String? = null) {
    val shape = RoundedCornerShape(50)
    val dotColor = when {
        recording -> HuolongPalette.Red
        playingText != null -> HuolongPalette.ActionBright
        else -> HuolongPalette.HintBright
    }
    val text = when {
        recording -> "正在录音 · 松开发送（最长 10 秒）"
        playingText != null -> "正在播放 ${playingText}"
        else -> liveText ?: ""
    }
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelDeep)))
            .border(1.dp, HuolongPalette.GoldBright.copy(alpha = 0.65f), shape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = HuolongPalette.GoldBright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    kind: PillKind = PillKind.Gold,
    minWidth: Dp = 62.dp,
    height: Dp = 40.dp,
    fontSize: TextUnit = 14.sp,
    hPad: Dp = 12.dp,
    glow: Boolean = false,
) {
    val shape = RoundedCornerShape(50)
    // 0.9.0：关键按钮（轮到自己时的「出牌」）带呼吸放大 + 金色光晕
    val pulse = if (glow && enabled) {
        val inf = rememberInfiniteTransition(label = "pill-glow")
        val v by inf.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pill-scale",
        )
        v
    } else 1f
    // 0.22.0 按钮配色全部走主题 token：主操作（金/石青）、出牌（朱砂）、提示（次主色）、清除（深色），禁用灰显
    val bg: Brush = when {
        !enabled -> Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelSoft))
        kind == PillKind.Gold -> Brush.verticalGradient(
            listOf(HuolongPalette.PrimaryBright, HuolongPalette.Primary, HuolongPalette.PrimaryDeep),
        )
        kind == PillKind.Action -> Brush.verticalGradient(
            listOf(HuolongPalette.ActionBright, HuolongPalette.Action, HuolongPalette.ActionDeep),
        )
        kind == PillKind.Blue -> Brush.verticalGradient(
            listOf(HuolongPalette.HintBright, HuolongPalette.Hint, HuolongPalette.HintDeep),
        )
        kind == PillKind.Green -> Brush.verticalGradient(
            listOf(HuolongPalette.HintBright, HuolongPalette.Hint, HuolongPalette.HintDeep),
        )
        kind == PillKind.Danger -> Brush.verticalGradient(listOf(Color(0xFFE07A70), Color(0xFF9A332D)))
        else -> Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelDeep))
    }
    val textColor = when {
        !enabled -> HuolongPalette.Muted.copy(alpha = 0.55f)
        kind == PillKind.Gold -> HuolongPalette.OnPrimary
        kind == PillKind.Action -> HuolongPalette.OnAction
        kind == PillKind.Blue || kind == PillKind.Green -> HuolongPalette.OnHint
        kind == PillKind.Dark -> HuolongPalette.GoldBright
        else -> HuolongPalette.Cream
    }
    val rim = when {
        !enabled -> HuolongPalette.PanelBorder.copy(alpha = 0.35f)
        kind == PillKind.Gold -> HuolongPalette.PrimaryBright
        kind == PillKind.Action -> HuolongPalette.ActionRim
        kind == PillKind.Blue || kind == PillKind.Green -> HuolongPalette.HintBright
        kind == PillKind.Danger -> Color(0xFFFFC9C2)
        else -> HuolongPalette.PanelBorder
    }
    val textShadow = if ((kind == PillKind.Action || kind == PillKind.Blue) && enabled) {
        TextStyle(shadow = Shadow(Color(0x66000000), Offset(0f, 1.4f), 2f))
    } else {
        TextStyle.Default
    }
    val glowColor = if (kind == PillKind.Action) HuolongPalette.ActionBright else HuolongPalette.PrimaryBright
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            }
            .height(height)
            .widthIn(min = minWidth)
            .shadow(
                if (enabled) (if (glow) 12.dp else 4.dp) else 0.dp,
                shape,
                clip = false,
                ambientColor = if (glow) glowColor else Color.Black,
                spotColor = if (glow) glowColor else Color.Black,
            )
            .clip(shape)
            .background(bg)
            .border(if (glow && enabled) 1.6.dp else 1.dp, if (glow && enabled) HuolongPalette.ActionRim else rim, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = hPad),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) {
            // 0.13.0 修复「提示按钮太长把出牌键挤出去」：高光/暗线必须包在 matchParentSize 里，
            // 否则 fillMaxWidth 的子节点会把 wrap-content 的胶囊撑满整行剩余宽度（按钮越长越把后面的键挤出屏幕）。
            Box(Modifier.matchParentSize()) {
                // 顶部高光条（玻璃感）
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 1.6.dp)
                        .fillMaxWidth(0.78f)
                        .height(height * 0.34f)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x00FFFFFF)))),
                )
                // 底部暗线（压边感）
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 1.2.dp)
                        .fillMaxWidth(0.72f)
                        .height(1.2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x33000000)),
                )
            }
        }
        Text(
            text = text,
            style = textShadow,
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ActionBar(
    room: RoomState,
    state: UiState,
    store: GameStore,
    selected: List<Card>,
    hand: List<Card>,
    level: String,
    trumpSuit: String?,
    isMyTurn: Boolean,
    hintNote: String?,
    canHint: Boolean,
    landscape: Boolean,
    compact: Boolean = false,
    /** 0.17.0：档位统一尺寸（竖屏固定 84dp 两行操作区，三槽按钮位置不变） */
    bucket: TableBucket = if (compact) TableBucket.HC else if (landscape) TableBucket.H else TableBucket.V,
    /** 0.13.0 横屏一体化：操作条压薄一点（36dp 按钮），给手牌与牌桌让空间 */
    slim: Boolean = false,
    autoPlay: Boolean = false,
    onCancelAuto: () -> Unit = {},
    onHint: () -> Unit,
    onClear: () -> Unit,
    voiceBar: @Composable () -> Unit = {},
) {
    val phase = room.phase
    val mySeat = room.mySeat
    val pending = state.pending != null
    val windowRemain = rememberRemainSeconds(state.windowDeadline)
    val turnRemain = rememberRemainSeconds(state.turn?.deadline, 30)
    val muted = HuolongPalette.OnTableMuted
    val bm = tableMetrics(bucket)
    val hc = bm.compactLandscape || compact
    val portrait = bm.actionPortraitTwoRow
    val statusSize = when {
        hc -> 11.sp
        portrait -> 11.5.sp
        else -> 12.5.sp
    }
    val btnH = bm.actionBtnH.dp
    val smallH = bm.actionSmallH.dp
    val btnFont = if (hc) 11.5.sp else if (portrait) 14.sp else 13.5.sp
    val btnPad = if (hc) 7.dp else if (portrait) 12.dp else 10.dp
    val myTurnNow = phase == "PLAYING" && !autoPlay && isMyTurn && state.turn != null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (portrait) Modifier.height(bm.actionFixedHeight.dp)
                else Modifier.heightIn(min = bm.actionFixedHeight.dp),
            )
            .padding(horizontal = 2.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        // 0.17.0：竖屏 PLAYING 始终固定为两行 84dp ——
        // 第一行状态/倒计时，第二行固定三槽 [提示][清除][出牌]（清除未选牌时置灰不消失），
        // 不再随「是否轮到自己 / 是否选牌」上下跳动，也不会把「提示/出牌」挤位。
        if (portrait && phase == "PLAYING") {
            val turn = state.turn
            val hint = if (turn != null && myTurnNow) playHint(hand, selected, turn.leadSuit, turn.leadCount, level, trumpSuit) else null
            val leadText = when {
                turn?.leadSuit == null -> "首家出牌"
                turn.leadSuit == "TRUMP" -> "跟主牌 ${turn.leadCount ?: 0} 张"
                else -> "跟${suitName(turn.leadSuit)} ${turn.leadCount ?: 0} 张"
            }
            // 0.21.0：选牌即时判断（牌型 + 压牌关系），和手牌信息行同一口径
            val winCards = state.trick.lastOrNull { it.seat == state.leaderSeat }?.cards
            val advice = if (myTurnNow && selected.isNotEmpty() && hint == null) {
                analyzeSelection(hand, selected, turn.leadSuit, turn.leadCount, level, trumpSuit, winCards)
            } else {
                null
            }
            val statusText = when {
                autoPlay -> "托管中，自动出牌…"
                turn == null -> "等待出牌…"
                !isMyTurn -> "等待 ${nickOf(room, turn.seat)} 出牌…（剩 ${turnRemain}s）"
                else -> when {
                    hint != null -> hint
                    hintNote != null -> "$hintNote · 可出"
                    selected.isEmpty() -> "请选牌 · $leadText"
                    advice != null -> "已选 ${selected.size} 张 · ${advice.summary}"
                    else -> "已选 ${selected.size} 张"
                }
            }
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (myTurnNow) TurnBadge(remain = turnRemain, compact = true)
                    Text(
                        text = statusText,
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = when {
                            !isMyTurn || autoPlay || turn == null -> muted
                            hint != null -> HuolongPalette.OnTableWarn
                            else -> HuolongPalette.OnTableAccent
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    voiceBar()
                    when {
                        autoPlay -> PillButton(
                            text = "取消托管",
                            onClick = onCancelAuto,
                            kind = PillKind.Gold,
                            minWidth = 86.dp,
                            height = btnH,
                            fontSize = btnFont,
                            hPad = btnPad,
                        )
                        myTurnNow -> {
                            PillButton(
                                text = "提示",
                                onClick = onHint,
                                enabled = canHint,
                                kind = PillKind.Blue,
                                minWidth = bm.actionHintMinW.dp,
                                height = 38.dp,
                                fontSize = 14.5.sp,
                                hPad = 14.dp,
                            )
                            PillButton(
                                text = "清除",
                                onClick = onClear,
                                enabled = selected.isNotEmpty(),
                                kind = PillKind.Dark,
                                minWidth = bm.actionClearMinW.dp,
                                height = 36.dp,
                                fontSize = 13.5.sp,
                                hPad = 12.dp,
                            )
                            PillButton(
                                text = "出牌",
                                onClick = { store.play(selected.map { it.id }) },
                                enabled = hint == null && !pending,
                                kind = PillKind.Action,
                                minWidth = bm.actionPrimaryMinW.dp,
                                height = 42.dp,
                                fontSize = 16.5.sp,
                                hPad = 18.dp,
                                glow = true,
                            )
                        }
                        else -> Unit
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            ) {
                voiceBar()
                when (phase) {
            "DECLARE" -> {
                // 0.18.0：发牌全程常驻「亮主/反主」键。只要有能压过当前最高的大王，按钮直接高亮，
                // 不选牌点一下也自动把够用的大王全亮；没大王时灰显并说明发牌进度，不再整键消失。
                val myBjs = hand.count { it.rank == "BJ" }
                val autoCards = autoDeclareCards(hand, state.declaredCount)
                val selectedHint = declareHint(selected, state.declaredCount)
                val label = declareActionLabel(state.declaredCount)
                val submitIds = declareSubmitIds(hand, selected, state.declaredCount)
                val ready = declareReady(hand, selected, state.declaredCount) && !pending
                val statusText = when {
                    selected.isNotEmpty() -> selectedHint ?: "已选 ${selected.size} 张大王，可以$label"
                    autoCards != null -> "你有 $myBjs 张大王，点「$label」一键$label（剩 ${windowRemain}s）"
                    myBjs == 0 && hand.size < 39 -> "发牌中 ${hand.size}/39 · 拿到大王这里就能亮主"
                    myBjs == 0 -> "手上没有大王，等待其他玩家亮主…（剩 ${windowRemain}s）"
                    else -> "你有 $myBjs 张大王，当前最高 ${state.declaredCount} 张，需更多才能反主"
                }
                Text(
                    text = statusText,
                    modifier = Modifier.weight(1f),
                    fontSize = statusSize,
                    color = if (ready) HuolongPalette.OnTableAccent else muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected.isNotEmpty()) {
                    PillButton("清除", onClear, kind = PillKind.Dark, minWidth = if (compact) 38.dp else 50.dp, height = smallH, fontSize = btnFont, hPad = btnPad)
                }
                PillButton(
                    text = label,
                    onClick = {
                        val ids = submitIds ?: return@PillButton
                        store.declare(ids)
                        onClear()
                    },
                    enabled = ready,
                    kind = PillKind.Gold,
                    minWidth = if (compact) 62.dp else 78.dp,
                    height = btnH,
                    fontSize = if (autoCards != null && selected.isEmpty()) btnFont * 1.08f else btnFont,
                    hPad = btnPad,
                    glow = ready && selected.isEmpty(),
                )
            }

            "BURY" -> {
                if (room.game.dealerSeat != mySeat) {
                    Text(
                        text = "等待庄家 ${nickOf(room, room.game.dealerSeat)} 埋底…（剩 ${windowRemain}s）",
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    val level = room.game.level
                    val fastLevel = if (room.fastLevel) level else null
                    val block = buryBlockReason(selected, fastLevel)
                    val warn = buryWarning(selected, fastLevel)
                    Text(
                        text = block ?: warn ?: "已选 $BURY_COUNT 张，可以埋底",
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = when {
                            block != null -> muted
                            warn != null -> HuolongPalette.OnTableWarn
                            else -> HuolongPalette.OnTableAccent
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected.isNotEmpty()) {
                        PillButton("清除", onClear, kind = PillKind.Dark, minWidth = if (compact) 38.dp else 50.dp, height = smallH, fontSize = btnFont, hPad = btnPad)
                    }
                    PillButton(
                        text = "埋底 ${selected.size}/$BURY_COUNT",
                        onClick = {
                            store.bury(selected.map { it.id })
                            onClear()
                        },
                        enabled = block == null && !pending,
                        kind = PillKind.Gold,
                        minWidth = if (compact) 64.dp else 84.dp,
                        height = btnH,
                        fontSize = btnFont,
                        hPad = btnPad,
                    )
                }
            }

            "KOUWANG" -> {
                val myBjs = hand.count { it.rank == "BJ" }
                val level = room.game.level
                val fastRule = room.fastLevel
                val ruleLevel = if (fastRule) level else null
                val forceAll = fastRule && level == "3" && myBjs > 0
                when {
                    state.zhaixingSubmitted -> Text(
                        text = "已表态，等待其他玩家…（剩 ${windowRemain}s）",
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = muted,
                    )
                    myBjs == 0 -> {
                        Text(
                            text = if (fastRule && level == "3") "打3速升：你没有大王，跳过即可" else "没有大王，跳过即可",
                            modifier = Modifier.weight(1f),
                            fontSize = statusSize,
                            color = muted,
                        )
                        PillButton(
                            text = "不扣",
                            onClick = { store.skipZhaixing() },
                            enabled = !pending,
                            kind = PillKind.Gold,
                            minWidth = if (compact) 54.dp else 72.dp,
                            height = btnH,
                            fontSize = btnFont,
                            hPad = btnPad,
                        )
                    }
                    else -> {
                        val block = kouwangBlockReason(selected, ruleLevel, myBjs)
                        val forcedTip = if (forceAll) {
                            if (block == null) "速升·打3：已选全 $myBjs 张大王，点「全扣」后才能开始出牌（3 王入底直接升 J）"
                            else "速升·打3：必须扣全部 $myBjs 张大王才能开始出牌（已选 ${selected.size} 张，超时不会代扣）"
                        } else {
                            "选大王扣入底牌，退回同张数非分牌"
                        }
                        Text(
                            text = block ?: forcedTip,
                            modifier = Modifier.weight(1f),
                            fontSize = statusSize,
                            color = if (block == null) HuolongPalette.OnTableAccent else muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!forceAll) {
                            PillButton(
                                text = "不扣",
                                onClick = {
                                    store.skipZhaixing()
                                    onClear()
                                },
                                enabled = !pending,
                                kind = PillKind.Dark,
                                minWidth = if (compact) 42.dp else 54.dp,
                                height = smallH,
                                fontSize = btnFont,
                                hPad = btnPad,
                            )
                        }
                        PillButton(
                            text = if (forceAll) "全扣 $myBjs 张" else "扣王 ${selected.size}",
                            onClick = {
                                store.zhaixing(selected.map { it.id })
                                onClear()
                            },
                            enabled = block == null && !pending,
                            kind = PillKind.Gold,
                            minWidth = if (compact) 58.dp else 76.dp,
                            height = btnH,
                            fontSize = btnFont,
                            hPad = btnPad,
                        )
                    }
                }
            }

            "PLAYING" -> {
                val turn = state.turn
                if (autoPlay) {
                    // 0.11.0：托管提示从「盖在手牌上」挪到操作条，手牌牌面完整可见
                    Text(
                        text = if (compact) "托管中…" else "托管中，自动出牌…",
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = HuolongPalette.OnTableAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    PillButton(
                        text = "取消托管",
                        onClick = onCancelAuto,
                        kind = PillKind.Gold,
                        minWidth = if (compact) 60.dp else 82.dp,
                        height = btnH,
                        fontSize = btnFont,
                        hPad = btnPad,
                    )
                } else if (turn == null) {
                    Text("等待出牌…", modifier = Modifier.weight(1f), fontSize = statusSize, color = muted)
                } else if (!isMyTurn) {
                    Text(
                        text = "等待 ${nickOf(room, turn.seat)} 出牌…（剩 ${turnRemain}s）",
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    val hint = playHint(hand, selected, turn.leadSuit, turn.leadCount, level, trumpSuit)
                    // 0.9.0：轮到你出牌 —— 学欢乐斗地主放在手牌/操作区左端的金色呼吸提示，不再占中央牌桌
                    TurnBadge(remain = turnRemain, compact = compact)
                    val leadText = when {
                        turn.leadSuit == null -> "首家出牌"
                        turn.leadSuit == "TRUMP" -> "跟主牌 ${turn.leadCount ?: 0} 张"
                        else -> "跟${suitName(turn.leadSuit)} ${turn.leadCount ?: 0} 张"
                    }
                    // 0.21.0：选牌即时判断（牌型 + 压牌关系）
                    val winCards = state.trick.lastOrNull { it.seat == state.leaderSeat }?.cards
                    val advice = if (selected.isNotEmpty() && hint == null) {
                        analyzeSelection(hand, selected, turn.leadSuit, turn.leadCount, level, trumpSuit, winCards)
                    } else {
                        null
                    }
                    Text(
                        text = when {
                            hint != null -> hint
                            hintNote != null -> "$hintNote · 可出"
                            selected.isEmpty() -> "请选牌 · $leadText"
                            advice != null -> "已选 ${selected.size} 张 · ${advice.summary}"
                            else -> "已选 ${selected.size} 张"
                        },
                        modifier = Modifier.weight(1f),
                        fontSize = statusSize,
                        color = if (hint == null) HuolongPalette.OnTableAccent else HuolongPalette.OnTableWarn,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // 0.17.0：固定三槽 [提示][清除][出牌]，清除未选牌时置灰不消失，避免选中后挤位跳动
                    PillButton(
                        text = "提示",
                        onClick = onHint,
                        enabled = canHint,
                        kind = PillKind.Blue,
                        minWidth = bm.actionHintMinW.dp,
                        height = btnH,
                        fontSize = btnFont,
                        hPad = btnPad,
                    )
                    PillButton(
                        text = "清除",
                        onClick = onClear,
                        enabled = selected.isNotEmpty(),
                        kind = PillKind.Dark,
                        minWidth = bm.actionClearMinW.dp,
                        height = btnH,
                        fontSize = btnFont,
                        hPad = btnPad,
                    )
                    PillButton(
                        text = "出牌",
                        onClick = { store.play(selected.map { it.id }) },
                        enabled = hint == null && !pending,
                        kind = PillKind.Action,
                        minWidth = bm.actionPrimaryMinW.dp,
                        height = btnH,
                        fontSize = btnFont,
                        hPad = btnPad,
                        glow = true,
                    )
                }
            }

            else -> Text(
                text = phaseText(phase),
                modifier = Modifier.weight(1f),
                fontSize = statusSize,
                color = muted,
            )
        }
            }
        }
    }
}

// ------------------------------------------------------------------ 结算面板

@Composable
private fun SettlementPanel(
    state: UiState,
    room: RoomState,
    store: GameStore,
    modifier: Modifier = Modifier,
    showNextButton: Boolean = true,
    /** 0.17.0：结算页按档位重排 —— V/VS 居中限宽 520dp 两列网格，H/HL 两栏（38% 底牌说明 / 62% 数据网格），HC 紧凑摘要 */
    bucket: TableBucket = TableBucket.V,
) {
    val s = state.settlement
    if (s == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("结算中…", fontSize = 13.sp, color = HuolongPalette.OnTableMuted)
                Text("正在同步本局结算（断线重进也会自动补上）", fontSize = 10.5.sp, color = HuolongPalette.OnTableMuted.copy(alpha = 0.75f))
            }
        }
        return
    }
    val myTeam = room.myTeam
    val oppTeam = 1 - myTeam
    val winName = if (s.winnerTeam == myTeam) "我方" else "对方"
    val bm = tableMetrics(bucket)
    val hc = bm.compactLandscape
    val wide = bm.landscape && !hc
    val stats = settlementStats(state, room, winName)

    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            // ---------- HC 紧凑横屏：摘要卡（底部的准备区由 root 固定在面板外） ----------
            hc -> Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 2.dp),
            ) {
                OrnamentCard(modifier = Modifier.fillMaxWidth(), padding = 8) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SettlementHeader(room, state, myTeam, oppTeam, winName, compact = true)
                        SettlementBadges(s)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            stats.take(3).forEach { st ->
                                SettlementStatCell(st.label, st.value, st.color, Modifier.weight(1f), dense = true)
                            }
                            SettlementStatCell(
                                "下局庄家",
                                "${nickOf(room, s.nextDealerSeat)}·${relativeLabel(room.mySeat, s.nextDealerSeat)}",
                                HuolongPalette.Cream,
                                Modifier.weight(1f),
                                dense = true,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("底牌", fontSize = 9.5.sp, color = HuolongPalette.Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                s.bottomCards.forEach { card -> DisplayCardFace(card, trump = false) }
                            }
                            Text(
                                text = "底牌分 ${s.bottomPoints} · 大王×${s.bottomJokers}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (s.bottomJokers > 0) Color(0xFFFFB86B) else HuolongPalette.Cream,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (s.matchOver) {
                            Text(
                                text = "整场结束：$winName 打过 A，赢下本场。可离开房间重新开桌。",
                                fontSize = 10.sp,
                                color = HuolongPalette.Muted,
                            )
                        }
                    }
                }
            }

            // ---------- H / HL 横屏：两栏（左 38% 底牌与说明，右 62% 两列数据网格），准备区固定在底部 ----------
            wide -> OrnamentCard(modifier = Modifier.fillMaxSize(), padding = 12) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    SettlementHeader(room, state, myTeam, oppTeam, winName, compact = false)
                    SettlementBadges(s)
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(0.38f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text("底牌（${s.bottomCards.size} 张）", fontSize = 10.5.sp, color = HuolongPalette.Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                s.bottomCards.forEach { card -> DisplayCardFace(card, trump = false) }
                            }
                            Text(
                                text = "底牌分 ${s.bottomPoints} 分 · ${s.bottomJokers} 个大王",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (s.bottomJokers > 0) Color(0xFFFFB86B) else HuolongPalette.Cream,
                            )
                            Text(
                                text = if (s.laodi) {
                                    "抠底成功：闲家赢下最后一轮 → 底分 ${s.bottomPoints} × 2 = ${s.bottomPoints * 2}"
                                } else {
                                    "未抠底：庄家方赢下最后一轮，保底成功"
                                },
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = if (s.laodi) HuolongPalette.GoldBright else HuolongPalette.Muted,
                            )
                            s.rollback?.let { rb ->
                                Text(
                                    text = "速升回退：闲家 ≥120 分且最后一手 ${rb.card} 抠底成功 → 庄家继续坐庄，级别 ${rb.from} 回 ${rb.to}（双方不升级、积分不变）",
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = Color(0xFFFFB86B),
                                )
                            }
                            s.fastPromotion?.let { pr ->
                                Text(
                                    text = if (pr.trigger == "level3-jokers") {
                                        "速升直达：打 3 三王入底 → ${pr.from} 直接升到 ${pr.to}（升 8 级、积分 ±80，不按 +9 到 Q）"
                                    } else {
                                        "速升直达：打 J/A 三王抠底成功 → 闲家 ${pr.from} 直接升到 ${pr.to}（优先于回退）"
                                    },
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = Color(0xFFFFB86B),
                                )
                            }
                            Text(
                                text = "摘星速升：底牌每 1 个大王 +3 级（覆盖常规升级）" +
                                    if (room.fastLevel) "；速升规则下打 3 必扣 3 大王 → 3 王入底赢方直接升 J（3→J）"
                                    else "；原规则下底牌 3 王 +9 级（3→Q）",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = HuolongPalette.Muted,
                            )
                            Text(
                                text = if (s.bottomJokers > 0) {
                                    "本局扣王：底牌含 ${s.bottomJokers} 个大王（已按规则公开底牌）"
                                } else {
                                    "本局扣王：无人栽王（底牌不公开）"
                                },
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = HuolongPalette.Muted,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(0.62f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            stats.chunked(2).forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    row.forEach { st ->
                                        SettlementStatCell(st.label, st.value, st.color, Modifier.weight(1f))
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    if (s.matchOver) {
                        GoldDivider(Modifier.padding(vertical = 1.dp))
                        Text(
                            text = "整场结束：$winName 打过 A，赢下本场。可离开房间重新开桌。",
                            fontSize = 11.sp,
                            color = HuolongPalette.Muted,
                        )
                    } else if (showNextButton) {
                        GoldDivider(Modifier.padding(vertical = 1.dp))
                        SettlementReadyBlock(room, state, store, Modifier.fillMaxWidth())
                    }
                }
            }

            // ---------- V / VS 竖屏：居中窄卡（最大 520dp），两列数据网格，短内容垂直居中 ----------
            else -> Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            ) {
                OrnamentCard(modifier = Modifier.fillMaxWidth(), padding = 12) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        SettlementHeader(room, state, myTeam, oppTeam, winName, compact = false)
                        SettlementBadges(s)
                        stats.chunked(2).forEach { row ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                row.forEach { st ->
                                    SettlementStatCell(st.label, st.value, st.color, Modifier.weight(1f))
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "底牌",
                                modifier = Modifier.width(42.dp),
                                fontSize = 10.5.sp,
                                color = HuolongPalette.Muted,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                s.bottomCards.forEach { card -> DisplayCardFace(card, trump = false) }
                            }
                        }
                        if (s.matchOver) {
                            GoldDivider(Modifier.padding(vertical = 1.dp))
                            Text(
                                text = "整场结束：$winName 打过 A，赢下本场。可离开房间重新开桌。",
                                fontSize = 11.sp,
                                color = HuolongPalette.Muted,
                            )
                        } else if (showNextButton) {
                            GoldDivider(Modifier.padding(vertical = 1.dp))
                            SettlementReadyBlock(room, state, store, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

private data class SettlementStat(val label: String, val value: String, val color: Color = HuolongPalette.Cream)

/** 0.17.0：结算数据统一成 10 项 —— 竖屏/横屏网格与紧凑摘要共用同一份数据，避免文案前后不一致 */
private fun settlementStats(state: UiState, room: RoomState, winName: String): List<SettlementStat> {
    val s = state.settlement ?: return emptyList()
    val myTeam = room.myTeam
    val oppTeam = 1 - myTeam
    val rb = s.rollback
    val pr = s.fastPromotion
    val why = when {
        rb != null -> "速升回退 庄家回${rb.to}（闲家≥120，${rb.from} 被${rb.card} 抠底）"
        pr != null && pr.trigger == "level3-jokers" -> "打3三王速升 ${pr.from}→${pr.to}"
        pr != null -> "三王抠底速升 闲家${pr.from}→${pr.to}"
        s.upgradeReason == "zhaixing" -> "摘星 大王×${s.bottomJokers} ×3"
        else -> "常规 +1"
    }
    return listOf(
        SettlementStat("闲家得分", "${s.xianTrick} 分"),
        SettlementStat("闲家最终", "${s.xianFinal} 分（过线 ${s.threshold}）"),
        SettlementStat("底牌分", "${s.bottomPoints} 分 · 大王×${s.bottomJokers}"),
        SettlementStat(
            "本局扣王",
            if (s.bottomJokers > 0) "底牌含 ${s.bottomJokers} 个大王" else "无人栽王",
            if (s.bottomJokers > 0) Color(0xFFFFB86B) else HuolongPalette.Muted,
        ),
        SettlementStat(
            "抠底",
            if (s.laodi) "成功 · 底分×2=${s.bottomPoints * 2}" else "未抠底 · 保底成功",
            if (s.laodi) HuolongPalette.GoldBright else Color(0xFF8FD0B2),
        ),
        SettlementStat("胜方", if (s.matchOver) "$winName · 打过 A 赢下整场" else winName, HuolongPalette.GoldBright),
        SettlementStat(
            "升级",
            when {
                rb != null -> "${if (rb.team == myTeam) "我方" else "对方"}庄家回 ${rb.to} · 继续坐庄（闲家≥120，${rb.from} 被 ${rb.card} 抠底）"
                pr != null -> "${if (pr.team == myTeam) "我方" else "对方"} ${pr.from}→${pr.to} · $why"
                s.upgradeLevels > 0 -> "$winName 升 ${s.upgradeLevels} 级 · $why"
                else -> "本局不升级"
            },
            if (rb != null || pr != null || s.upgradeLevels > 0) HuolongPalette.GoldBright else HuolongPalette.Muted,
        ),
        SettlementStat("双方级别", "我 ${s.levels[myTeam]} · 对 ${s.levels[oppTeam]}"),
        SettlementStat(
            "积分",
            "我 ${s.scores[myTeam]}（${signed(s.scoreChanges[myTeam])}）· 对 ${s.scores[oppTeam]}（${signed(s.scoreChanges[oppTeam])}）",
        ),
        SettlementStat(
            "下局庄家",
            "${nickOf(room, s.nextDealerSeat)}（${relativeLabel(room.mySeat, s.nextDealerSeat)}）",
        ),
    )
}

@Composable
private fun SettlementHeader(
    room: RoomState,
    state: UiState,
    myTeam: Int,
    oppTeam: Int,
    winName: String,
    compact: Boolean,
) {
    val s = state.settlement ?: return
    val iWon = s.winnerTeam == myTeam
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    if (iWon) listOf(Color(0x66E7B75A), Color(0x226B4A1A))
                    else listOf(Color(0x667A1D23), Color(0x22401A1A)),
                ),
            )
            .border(
                1.dp,
                if (iWon) HuolongPalette.Gold.copy(alpha = 0.7f) else Color(0x66FFB4AB),
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 5.dp else 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 0.12.0 学欢乐斗地主结算页：结果大字用竖向渐变烫金（输则红金）+ 衬线体 + 投影，一眼定胜负
            Text(
                text = "${winName}胜",
                style = TextStyle(
                    brush = Brush.verticalGradient(
                        if (iWon) listOf(Color(0xFFFFF6C8), Color(0xFFFFD35C), Color(0xFFD18F24))
                        else listOf(Color(0xFFFFD9D3), Color(0xFFFF8E84), Color(0xFFB23A32)),
                    ),
                    fontSize = if (compact) 20.sp else 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = if (compact) 1.sp else 2.sp,
                    shadow = Shadow(
                        color = if (iWon) Color(0xAA8A5A12) else Color(0xAA5A1512),
                        offset = Offset(0f, 2f),
                        blurRadius = 6f,
                    ),
                ),
            )
            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "第 ${s.roundNo} 局结算" + if (s.matchOver) " · 打过 A 赢下整场" else "",
                    fontSize = if (compact) 10.5.sp else 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = HuolongPalette.Cream,
                )
                val rb = s.rollback
                val pr = s.fastPromotion
                Text(
                    text = when {
                        rb != null -> "速升回退：庄家继续坐庄 · 级别回 ${rb.to}（闲家≥120，${rb.from} 被 ${rb.card} 抠底）"
                        pr != null -> if (pr.trigger == "level3-jokers") {
                            "速升直达：打 3 三王入底 · ${pr.from} 直接升到 ${pr.to}"
                        } else {
                            "速升直达：打 J/A 三王抠底成功 · 闲家 ${pr.from} 直接升到 ${pr.to}"
                        }
                        s.upgradeLevels > 0 -> "$winName 升 ${s.upgradeLevels} 级 · ${if (s.upgradeReason == "zhaixing") "摘星" else "常规升级"}"
                        else -> "本局不升级"
                    },
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    color = HuolongPalette.GoldBright,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "级别 ${s.levels[myTeam]} : ${s.levels[oppTeam]}",
                    fontSize = if (compact) 10.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = HuolongPalette.Cream,
                )
                Text(
                    text = "积分 ${signed(s.scoreChanges[myTeam])} / ${signed(s.scoreChanges[oppTeam])}",
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    color = HuolongPalette.Muted,
                )
            }
        }
    }
}

@Composable
private fun SettlementBadges(s: Settlement) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        SettleBadge(if (s.laodi) "抠底成功" else "保底成功", if (s.laodi) HuolongPalette.GoldBright else Color(0xFF8FD0B2))
        val rb = s.rollback
        val pr = s.fastPromotion
        when {
            rb != null -> SettleBadge("速升回退 · 庄家回 ${rb.to}", Color(0xFFFFB86B))
            pr != null -> SettleBadge(
                if (pr.trigger == "level3-jokers") "打3三王速升 · ${pr.from}→${pr.to}" else "三王抠底速升 · ${pr.from}→${pr.to}",
                Color(0xFFFFB86B),
            )
            s.upgradeReason == "zhaixing" -> SettleBadge("摘星升级 +${s.upgradeLevels}", HuolongPalette.GoldBright)
            s.upgradeLevels > 0 -> SettleBadge("常规升级 +${s.upgradeLevels}", HuolongPalette.GoldBright)
            else -> SettleBadge("本局不升级", HuolongPalette.Muted)
        }
        if (s.bottomJokers > 0) SettleBadge("底牌大王 ×${s.bottomJokers}", Color(0xFFFFB86B))
    }
}

@Composable
private fun SettlementStatCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0x550A241C))
            .border(1.dp, HuolongPalette.Gold.copy(alpha = 0.18f), shape)
            .padding(horizontal = 8.dp, vertical = if (dense) 3.dp else 6.dp),
    ) {
        Text(
            text = label,
            fontSize = if (dense) 9.sp else 9.5.sp,
            lineHeight = if (dense) 11.sp else 12.sp,
            color = HuolongPalette.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontSize = if (dense) 10.5.sp else 12.sp,
            lineHeight = if (dense) 13.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 0.8.0 结算页「准备」区：4 家准备状态 + 准备按钮；0.16.0 增加准备倒计时、自动续局开关与倒计时 */
@Composable
private fun SettlementReadyBlock(
    room: RoomState,
    state: UiState,
    store: GameStore,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    val mySeat = room.mySeat
    val myReady = room.seat(mySeat)?.ready == true
    val occupied = room.seats.filter { it.occupied }
    val readyCount = occupied.count { it.ready }
    val total = occupied.size.coerceAtLeast(4)
    val isHost = mySeat == room.hostSeat
    val autoNext = room.autoNext

    // 0.16.0 倒计时：每 250ms 刷新；服务端 deadline 用 room.state 帧 ts 算出的时钟偏移换算成本机时间
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(room.readyDeadline, room.autoNextDeadline, room.phase) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(250)
        }
    }
    val serverNow = nowMs + state.serverClockOffsetMs
    val readyRemain = room.readyDeadline?.let { maxOf(0, ((it - serverNow + 999) / 1000).toInt()) }
    val autoRemain = room.autoNextDeadline?.let { maxOf(0, ((it - serverNow + 999) / 1000).toInt()) }
    val hint = when {
        autoNext && autoRemain != null && myReady -> "你已准备（$readyCount/$total）· $autoRemain 秒后自动开下一局"
        autoNext && autoRemain != null -> "已开自动续局：$autoRemain 秒后自动开下一局，点下方按钮立即继续"
        autoNext -> "已开自动续局：下一局将自动开始，点下方按钮立即继续"
        myReady && readyRemain != null -> "你已准备（$readyCount/$total）· $readyRemain 秒后未准备玩家将自动准备"
        myReady -> "你已准备（$readyCount/$total），4 家都准备好立即开下一局…"
        readyRemain != null -> "4 家准备好立即开下一局（机器人自动算准备好）· $readyRemain 秒后自动准备"
        else -> "4 家都准备好立即开下一局（机器人自动算准备好）"
    }
    val soon = (autoRemain ?: readyRemain)?.let { it in 0..5 } == true

    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (dense) 3.dp else 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            occupied.forEach { s ->
                val isMe = s.seat == mySeat
                val shape = RoundedCornerShape(10.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (s.ready) Color(0x2A1F6B52) else Color(0x660B241C))
                        .border(
                            if (isMe) 1.4.dp else 1.dp,
                            if (s.ready) Color(0xAA6FD3A6) else Color(0x55D8B36A),
                            shape,
                        )
                        .padding(horizontal = 3.dp, vertical = if (dense) 2.dp else 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            if (isMe) "我" else relativeLabel(mySeat, s.seat),
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = HuolongPalette.GoldBright,
                        )
                        Text(
                            s.nickname.take(5),
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            color = HuolongPalette.Cream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (s.ready) Color(0xFF6FD3A6) else Color(0x66B6CCBE)),
                        )
                        Text(
                            when {
                                s.ready && s.isBot -> "机器人"
                                s.ready && s.autoPlay && !s.connected -> "已离开·托管"
                                s.ready -> "已准备"
                                s.autoPlay -> "托管中"
                                else -> "未准备"
                            },
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (s.ready) Color(0xFF9FE7C6) else HuolongPalette.Muted,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = hint,
                modifier = Modifier.weight(1f),
                fontSize = if (dense) 10.sp else 11.sp,
                lineHeight = if (dense) 13.sp else 15.sp,
                color = if (myReady || autoNext || soon) HuolongPalette.GoldBright else HuolongPalette.Muted,
            )
            if (isHost) {
                // 0.16.0 房主开关：自动续局（结算倒计时后自动开下一局）
                val pill = RoundedCornerShape(50)
                Box(
                    modifier = Modifier
                        .clip(pill)
                        .background(if (autoNext) Color(0x3342D392) else Color(0x33FFFFFF))
                        .border(1.dp, if (autoNext) Color(0xAA6FD3A6) else Color(0x66D8B36A), pill)
                        .clickable { store.setAutoNext(!autoNext) }
                        .padding(horizontal = 8.dp, vertical = if (dense) 2.dp else 4.dp),
                ) {
                    Text(
                        text = if (autoNext) "自动续局 · 开" else "自动续局 · 关",
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (autoNext) Color(0xFF9FE7C6) else HuolongPalette.GoldBright,
                    )
                }
            }
        }
        GoldButton(
            onClick = { store.readyForNextRound() },
            enabled = !myReady && state.pending == null,
            modifier = Modifier.fillMaxWidth().height(if (dense) 38.dp else 46.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                text = when {
                    myReady -> "已准备 · 等待其他玩家（$readyCount/$total）"
                    autoNext -> "立即继续"
                    else -> "准 备"
                },
                fontSize = if (dense) 13.5.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (myReady || autoNext) 0.sp else 4.sp,
            )
        }
    }
}

@Composable
private fun SettleBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun SettleLine(label: String, value: String, valueColor: Color = HuolongPalette.Cream) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.width(60.dp),
            fontSize = 11.sp,
            color = HuolongPalette.Muted,
        )
        Text(value, modifier = Modifier.weight(1f), fontSize = 12.sp, color = valueColor)
    }
}

private fun signed(value: Int): String = if (value > 0) "+$value" else value.toString()

// ------------------------------------------------------------------ 保活与提醒

/** 0.9.0 「轮到你出牌」提示胶囊：金色底 + 呼吸光晕 + 倒计时，放在手牌区操作条里 */
@Composable
private fun TurnBadge(remain: Int, compact: Boolean = false) {
    val inf = rememberInfiniteTransition(label = "turn-badge")
    val glow by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(620, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "turn-badge-glow",
    )
    val danger = remain in 1..5
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .shadow(
                if (danger) 6.dp else 9.dp,
                shape,
                clip = false,
                ambientColor = Color(0xFFFFC94A),
                spotColor = Color(0xFFFFC94A),
            )
            .clip(shape)
            .background(
                if (danger) Brush.verticalGradient(listOf(Color(0xFFD8695F), Color(0xFF9A332D)))
                else Brush.verticalGradient(listOf(Color(0xFFFFEFB8), Color(0xFFE3AD4B), Color(0xFFBE822A))),
            )
            .border(
                if (compact) 1.1.dp else 1.5.dp,
                (if (danger) Color(0xFFFFC9C2) else Color(0xFFFFF6D8)).copy(alpha = glow),
                shape,
            )
            .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 6.dp else 7.dp)
                .clip(CircleShape)
                .background(if (danger) Color.White else Color(0xFFB3261E)),
        )
        Text(
            text = if (compact) "该你出牌" else "轮到你出牌",
            fontSize = if (compact) 11.sp else 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (danger) Color.White else Color(0xFF2A1D08),
            maxLines = 1,
            letterSpacing = 0.5.sp,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (danger) Color(0x66000000) else Color(0x332A1D08))
                .padding(horizontal = if (compact) 4.dp else 5.dp, vertical = 0.5.dp),
        ) {
            Text(
                text = "${remain}s",
                fontSize = if (compact) 10.sp else 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (danger) Color.White else Color(0xFF2A1D08),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Suppress("DEPRECATION")
private fun vibrateOnce(ctx: Context, ms: Long) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator == null || !vibrator.hasVibrator()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        vibrator.vibrate(ms)
    }
}

/** 轮到自己：震动 + 轻提示音；剩 10 秒 / 5 秒再短震一次 */
@Composable
private fun TurnAlert(isMyTurn: Boolean, remainTurn: Int, sfxEnabled: Boolean = true) {
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val tone = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { tone?.release() } }
    }
    LaunchedEffect(isMyTurn, sfxEnabled) {
        if (isMyTurn && sfxEnabled) {
            runCatching { vibrateOnce(appCtx, 220L) }
            runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 140) }
        }
    }
    LaunchedEffect(isMyTurn, remainTurn, sfxEnabled) {
        if (isMyTurn && sfxEnabled && (remainTurn == 10 || remainTurn == 5)) {
            runCatching { vibrateOnce(appCtx, 130L) }
            runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 90) }
        }
    }
}

// ------------------------------------------------------------------ 出牌语音播报（0.9.0）

/**
 * 根据本墩第 index 手牌决定喊哪句语音包台词（0.14.0 起所有出牌都有声）：
 * - 非主牌花色首出后，后续玩家用主牌杀 → 「杀了」；断门不杀改垫副牌 → 「溜了」（优先于牌名）；
 * - 其余按牌型报牌名：单张「单X」（王：出大王/出小王）、对子「对X」（对二/对大王/对小王）、三张「流星X」；
 * - 跟牌时若不是同面牌型（垫牌/凑张数）→ 「跟上」；首家不会出现不成牌型。
 */
internal fun announceKey(
    index: Int,
    trick: List<TrickPlay>,
    cards: List<Card>,
    level: String,
    trumpSuit: String?,
): String? {
    if (cards.isEmpty()) return null
    if (index > 0) {
        val lead = trick.firstOrNull()?.cards.orEmpty()
        if (lead.isEmpty()) return null
        // 首家出的副牌花色（null = 首家出的是主牌，不喊杀/溜）
        val leadSuit = lead.firstOrNull { !isTrumpCard(it, level, trumpSuit) }?.suit
        if (leadSuit != null) {
            val allTrump = cards.all { isTrumpCard(it, level, trumpSuit) }
            if (allTrump) return VoiceKeys.KILL
            val hasLead = cards.any { it.suit == leadSuit && !isTrumpCard(it, level, trumpSuit) }
            if (!hasLead) return VoiceKeys.LIU
        }
    }
    val rank = cards.first().rank
    return when (patternOf(cards)) {
        PatternKind.SINGLE -> singleKey(rank)
        PatternKind.PAIR -> pairKey(rank)
        PatternKind.TRIPLE -> when (rank) {
            "BJ", "SJ" -> "tj"
            "3", "4", "5", "6", "7", "8", "9", "10" -> "t$rank"
            "J" -> "tjq"
            "Q" -> "tq"
            "K" -> "tk"
            "A" -> "ta"
            "2" -> "t2"
            else -> null
        }
        PatternKind.MIXED -> if (index > 0) VoiceKeys.FOLLOW else null
    }
}

/** 单张牌名：3..10→s3..s10；J/Q/K/A→sjq/sq/sk/sa；2→s2；大王/小王沿用 bj/sj */
internal fun singleKey(rank: String): String? = when (rank) {
    "BJ" -> VoiceKeys.BJ
    "SJ" -> VoiceKeys.SJ
    "2" -> "s2"
    "J" -> "sjq"
    "Q" -> "sq"
    "K" -> "sk"
    "A" -> "sa"
    "3", "4", "5", "6", "7", "8", "9", "10" -> "s$rank"
    else -> null
}

/** 对子牌名：3..10→p3..p10；J/Q/K/A→pjq/pq/pk/pa；对二/对大王/对小王沿用 p2/pbj/psj */
internal fun pairKey(rank: String): String? = when (rank) {
    "BJ" -> VoiceKeys.PBJ
    "SJ" -> VoiceKeys.PSJ
    "2" -> VoiceKeys.P2
    "J" -> "pjq"
    "Q" -> "pq"
    "K" -> "pk"
    "A" -> "pa"
    "3", "4", "5", "6", "7", "8", "9", "10" -> "p$rank"
    else -> null
}
