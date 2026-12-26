package com.navhud.bridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray

/**
 * 监听高德车机版内部广播, 解析信号灯态/倒计时与道路名。
 * Action: AUTONAVI_STANDARD_BROADCAST_SEND; 字段位于 Intent Extras。
 *
 * KEY_TYPE 60073 信号灯: trafficLightStatus / redLightCountDownSeconds / dir / lightsData
 * KEY_TYPE 60021 当前道路名: curRoadName
 * KEY_TYPE 10001 引导: CUR_ROAD_NAME / CUR_SPEED
 */
class NavBroadcastReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION = "AUTONAVI_STANDARD_BROADCAST_SEND"
        private const val KEY_TYPE = "KEY_TYPE"

        private const val T_LIGHT   = 60073
        private const val T_ROAD    = 60021
        private const val T_GUIDE    = 10001
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        val extras = intent?.extras ?: return
        val type = when (val k = extras[KEY_TYPE]) {
            is Int -> k
            is String -> k.toIntOrNull() ?: return
            else -> return
        }

        when (type) {
            T_LIGHT  -> handleLight(extras)
            T_ROAD   -> extras.getString("curRoadName")?.let { BridgeHub.updateRoad(it) }
            T_GUIDE  -> {
                extras.getString("CUR_ROAD_NAME")?.let { BridgeHub.updateRoad(it) }
                extras.getIntOrNull("CUR_SPEED")?.let { BridgeHub.speedKmh = it }
            }
        }
    }

    private fun handleLight(e: android.os.Bundle) {
        // 清空报文
        val clear = e.getBoolean("clearLights", false) ||
            e.getBoolean("EXTRA_CLEAR_LIGHTS", false)
        val lightsData = e.getString("lightsData")

        if (!lightsData.isNullOrBlank()) {
            if (lightsData == "[]" || clear) { BridgeHub.clearLight(); return }
            parseLightsData(lightsData)
            return
        }
        if (clear) { BridgeHub.clearLight(); return }

        // 单灯报文(-1 为黄灯, 属合法值, 不能用会过滤 -1 的辅助方法)
        if (!e.containsKey("trafficLightStatus")) return
        val status = e.getInt("trafficLightStatus", 0)
        val countdown = e.getInt("redLightCountDownSeconds", 0)
        val light = mapSingleStatus(status)
        BridgeHub.updateLight(light, if (light == FrameBuilder.LIGHT_OFF) 0 else countdown)
    }

    /** 巡航三方向数组: status 0=红 1=绿 2=黄; dir 1=左 2=直 3=右; 主灯优先直行 */
    private fun parseLightsData(json: String) {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return
        var pickedStatus: Int? = null
        var pickedCountdown = 0
        var straight: Triple<Int, Int, Int>? = null

        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val status = o.optInt("status", -1)
            val countdown = o.optInt("countdown", 0)
            val dir = o.optInt("dir", 0)
            val mapped = mapArrayStatus(status)
            if (mapped == FrameBuilder.LIGHT_OFF) continue
            if (dir == 2) straight = Triple(mapped, countdown, dir)
            if (pickedStatus == null) { pickedStatus = mapped; pickedCountdown = countdown }
        }
        straight?.let { pickedStatus = it.first; pickedCountdown = it.second }

        val status = pickedStatus
        if (status == null) { BridgeHub.clearLight() }
        else BridgeHub.updateLight(status, pickedCountdown)
    }

    /** 单灯 trafficLightStatus: 1=红 4=绿 -1=黄 */
    private fun mapSingleStatus(v: Int): Int = when (v) {
        1 -> FrameBuilder.LIGHT_RED
        4 -> FrameBuilder.LIGHT_GREEN
        -1 -> FrameBuilder.LIGHT_YELLOW
        else -> FrameBuilder.LIGHT_OFF
    }

    /** lightsData.status: 0=红 1=绿 2=黄 */
    private fun mapArrayStatus(v: Int): Int = when (v) {
        0 -> FrameBuilder.LIGHT_RED
        1 -> FrameBuilder.LIGHT_GREEN
        2 -> FrameBuilder.LIGHT_YELLOW
        else -> FrameBuilder.LIGHT_OFF
    }

    private fun android.os.Bundle.getIntOrNull(key: String): Int? =
        if (containsKey(key)) getInt(key, -1).takeIf { it != -1 } else null
}
