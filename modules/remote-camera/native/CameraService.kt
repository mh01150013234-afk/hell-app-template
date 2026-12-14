package com.hellbuilder.app.modules.remotecamera

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.hellbuilder.app.CameraStill
import com.hellbuilder.app.MainActivity
import com.hellbuilder.app.R
import com.hellbuilder.app.Telegram
import org.json.JSONObject

// Camera module.
//
// Android 11+ refuses to let an app create a camera foreground service while it
// is in the background, so the service is started from the app's own screen
// ("جهّز الكاميرا") and then stays alive with its own notification. A /photo from
// the bot only asks that already-running service to take the picture.
class CameraService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: "prepare"
        if (action == "stop") {
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == "capture") {
            Thread { captureAndSend() }.start()
            return START_STICKY
        }
        // prepare: become a foreground service while the app is on screen
        createChannel()
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ServiceCompat.startForeground(this, 52, notification("اضغط لفتح التطبيق"), ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
            } else {
                startForeground(52, notification("اضغط لفتح التطبيق"))
            }
            prefs().edit().putBoolean("cam_ready", true).putString("module_error_remotecamera", "").apply()
            handler.removeCallbacks(beatTick)
            handler.post(beatTick)
        } catch (e: Exception) {
            prefs().edit().putBoolean("cam_ready", false)
                .putString("module_error_remotecamera", "مش قادر أجهّز الكاميرا: " + (e.message ?: "")).apply()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(beatTick)
        prefs().edit().putBoolean("cam_ready", false).apply()
        super.onDestroy()
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    // Says "this service is alive" so the watchdog can tell a prepared service
    // from one the phone's battery manager killed.
    private val beatTick = object : Runnable {
        override fun run() {
            prefs().edit().putLong("cam_beat", System.currentTimeMillis()).apply()
            handler.postDelayed(this, 3 * 60 * 1000L)
        }
    }

    private fun prefs() = getSharedPreferences("hell", MODE_PRIVATE)

    private fun captureAndSend() {
        val prefs = prefs()
        val token = prefs.getString("bot_token", "") ?: ""
        val chat = prefs.getString("bot_chat", "") ?: ""
        val t = Telegram(token, chat)
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            t.sendText("مفيش صلاحية الكاميرا.")
            return
        }
        val manager = getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
        val id = manager.cameraIdList.firstOrNull { c ->
            manager.getCameraCharacteristics(c).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
        } ?: manager.cameraIdList.firstOrNull()
        val bytes = if (id == null) null else CameraStill.capture(this, manager, id)
        if (bytes == null) {
            prefs.edit().putString("module_error_remotecamera", "الكاميرا مش فتحت").apply()
            t.sendText("مش قادر أفتح الكاميرا. اتأكد إن التطبيق مسموح له بالكاميرا وإن الكاميرا مش مفتوحة في تطبيق تاني.")
            return
        }
        val f = java.io.File(cacheDir, "cam_" + System.currentTimeMillis() + ".jpg")
        var sent = false
        try {
            f.writeBytes(bytes)
            sent = t.sendFile("photo", f, "صورة من الكاميرا")
        } finally {
            f.delete()
        }
        prefs.edit()
            .putString("module_config_last_cam", "{\"ts\":" + System.currentTimeMillis() + ",\"bytes\":" + bytes.size + ",\"sent\":" + sent + "}")
            .putString("module_error_remotecamera", if (sent) "" else "الصورة اتاخدت بس مفيش بوت يبعتها")
            .apply()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel("hell_b", "التطبيق", NotificationManager.IMPORTANCE_MIN)
            ch.setSound(null, null)
            ch.enableVibration(false)
            ch.setShowBadge(false)
            ch.setDescription(null)
            if (Build.VERSION.SDK_INT >= 29) ch.setLockscreenVisibility(Notification.VISIBILITY_SECRET)
            nm.createNotificationChannel(ch)
        }
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, "hell_b")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentIntent(open)
            .build()
    }
}
