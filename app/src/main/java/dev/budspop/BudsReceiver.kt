package dev.budspop

import android.bluetooth.BluetoothDevice
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.*
import android.widget.TextView
import kotlin.concurrent.thread

class BudsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        @Suppress("DEPRECATION")
        val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        if (!runCatching { Buds.isR50i(d) }.getOrDefault(false)) return
        if (!Settings.canDrawOverlays(c)) return
        val pending = goAsync()
        val app = c.applicationContext
        thread {
            Thread.sleep(1500)
            val text = Buds.battery(d).substringBefore("\n")
            Handler(Looper.getMainLooper()).post { popup(app, text) { pending.finish() } }
        }
    }

    private fun popup(c: Context, text: String, done: () -> Unit) {
        val wm = c.getSystemService(WindowManager::class.java)
        val view = TextView(c).apply {
            this.text = "soundcore R50i\n$text"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(48, 48, 48, 48)
            background = GradientDrawable().apply { setColor(0xF0202024.toInt()); cornerRadius = 64f }
        }
        val lp = WindowManager.LayoutParams(
            -1, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM; y = 48 }
        runCatching { wm.addView(view, lp) }
        Handler(Looper.getMainLooper()).postDelayed({ runCatching { wm.removeView(view) }; done() }, 2500)
    }
}
