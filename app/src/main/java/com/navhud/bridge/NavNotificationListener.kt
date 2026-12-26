package com.navhud.bridge

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** 监听导航 App 通知, 解析出转向/距离/路名后组帧发送给大屏 */
class NavNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        val title = n.extras?.getString(Notification.EXTRA_TITLE)
        val text = n.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()

        val snap = NavParser.parse(title, text) ?: return   // 非导航通知直接忽略
        BridgeHub.sendSnapshot(snap.turn, snap.dist, snap.road)
    }
}
