// SPDX-License-Identifier: GPL-3.0-or-later
// Protocol facts from OpenSCQ30 / QuickBuds documentation
package dev.budspop

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.util.UUID
import kotlin.concurrent.thread

data class Battery(val left: String, val right: String)

@SuppressLint("MissingPermission")
object Buds {
    fun isR50i(d: BluetoothDevice) = d.name?.contains("R50i", ignoreCase = true) == true

    private fun <T> session(d: BluetoothDevice, block: (BluetoothSocket) -> T): T? {
        val uuid = d.uuids?.map { it.uuid }
            ?.firstOrNull { it.toString().startsWith("0cf12d31-fac3-4553-bd80-d6832e7") }
            ?: UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        return runCatching {
            d.createRfcommSocketToServiceRecord(uuid).use { s ->
                thread { Thread.sleep(5000); runCatching { s.close() } } // timeout
                s.connect()
                block(s)
            }
        }.getOrNull()
    }

    private fun frame(a: Int, b: Int, body: List<Int>): ByteArray {
        val len = 10 + body.size
        val f = listOf(8, 0xEE, 0, 0, 0, a, b, len and 0xFF, len shr 8) + body
        return (f + (f.sum() and 0xFF)).map { it.toByte() }.toByteArray()
    }

    // All calls block: run off the main thread
    @Synchronized
    fun send(d: BluetoothDevice, a: Int, b: Int, body: List<Int>): Boolean =
        session(d) { it.outputStream.write(frame(a, b, body)); Thread.sleep(400); true } == true

    @Synchronized
    fun battery(d: BluetoothDevice): Battery? = session(d) { s ->
        s.outputStream.write(frame(1, 1, emptyList()))
        val buf = ArrayList<Int>()
        val chunk = ByteArray(512)
        var result: Battery? = null
        while (result == null) {
            val n = s.inputStream.read(chunk)
            if (n < 0) break
            for (i in 0 until n) buf.add(chunk[i].toInt() and 0xFF)
            result = parse(buf)
        }
        result
    }

    private fun parse(b: MutableList<Int>): Battery? {
        while (b.size >= 10) {
            if (b.subList(0, 5) != listOf(9, 0xFF, 0, 0, 1)) { b.removeAt(0); continue }
            val len = b[7] + (b[8] shl 8)
            if (len < 10 || len > 1024) { b.removeAt(0); continue }
            if (b.size < len) return null
            val f = b.subList(0, len).toList()
            b.subList(0, len).clear()
            if (f.dropLast(1).sum() % 256 != f.last() || f[5] != 1 || f[6] != 1) continue
            val body = f.subList(9, len - 1) // host, tws, left, right, leftCharging, rightCharging
            if (body.size < 6) continue
            return Battery(pct(body[2], body[4]), pct(body[3], body[5]))
        }
        return null
    }

    // Assumed scale 0..5; 6..10 treated as out of 10
    private fun pct(v: Int, charging: Int): String {
        val p = when { v <= 5 -> "${v * 20}%"; v <= 10 -> "${v * 10}%"; else -> "?" }
        return if (charging == 1) "⚡$p" else p
    }
}
