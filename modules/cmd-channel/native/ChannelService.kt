package com.hellbuilder.app.modules.cmdchannel

import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.hellbuilder.app.Notif
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

// A second command channel that does not go through Telegram: it subscribes to an
// ntfy topic over a WebSocket and writes whatever arrives into a queue file the
// tracking service reads. It exists so a command can still arrive when the bot
// token is wrong, the bot is blocked, or Telegram is unreachable.
//
// Declared with foregroundServiceType="specialUse", never dataSync: Android 15
// caps dataSync services at six hours in twenty-four and then calls onTimeout.
class ChannelService : Service() {

    private var socket: WebSocket? = null
    private var stopped = true
    private var attempt = 0
    private val backoff = longArrayOf(2000L, 5000L, 10000L, 30000L, 60000L, 120000L)

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    private fun prefs() = getSharedPreferences("hell", MODE_PRIVATE)

    private fun topic(): String = (prefs().getString("chan_topic", "") ?: "").trim().trim('/')

    private fun server(): String = (prefs().getString("chan_server", "https://ntfy.sh") ?: "https://ntfy.sh").trim().trimEnd('/')

    private fun queueFile(): File = File(filesDir, "chan_cmd")

    private fun typeMask(): Int {
        if (Build.VERSION.SDK_INT < 34) return 0
        return android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: "start"
        if (action == "stop") {
            stopped = true
            try {
                socket?.close(1000, "stop")
            } catch (e: Exception) {
            }
            stopSelf()
            return START_NOT_STICKY
        }
        Notif.ensure(this)
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                androidx.core.app.ServiceCompat.startForeground(this, Notif.ID, Notif.build(this), typeMask())
            } else {
                startForeground(Notif.ID, Notif.build(this))
            }
            prefs().edit().putString("module_error_cmdchannel", "").apply()
        } catch (e: Exception) {
            prefs().edit().putString("module_error_cmdchannel", "مش قادر أشغّل قناة الأوامر: " + (e.message ?: "")).apply()
            stopSelf()
            return START_NOT_STICKY
        }
        if (topic().isEmpty()) {
            prefs().edit().putString("module_error_cmdchannel", "مفيش موضوع (topic) متسجل").apply()
            return START_STICKY
        }
        stopped = false
        connect()
        return START_STICKY
    }

    private fun connect() {
        if (stopped) return
        val url = server().replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/" + topic() + "/ws"
        try {
            socket?.cancel()
        } catch (e: Exception) {
        }
        val req = Request.Builder().url(url).build()
        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                attempt = 0
                prefs().edit().putBoolean("chan_online", true).putString("module_error_cmdchannel", "").apply()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val o = JSONObject(text)
                    if (o.optString("event") != "message") return
                    val msg = o.optString("message", "").trim()
                    if (msg.isEmpty()) return
                    if (!(msg.startsWith("/") || msg.startsWith("hb#"))) return
                    queueFile().appendText(msg + "\n")
                } catch (e: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                prefs().edit().putBoolean("chan_online", false)
                    .putString("module_error_cmdchannel", "انقطعت القناة: " + (t.message ?: "")).apply()
                retry()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                prefs().edit().putBoolean("chan_online", false).apply()
                retry()
            }
        })
    }

    private fun retry() {
        if (stopped) return
        val wait = backoff[attempt.coerceAtMost(backoff.size - 1)]
        attempt++
        Thread {
            try {
                Thread.sleep(wait)
            } catch (e: Exception) {
            }
            connect()
        }.start()
    }

    override fun onDestroy() {
        stopped = true
        try {
            socket?.close(1000, "destroy")
        } catch (e: Exception) {
        }
        prefs().edit().putBoolean("chan_online", false).apply()
        try {
            stopForeground(STOP_FOREGROUND_DETACH)
        } catch (e: Exception) {
        }
        Notif.cancelIfIdle(this)
        super.onDestroy()
    }
}
