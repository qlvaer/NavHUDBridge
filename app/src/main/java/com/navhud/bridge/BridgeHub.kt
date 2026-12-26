package com.navhud.bridge

import android.content.Context

/** 全局共享: 同一 BLE 连接 + 当前车速, 供 MainActivity 与通知监听服务共用 */
object BridgeHub {

    private var manager: BleBridgeManager? = null

    /** 最新车速(km/h), 由车速提供方回填 */
    @Volatile var speedKmh: Int = 0

    fun init(context: Context) {
        if (manager == null) {
            manager = BleBridgeManager(context.applicationContext)
        }
        manager?.start()
    }

    fun bindListener(l: BleBridgeManager.Listener) {
        manager?.setListener(l)
    }

    /** 解析出导航字段后组帧并发送, 车速取当前最新值 */
    fun sendSnapshot(turn: Char, dist: Int, road: String) {
        val frame = FrameBuilder.build(turn, dist, speedKmh, road)
        manager?.send(frame)
    }
}
