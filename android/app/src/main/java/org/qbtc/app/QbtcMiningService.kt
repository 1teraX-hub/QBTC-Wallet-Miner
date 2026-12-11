package org.qbtc.app

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlin.math.max

class QbtcMiningService : Service() {
    @Volatile private var running = false
    private var worker: Thread? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var totalHashes = 0L
    private var accepted = 0
    private var hashrate = 0.0
    private var nodeUrl = "http://127.0.0.1:8787"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopMining(); stopSelf(); return START_NOT_STICKY }
            ACTION_START -> {
                nodeUrl = intent.getStringExtra(EXTRA_NODE_URL) ?: nodeUrl
                if (!running) startMining()
            }
        }
        return START_STICKY
    }

    private fun startMining() {
        running = true
        createChannel()
        startForeground(NOTIFICATION_ID, notification("Connecting to QBTC node…"))
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "QBTC:NativeMiner").apply {
            setReferenceCounted(false); acquire()
        }
        worker = thread(name = "QBTC-Native-Miner") {
            var nonceStart = 0L
            while (running) {
                try {
                    val t = getJson("$nodeUrl/api/template")
                    val height = t.getLong("height")
                    val prev = t.getString("previous_hash")
                    val timestamp = t.getLong("timestamp")
                    val bits = t.getInt("difficulty_bits")
                    val reward = t.getLong("coinbase_value")
                    nonceStart = 0L
                    var found = false
                    while (running && !found) {
                        val result = NativeMiner.nativeMine(height, prev, timestamp, bits, reward, nonceStart, 100_000)
                        val fields = result.split("|")
                        if (fields.size < 4) throw IllegalStateException("Native miner returned malformed result")
                        val count = fields[2].toLong()
                        val seconds = max(0.000001, fields[3].toDouble())
                        totalHashes += count
                        hashrate = count / seconds
                        if (fields[0] == "NONE") {
                            nonceStart += count
                        } else {
                            val nonce = fields[0].toLong()
                            val body = JSONObject().apply {
                                put("height", height); put("previous_hash", prev)
                                put("timestamp", timestamp); put("nonce", nonce)
                                put("difficulty_bits", bits)
                            }
                            val response = postJson("$nodeUrl/api/submit", body)
                            if (response.optBoolean("accepted")) {
                                accepted++
                                found = true
                                nonceStart = 0L
                            } else {
                                // A stale tip means fetch a fresh template.
                                found = true
                            }
                        }
                        updateNotification("Height $height · ${"%.1f".format(hashrate)} H/s · $accepted blocks")
                        broadcastStatus()
                    }
                } catch (e: Exception) {
                    updateNotification("Node error: ${e.message ?: "connection failed"}")
                    try { Thread.sleep(2500) } catch (_: InterruptedException) {}
                }
            }
        }
    }

    private fun getJson(url: String): JSONObject {
        val c = (URL(url).openConnection() as HttpURLConnection)
        c.connectTimeout = 5000; c.readTimeout = 5000; c.requestMethod = "GET"
        return try { JSONObject(c.inputStream.bufferedReader().use { it.readText() }) } finally { c.disconnect() }
    }

    private fun postJson(url: String, body: JSONObject): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 5000; c.readTimeout = 5000; c.requestMethod = "POST"
        c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
        return try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
            JSONObject(stream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }

    private fun stopMining() {
        running = false
        worker?.interrupt(); worker = null
        wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null
        broadcastStatus()
    }

    private fun broadcastStatus() {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName)
            .putExtra("running", running).putExtra("hashrate", hashrate)
            .putExtra("hashes", totalHashes).putExtra("blocks", accepted))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "QBTC Mining", NotificationManager.IMPORTANCE_LOW))
        }
    }
    private fun notification(message: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentTitle("QBTC Native Miner").setContentText(message)
        .setOngoing(true).build()
    private fun updateNotification(message: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification(message))
    }

    override fun onDestroy() { stopMining(); super.onDestroy() }
    companion object {
        const val ACTION_START = "org.qbtc.app.START"
        const val ACTION_STOP = "org.qbtc.app.STOP"
        const val ACTION_STATUS = "org.qbtc.app.STATUS"
        const val EXTRA_NODE_URL = "node_url"
        const val CHANNEL_ID = "qbtc_mining"
        const val NOTIFICATION_ID = 707
    }
}
