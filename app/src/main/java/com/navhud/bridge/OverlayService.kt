package com.navhud.bridge

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/** 可拖动悬浮窗: 显示直行方向灯色与倒计时; 需悬浮窗权限 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var view: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var startX = 0; private var startY = 0
    private var touchX = 0; private var touchY = 0

    private val refreshTask = object : Runnable {
        override fun run() { render(); handler.postDelayed(this, 500) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            stopSelf()
            return START_NOT_STICKY
        }
        addOverlay()
        handler.post(refreshTask)
        return START_STICKY
    }

    private fun addOverlay() {
        if (view != null) return
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = 40; lp.y = 160

        val tv = TextView(this).apply {
            textSize = 16f; setPadding(28, 20, 28, 20)
            setTextColor(0xFFFFFFFF.toInt())
            setOnTouchListener(dragListener)
        }
        view = tv
        wm.addView(tv, lp)
    }

    private val dragListener = View.OnTouchListener { v, e ->
        val lp = v.layoutParams as WindowManager.LayoutParams
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                touchX = e.rawX.toInt(); touchY = e.rawY.toInt()
                startX = lp.x; startY = lp.y
            }
            MotionEvent.ACTION_MOVE -> {
                lp.x = startX + (e.rawX.toInt() - touchX)
                lp.y = startY + (e.rawY.toInt() - touchY)
                wm.updateViewLayout(v, lp)
            }
        }
        true
    }

    private fun render() {
        val v = view ?: return
        val light = BridgeHub.laneStatus(FrameBuilder.LANE_STR)
        val cd = BridgeHub.laneCd(FrameBuilder.LANE_STR)
        v.setBackgroundColor(when (light) {
            FrameBuilder.LIGHT_RED -> 0xFFE74C3C.toInt()
            FrameBuilder.LIGHT_YELLOW -> 0xFFF1C40F.toInt()
            FrameBuilder.LIGHT_GREEN -> 0xFF2ECC71.toInt()
            else -> 0xB0222A30.toInt()
        })
        v.text = if (light != FrameBuilder.LIGHT_OFF && cd > 0) "直行 $cd s" else "直行 --"
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshTask)
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        super.onDestroy()
    }
}
