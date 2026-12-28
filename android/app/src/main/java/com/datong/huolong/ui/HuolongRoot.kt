package com.datong.huolong.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.datong.huolong.AppGraph
import com.datong.huolong.data.LinkState

@Composable
fun HuolongRoot() {
    val store = AppGraph.store
    val state by store.state.collectState()
    val context = LocalContext.current

    // 0.7.0：连接成功后按「背景音乐」开关播放/停止古风 BGM；退后台暂停、回前台续播
    LaunchedEffect(state.link, state.musicEnabled) {
        GameSound.setBgmEnabled(context, state.link == LinkState.OPEN && state.musicEnabled)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> GameSound.setForeground(true)
                Lifecycle.Event.ON_PAUSE -> GameSound.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val theme = themeById(state.themeId)
    // 调色板是 Snapshot state：在根组合阶段同步绑定当前主题，首帧即为正确配色；
    // 主题 id 变化时在读色处自动重组/重绘，不需要重建页面，弹窗与输入状态得以保留。
    HuolongPalette.bind(theme.scheme)
    HuolongTheme(theme.scheme) {
        TableBackdrop(modifier = Modifier.fillMaxSize(), themeId = theme.id) {
            Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                when {
                    state.room != null -> RoomScreen(state, store)
                    state.link == LinkState.OPEN -> LobbyScreen(state, store)
                    else -> ConnectScreen(state, store)
                }
            }
        }
    }
}