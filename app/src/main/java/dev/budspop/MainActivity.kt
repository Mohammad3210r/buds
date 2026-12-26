package dev.budspop

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import kotlin.concurrent.thread

@SuppressLint("MissingPermission", "SetTextI18n")
class MainActivity : Activity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val out = TextView(this).apply { textSize = 18f; setTextIsSelectable(true) }
        fun button(label: String, action: () -> Unit) =
            Button(this).apply { text = label; setOnClickListener { action() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(48, 48, 48, 48)
            addView(button("1. إذن البلوتوث") { requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1) })
            addView(button("2. إذن النافذة المنبثقة") {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            })
            addView(button("3. قراءة البطارية") { read(out) })
            addView(out)
        })
    }

    private fun read(out: TextView) {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            out.text = "امنح إذن البلوتوث أولاً"; return
        }
        val d = getSystemService(BluetoothManager::class.java).adapter?.bondedDevices?.firstOrNull { Buds.isR50i(it) }
        if (d == null) { out.text = "ما لقيت R50i في الأجهزة المقترنة"; return }
        out.text = "جاري القراءة..."
        thread { val r = Buds.battery(d); runOnUiThread { out.text = r } }
    }
}
