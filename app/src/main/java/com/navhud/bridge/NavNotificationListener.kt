package com.navhud.bridge

import android.app.Notification
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * 常驻服务: 监听导航 App 通知(兜底取转向/距离/路名),
 * 同时注册高德内部广播接收器(取灯态/倒计时/路名), 跟随本服务生命周期。
 */
class NavNotificationListener : NotificationListenerService() {

    private var broadcastReceiver: NavBroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        broadcastReceiver = NavBroadcastReceiver()
        val filter = IntentFilter(NavBroadcastReceiver.ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(broadcastReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(broadcastReceiver, filter)
        }
    }

    override fun onDestroy() {
        broadcastReceiver?.let { runCatching { unregisterReceiver(it) } }
        broadcastReceiver = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        val title = n.extras?.getString(Notification.EXTRA_TITLE)
        val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()

        val snap = NavParser.parse(title, text) ?: return   // 非导航通知直接忽略
        BridgeHub.updateGuide(snap.turn, snap.dist, snap.road,
            snap.nextRoad, snap.speedLimit)
    }
}
