// SPDX-License-Identifier: GPL-3.0-or-later
// Protocol facts from OpenSCQ30 / QuickBuds documentation
package dev.budspop

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import java.util.UUID
import kotlin.concurrent.thread

@SuppressLint("MissingPermission")
object Buds {
    fun isR50i(d: BluetoothDevice) = d.name?.contains("R50i", ignoreCase = true) == true

    // Blocking: call off the main thread
    fun battery(d: BluetoothDevice): String {
        val uuid = d.uuids?.map { it.uuid }
            ?.firstOrNull { it.toString().startsWith("0cf12d31-fac3-4553-bd80-d6832e7") }
            ?: UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        return try {
            d.createRfcommSocketToServiceRecord(uuid).use { s ->
                thread { Thread.sleep(5000); runCatching { s.close() } } // timeout
                s.connect()
                s.outputStream.write(byteArrayOf(0x08, 0xEE.toByte(), 0, 0, 0, 1, 1, 0x0A, 0, 0x02))
                val buf = ArrayList<Int>()
                val chunk = ByteArray(512)
                var result: String? = null
                while (result == null) {
                    val n = s.inputStream.read(chunk)
                    if (n < 0) break
                    for (i in 0 until n) buf.add(chunk[i].toInt() and 0xFF)
                    result = parse(buf)
                }
                result ?: "لا يوجد رد"
            }
        } catch (e: Exception) { "تعذر الاتصال: ${e.message}" }
    }

    private fun parse(b: MutableList<Int>): String? {
        while (b.size >= 10) {
            if (b.subList(0, 5) != listOf(9, 0xFF, 0, 0, 1)) { b.removeAt(0); continue }
            val len = b[7] + (b[8] shl 8)
            if (len < 10 || len > 1024) { b.removeAt(0); continue }
            if (b.size < len) return null
            val f = b.subList(0, len).toList()
            b.subList(0, len).clear()
            if (f.dropLast(1).sum() % 256 != f.last() || f[5] != 1) continue
            val body = f.subList(9, len - 1)
            // 01 01: [host, tws, left, right, ...]  |  01 03: [left, right]
            val start = when (f[6]) { 1 -> 2; 3 -> 0; else -> continue }
            if (body.size < start + 2) continue
            val raw = body.take(16).joinToString(" ") { "%02X".format(it) }
            return "يسار ${pct(body[start])}   يمين ${pct(body[start + 1])}\nraw: $raw"
        }
        return null
    }

    // Assumed scale 0..5; 6..10 treated as out of 10
    private fun pct(v: Int) = when { v <= 5 -> "${v * 20}%"; v <= 10 -> "${v * 10}%"; else -> "?" }
}
