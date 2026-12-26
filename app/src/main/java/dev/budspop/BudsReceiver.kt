package dev.budspop

import android.bluetooth.BluetoothDevice
import android.content.*
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.*
import kotlin.concurrent.thread

class BudsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        @Suppress("DEPRECATION")
        val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        if (!runCatching { Buds.isR50i(d) }.getOrDefault(false)) return
        val pending = goAsync()
        val view = show(c.applicationContext) { pending.finish() }
        if (view == null) { pending.finish(); return }
        thread {
            Thread.sleep(1200)
            val b = Buds.battery(d)
            view.post { view.battery = b }
        }
    }

    companion object {
        fun show(c: Context, done: () -> Unit = {}): PopupView? {
            if (!Settings.canDrawOverlays(c)) return null
            val wm = c.getSystemService(WindowManager::class.java)
            val view = PopupView(c)
            val lp = WindowManager.LayoutParams(
                -1, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.BOTTOM; y = 32; windowAnimations = android.R.style.Animation_InputMethod }
            if (runCatching { wm.addView(view, lp) }.isFailure) return null
            val close = { if (view.isAttachedToWindow) wm.removeView(view) }
            view.setOnClickListener { close() }
            Handler(Looper.getMainLooper()).postDelayed({ close(); done() }, 7000)
            return view
        }
    }
}
