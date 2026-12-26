package com.navhud.bridge

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusView: TextView
    private lateinit var snapshotView: TextView
    private lateinit var diagView: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val refreshTask = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensurePermissions()

        BridgeHub.init(this)
        BridgeHub.bindListener(object : BleBridgeManager.Listener {
            override fun onState(connected: Boolean, msg: String) {
                runOnUiThread { statusView.text = "BLE: $msg" }
            }
        })
        SpeedProvider(this).start()

        buildUi()
    }

    override fun onResume() {
        super.onResume()
        handler.post(refreshTask)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshTask)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        statusView = TextView(this).apply { textSize = 16f; text = "BLE: 初始化中…" }
        root.addView(statusView)

        snapshotView = TextView(this).apply { textSize = 15f; setPadding(0, 16, 0, 16) }
        root.addView(snapshotView)

        diagView = TextView(this).apply { textSize = 13f; setTextColor(0xFF9AA7B0.toInt()) }
        root.addView(diagView)

        // 桥接启停
        val bridgeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bridgeRow.addView(button("启动桥接") { BridgeHub.startBridge() })
        bridgeRow.addView(button("停止桥接") { BridgeHub.stopBridge() })
        root.addView(bridgeRow)

        // 试灯
        val testRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        testRow.addView(button("红") { BridgeHub.testLight(FrameBuilder.LIGHT_RED) })
        testRow.addView(button("黄") { BridgeHub.testLight(FrameBuilder.LIGHT_YELLOW) })
        testRow.addView(button("绿") { BridgeHub.testLight(FrameBuilder.LIGHT_GREEN) })
        testRow.addView(button("灭") { BridgeHub.testLight(FrameBuilder.LIGHT_OFF) })
        root.addView(testRow)

        // 全屏 / 悬浮窗
        val viewRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        viewRow.addView(button("全屏灯态") {
            startActivity(Intent(this@MainActivity, SignalScreenActivity::class.java))
        })
        viewRow.addView(button("悬浮窗") {
            startService(Intent(this@MainActivity, OverlayService::class.java))
        })
        root.addView(viewRow)
    }

    private fun button(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 12 }
    }

    private fun render() {
        val dirs = listOf("左", "直", "右")
        val sb = StringBuilder()
        sb.append("道路: ").append(BridgeHub.guideRoad().ifEmpty { "--" }).append("\n")
        sb.append("车速: ").append(BridgeHub.speedKmh).append(" km/h\n")
        sb.append("引导: ").append(turnName(BridgeHub.guideTurn()))
            .append("  ").append(BridgeHub.guideDist()).append(" m\n")
        repeat(3) { i ->
            sb.append(dirs[i]).append(": ")
                .append(colorName(BridgeHub.laneStatus(i)))
                .append("  ")
                .append(if (BridgeHub.laneCd(i) > 0) "${BridgeHub.laneCd(i)}s" else "--")
                .append("\n")
        }
        snapshotView.text = sb.toString()
        diagView.text = "诊断: ${BridgeHub.diagnostic}"
    }

    private fun colorName(light: Int): String = when (light) {
        FrameBuilder.LIGHT_RED -> "红"
        FrameBuilder.LIGHT_YELLOW -> "黄"
        FrameBuilder.LIGHT_GREEN -> "绿"
        else -> "灭"
    }

    private fun turnName(t: Char): String = when (t) {
        'L' -> "左转"; 'R' -> "右转"; 'U' -> "掉头"; 'S' -> "直行"; else -> "未知"
    }

    private fun ensurePermissions() {
        if (!isListenerEnabled()) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        val needed = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            needed += Manifest.permission.BLUETOOTH_SCAN
            needed += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        val missing = needed.filter {
            checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
    }

    private fun isListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        )
        return flat != null && flat.contains(packageName)
    }
}
