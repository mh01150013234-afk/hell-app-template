package com.hellbuilder.app.modules.tracklocation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

// Puts back everything the user prepared, after a reboot.
//
// A location service can be started from here because the app declares
// ACCESS_BACKGROUND_LOCATION. A camera or microphone service cannot: Android
// refuses to create those from the background at all, including from a
// BOOT_COMPLETED receiver, so those two are attempted and the failure is
// recorded instead of pretending it worked. They come back the moment the app
// is next visible, and the watchdog reports the gap.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.USER_PRESENT" &&
            action != "android.intent.action.PACKAGE_RESTARTED" &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.LOCKED_BOOT_COMPLETED"
        ) return
        val prefs = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
        val items = listOf(
            Triple("track_armed", "com.hellbuilder.app.modules.tracklocation.TrackService", "track"),
            Triple("cam_armed", "com.hellbuilder.app.modules.remotecamera.CameraService", "cam"),
            Triple("mic_armed", "com.hellbuilder.app.modules.remotemic.MicService", "mic")
        )
        for ((flag, cls, key) in items) {
            if (!prefs.getBoolean(flag, false)) continue
            try {
                val svc = Intent().setClassName(context.packageName, cls)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc) else context.startService(svc)
                prefs.edit().putString("rearm_error_" + key, "").apply()
            } catch (e: Exception) {
                prefs.edit().putString("rearm_error_" + key, "بعد إعادة التشغيل: " + (e.message ?: "")).apply()
            }
        }
    }
}
