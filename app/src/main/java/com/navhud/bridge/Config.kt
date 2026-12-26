package com.navhud.bridge

/** 大屏固件常量, 与 NavHUD_LVGL_UI 固件保持一致 */
object Config {
    const val DEVICE_NAME = "NavHUD-HUD"
    const val SERVICE_UUID = "0000ffb0-0000-1000-8000-00805f9b34fb"
    const val CHAR_UUID    = "0000ffb1-0000-1000-8000-00805f9b34fb"

    /** 扫描到目标后等待服务发现/连接的超时(ms) */
    const val CONNECT_TIMEOUT_MS = 10_000L
}
