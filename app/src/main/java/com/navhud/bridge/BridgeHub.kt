package com.navhud.bridge

import android.content.Context
import java.util.Calendar

/** 全局共享: 同一 BLE 连接 + 最新导航/三方向灯态快照, 供通知监听、广播接收器与 UI 共用 */
object BridgeHub {

    private var manager: BleBridgeManager? = null

    @Volatile var speedKmh: Int = 0

    // ---- 导航引导(通知监听为主, 广播补充路名) ----
    @Volatile private var turn: Char = 'S'
    @Volatile private var dist: Int = 0
    @Volatile private var road: String = ""
    @Volatile private var nextRoad: String = ""
    @Volatile private var speedLimit: Int = 0

    // ---- 三方向灯态: 索引 0=左 1=直行 2=右 ----
    private val light = IntArray(3) { FrameBuilder.LIGHT_OFF }
    private val cd = IntArray(3) { 0 }

    /** 最近一条广播/通知诊断摘要, 供主页展示 */
    @Volatile var diagnostic: String = "等待导航报文…"

    fun init(context: Context) {
        if (manager == null) {
            manager = BleBridgeManager(context.applicationContext)
        }
        manager?.start()
    }

    fun bindListener(l: BleBridgeManager.Listener) {
        manager?.setListener(l)
    }

    fun startBridge() { manager?.start() }
    fun stopBridge() { manager?.stop() }

    // ---- 引导回填 ----
    fun updateGuide(turn: Char, dist: Int, road: String,
                    nextRoad: String = "", speedLimit: Int = 0) {
        this.turn = turn
        this.dist = dist
        if (road.isNotEmpty()) this.road = road
        if (nextRoad.isNotEmpty()) this.nextRoad = nextRoad
        if (speedLimit > 0) this.speedLimit = speedLimit
        sendFrame()
    }

    fun updateRoad(road: String) {
        if (road.isNotBlank()) { this.road = road; sendFrame() }
    }

    fun updateNextRoad(road: String) {
        if (road.isNotBlank()) { this.nextRoad = road; sendFrame() }
    }

    fun updateSpeedLimit(limit: Int) {
        if (limit > 0) { this.speedLimit = limit; sendFrame() }
    }

    // ---- 三方向灯态回填; dir: 1=左 2=直 3=右 ----
    fun setLane(dir: Int, status: Int, countdown: Int) {
        val idx = when (dir) {
            1 -> FrameBuilder.LANE_LEFT
            2 -> FrameBuilder.LANE_STR
            3 -> FrameBuilder.LANE_RIGHT
            else -> return
        }
        light[idx] = status
        cd[idx] = countdown
        sendFrame()
    }

    fun clearLanes() {
        light.fill(FrameBuilder.LIGHT_OFF)
        cd.fill(0)
        sendFrame()
    }

    // ---- 供 UI 读取 ----
    fun laneStatus(idx: Int) = light.getOrElse(idx) { FrameBuilder.LIGHT_OFF }
    fun laneCd(idx: Int) = cd.getOrElse(idx) { 0 }
    fun guideTurn() = turn
    fun guideDist() = dist
    fun guideRoad() = road
    fun guideNextRoad() = nextRoad
    fun guideSpeedLimit() = speedLimit

    /** 试灯: 直接向大屏发一帧指定灯色(三槽同色), 不改写正常状态 */
    fun testLight(status: Int) {
        val now = Calendar.getInstance()
        val frame = FrameBuilder.build(turn, dist, speedKmh, road,
            status, 0, status, 0, status, 0,
            hour = now.get(Calendar.HOUR_OF_DAY), minute = now.get(Calendar.MINUTE),
            nextRoad = nextRoad, speedLimit = speedLimit)
        manager?.send(frame)
    }

    private fun sendFrame() {
        val now = Calendar.getInstance()
        val frame = FrameBuilder.build(turn, dist, speedKmh, road,
            light[0], cd[0], light[1], cd[1], light[2], cd[2],
            hour = now.get(Calendar.HOUR_OF_DAY), minute = now.get(Calendar.MINUTE),
            nextRoad = nextRoad, speedLimit = speedLimit)
        manager?.send(frame)
    }
}
