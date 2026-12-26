package com.navhud.bridge

import android.content.Context

/** 全局共享: 同一 BLE 连接 + 最新导航/灯态快照, 供通知监听与广播接收器共用 */
object BridgeHub {

    private var manager: BleBridgeManager? = null

    /** 最新车速(km/h), 由车速提供方回填 */
    @Volatile var speedKmh: Int = 0

    // ---- 导航引导快照(通知监听为主, 广播补充路名) ----
    @Volatile private var turn: Char = 'S'
    @Volatile private var dist: Int = 0
    @Volatile private var road: String = ""

    // ---- 信号灯态(高德广播 60073) ----
    @Volatile private var light: Int = FrameBuilder.LIGHT_OFF
    @Volatile private var countdown: Int = 0

    fun init(context: Context) {
        if (manager == null) {
            manager = BleBridgeManager(context.applicationContext)
        }
        manager?.start()
    }

    fun bindListener(l: BleBridgeManager.Listener) {
        manager?.setListener(l)
    }

    /** 通知解析出引导信息后回填: 转向/距离/路名 */
    fun updateGuide(turn: Char, dist: Int, road: String) {
        this.turn = turn
        this.dist = dist
        if (road.isNotEmpty()) this.road = road
        sendFrame()
    }

    /** 广播回填当前道路名 */
    fun updateRoad(road: String) {
        if (road.isNotBlank()) { this.road = road; sendFrame() }
    }

    /** 广播回填信号灯态: light 见 FrameBuilder.LIGHT_*, countdown 秒数 */
    fun updateLight(light: Int, countdown: Int) {
        this.light = light
        this.countdown = countdown
        sendFrame()
    }

    /** 灯态超时清除(收到清空报文时调用) */
    fun clearLight() {
        this.light = FrameBuilder.LIGHT_OFF
        this.countdown = 0
        sendFrame()
    }

    /** 用当前最新状态组一帧并发送给大屏 */
    private fun sendFrame() {
        val frame = FrameBuilder.build(turn, dist, speedKmh, road, light, countdown)
        manager?.send(frame)
    }
}
