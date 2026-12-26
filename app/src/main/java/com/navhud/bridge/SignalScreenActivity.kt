package com.navhud.bridge

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** 全屏灯态页: 左/直/右三方向大圆点 + 倒计时 */
class SignalScreenActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val dots = arrayOfNulls<TextView>(3)
    private val cds = arrayOfNulls<TextView>(3)
    private val dirLabels = listOf("左转", "直行", "右转")

    private val refreshTask = object : Runnable {
        override fun run() { render(); handler.postDelayed(this, 500) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF101820.toInt())
            setPadding(32, 48, 32, 48)
        }
        setContentView(root)

        val title = TextView(this).apply {
            text = "导航灯态"; textSize = 20f; setTextColor(0xFFEAF2F5.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(title)

        repeat(3) { i ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 36, 0, 0)
            }
            val dir = TextView(this).apply {
                text = dirLabels[i]; textSize = 22f; setTextColor(0xFFC7D2D8.toInt())
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val dot = TextView(this).apply {
                text = "  "; textSize = 40f; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(96, 96)
            }
            val cd = TextView(this).apply {
                text = "--"; textSize = 32f; setTextColor(0xFFEAF2F5.toInt())
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                gravity = Gravity.END
            }
            dots[i] = dot; cds[i] = cd
            row.addView(dir); row.addView(dot); row.addView(cd)
            root.addView(row)
        }
    }

    override fun onResume() {
        super.onResume(); handler.post(refreshTask)
    }

    override fun onPause() {
        super.onPause(); handler.removeCallbacks(refreshTask)
    }

    private fun render() {
        repeat(3) { i ->
            val light = BridgeHub.laneStatus(i)
            dots[i]?.setBackgroundColor(color(light))
            cds[i]?.text = if (light != FrameBuilder.LIGHT_OFF && BridgeHub.laneCd(i) > 0)
                "${BridgeHub.laneCd(i)} s" else "--"
        }
    }

    private fun color(light: Int): Int = when (light) {
        FrameBuilder.LIGHT_RED -> 0xFFE74C3C.toInt()
        FrameBuilder.LIGHT_YELLOW -> 0xFFF1C40F.toInt()
        FrameBuilder.LIGHT_GREEN -> 0xFF2ECC71.toInt()
        else -> 0xFF333C44.toInt()
    }
}
