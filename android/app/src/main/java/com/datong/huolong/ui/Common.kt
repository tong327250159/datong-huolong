package com.datong.huolong.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.pm.ActivityInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datong.huolong.data.Notice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect

/**
 * StateFlow → Compose State。
 * 不用 collectAsStateWithLifecycle 是刻意的：阶段 4 没有多页面导航，
 * 手写 10 行能避免多引一个 lifecycle-compose 依赖。
 */
@Composable
fun <T> StateFlow<T>.collectState(): State<T> {
    val holder = remember { mutableStateOf(value) }
    LaunchedEffect(this) {
        collect { holder.value = it }
    }
    return holder
}

@Composable
fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(15.dp)
                .background(HuolongPalette.Gold, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = HuolongPalette.Gold,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 把技术错误码翻译成玩家能看懂的提示（0.22.0）。 */
internal fun friendlyNoticeText(notice: Notice): String = when (notice.code) {
    "ERR_SESSION" -> "登录状态已过期，请断开后重新连接"
    "ERR_ROOM_NOT_FOUND" -> "房间不存在，可能已经被解散"
    "ERR_ROOM_FULL" -> "房间已经满员了"
    "ERR_ROOM_STARTED" -> "这桌已经开局，等下一局再加入"
    "ERR_BAD_PASSWORD" -> "房间密码不对，请核对后再试"
    "ERR_NOT_IN_ROOM" -> "你当前不在房间里"
    "ERR_RATE_LIMIT", "ERR_TOO_FAST" -> "操作太频繁，稍等一下再试"
    "ERR_VERSION" -> "客户端版本不一致，请更新到最新版"
    "ERR_NAME_TAKEN" -> "昵称已经被占用，换一个试试"
    else -> notice.message.ifBlank { "操作没有成功，请再试一次" }
}

@Composable
fun NoticeBar(notice: Notice, onDismiss: () -> Unit) {
    val text = friendlyNoticeText(notice)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = HuolongPalette.RedDeep,
        border = BorderStroke(1.dp, HuolongPalette.Red.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = HuolongPalette.OnAction,
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onDismiss) { Text("知道了", color = HuolongPalette.OnAction) }
        }
    }
}

/** 主按钮：主题主色渐变 + 高光描边 + 主题内容色，棋牌厅质感（A 金 / B 琥珀 / C 石青）。 */
@Composable
fun GoldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Button(
        onClick = onClick,
        modifier = modifier
            .shadow(if (enabled) 5.dp else 0.dp, shape, clip = false)
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.verticalGradient(
                        listOf(HuolongPalette.PrimaryBright, HuolongPalette.Primary, HuolongPalette.PrimaryDeep),
                    )
                } else {
                    Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelSoft))
                },
            )
            .border(1.dp, if (enabled) HuolongPalette.PrimaryBright else HuolongPalette.PanelBorder, shape),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = HuolongPalette.OnPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = HuolongPalette.Muted.copy(alpha = 0.55f),
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

/** 次主按钮：主题辅助色填充（A 松石绿 / B 松绿 / C 青灰），用于「加入房间」等并列主操作。 */
@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Button(
        onClick = onClick,
        modifier = modifier
            .shadow(if (enabled) 4.dp else 0.dp, shape, clip = false)
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.verticalGradient(
                        listOf(HuolongPalette.HintBright, HuolongPalette.Hint, HuolongPalette.HintDeep),
                    )
                } else {
                    Brush.verticalGradient(listOf(HuolongPalette.Panel, HuolongPalette.PanelSoft))
                },
            )
            .border(1.dp, if (enabled) HuolongPalette.HintBright.copy(alpha = 0.85f) else HuolongPalette.PanelBorder, shape),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = HuolongPalette.OnHint,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = HuolongPalette.Muted.copy(alpha = 0.55f),
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

/** 次按钮：透明深色底 + 细边 */
@Composable
fun GhostButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        border = BorderStroke(1.dp, if (enabled) HuolongPalette.PanelBorder else HuolongPalette.PanelBorder.copy(alpha = 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = HuolongPalette.Panel,
            contentColor = HuolongPalette.GoldBright,
            disabledContentColor = HuolongPalette.Muted.copy(alpha = 0.55f),
        ),
        contentPadding = contentPadding,
        content = content,
    )
}

/** 横竖屏切换按钮：点一下锁定到另一方向（manifest 不再锁竖屏） */
@Composable
fun OrientationToggle(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    TextButton(
        modifier = modifier,
        onClick = {
            activity?.requestedOrientation = if (landscape) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        },
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
    ) {
        Text(
            text = if (landscape) "竖屏" else "横屏",
            fontSize = 12.sp,
            color = HuolongPalette.OnBackdropAccent,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 返回「切换横屏/竖屏」的文案与动作，供牌桌“更多”菜单统一调用 */
@Composable
fun rememberOrientationSwitcher(): Pair<String, () -> Unit> {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    return if (landscape) {
        "切换竖屏" to { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    } else {
        "切换横屏" to { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 服务端给的是绝对时间戳，这里只做本地倒计时显示，不做任何规则判断。
 * cap：显示上限（出牌倒计时 30 秒，避免设备时钟略慢于服务端时首帧显示成 31s）
 */
@Composable
fun rememberRemainSeconds(deadline: Long?, cap: Int = Int.MAX_VALUE): Int {
    val target = deadline ?: 0L
    var remain by remember(target) { mutableStateOf(secondsLeft(target, cap)) }
    LaunchedEffect(target) {
        while (true) {
            remain = secondsLeft(target, cap)
            if (remain <= 0) break
            delay(500)
        }
    }
    return remain
}

fun secondsLeft(deadline: Long, cap: Int = Int.MAX_VALUE): Int {
    if (deadline <= 0L) return 0
    val diff = deadline - System.currentTimeMillis()
    val s = if (diff <= 0L) 0 else ((diff + 999L) / 1000L).toInt()
    return minOf(s, cap)
}