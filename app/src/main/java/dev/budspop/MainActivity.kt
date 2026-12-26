package dev.budspop

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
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
    private lateinit var out: TextView
    private lateinit var list: LinearLayout

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        out = TextView(this).apply { textSize = 18f }
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(out)
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(list) })

        button("إذن البلوتوث") { requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1) }
        button("إذن النافذة المنبثقة") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        button("تجربة الانبثاق + البطارية") {
            val v = BudsReceiver.show(applicationContext)
            buds { d -> val b = Buds.battery(d); runOnUiThread { v?.battery = b }
                if (b == null) "ما قدرت أقرأ البطارية" else "يسار ${b.left}  يمين ${b.right}" }
        }
        button("وضع الألعاب: تشغيل") { command(1, 0x87, listOf(1)) }
        button("وضع الألعاب: إيقاف") { command(1, 0x87, listOf(0)) }
        // preset id (u16 LE) + 8 bands, byte = dB*10 + 120
        fun eq(name: String, id: Int, vararg db: Int) =
            button("الصوت: $name") { command(2, 0x81, listOf(id, 0) + db.map { it * 10 + 120 }) }
        eq("الأصلي", 0, 0, 0, 0, 0, 0, 0, 0, 0)
        eq("تقوية البيس", 2, 4, 3, 1, 0, 0, 0, 0, 0)
        eq("تقليل البيس", 3, -4, -3, -1, 0, 0, 0, 0, 0)
        button("أزرار اللمس") { touch() }
        button("إرجاع الأزرار للافتراضي") { command(4, 0x82, emptyList()) }
    }

    private fun button(label: String, action: () -> Unit) =
        list.addView(Button(this).apply { text = label; setOnClickListener { action() } })

    private fun buds(work: (BluetoothDevice) -> String) {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            out.text = "امنح إذن البلوتوث أولاً"; return
        }
        val d = getSystemService(BluetoothManager::class.java).adapter?.bondedDevices?.firstOrNull { Buds.isR50i(it) }
        if (d == null) { out.text = "ما لقيت R50i"; return }
        out.text = "لحظة..."
        thread { val r = work(d); runOnUiThread { out.text = r } }
    }

    private fun command(a: Int, b: Int, body: List<Int>) =
        buds { if (Buds.send(it, a, b, body)) "تم الإرسال" else "فشل الاتصال" }

    private fun pick(title: String, items: List<Pair<String, Int>>, chosen: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> chosen(items[i].second) }.show()
    }

    private fun touch() = pick("السماعة", listOf("اليسار" to 0, "اليمين" to 1)) { side ->
        pick("الضغطة", listOf("مرة" to 2, "مرتين" to 0, "ثلاث" to 5, "مطولة" to 1)) { press ->
            val actions = listOf("رفع الصوت" to 0, "خفض الصوت" to 1, "السابق" to 2, "التالي" to 3,
                "المساعد" to 5, "تشغيل/إيقاف" to 6, "وضع الألعاب" to 9)
            // same action in both nibbles (both buds / one bud)
            pick("الوظيفة", actions) { act -> command(4, 0x81, listOf(side, press, act * 0x11)) }
        }
    }
}
