package com.datong.huolong

import android.app.Application
import com.datong.huolong.data.GameStore

/** 单例容器：连接与状态仓库全局只有一份，Activity 重建不会丢连接 */
object AppGraph {
    lateinit var store: GameStore
}

class HuolongApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.store = GameStore(this)
    }
}