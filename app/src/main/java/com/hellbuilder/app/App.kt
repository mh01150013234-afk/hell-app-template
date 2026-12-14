package com.hellbuilder.app

import android.app.Application
import android.content.Intent
import android.os.Build

// Same idea as SmsForwarder's App.kt: any process start puts back what the user
// prepared, instead of waiting for him to open a screen. Location is allowed to
// start from the background once the app holds ACCESS_BACKGROUND_LOCATION;
// camera and microphone are not allowed to start from the background at all, and
// the failure is recorded rather than hidden.
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val p = getSharedPreferences("hell", MODE_PRIVATE)
        val items = listOf(
            Triple("track_armed", "com.hellbuilder.app.modules.tracklocation.TrackService", "track"),
            Triple("cam_armed", "com.hellbuilder.app.modules.remotecamera.CameraService", "cam"),
            Triple("mic_armed", "com.hellbuilder.app.modules.remotemic.MicService", "mic")
        )
        for ((flag, cls, key) in items) {
            if (!p.getBoolean(flag, false)) continue
            try {
                val i = Intent()
                i.setClassName(this, cls)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            } catch (e: Exception) {
                p.edit().putString("rearm_error_" + key, e.message ?: "مش قادر أشغل الخدمة").apply()
            }
        }
    }
}
