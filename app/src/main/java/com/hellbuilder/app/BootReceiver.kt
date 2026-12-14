package com.hellbuilder.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

// Puts the tracking service back after a reboot, if the user had it running.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("tracking_wanted", false)) return
        try {
            val svc = Intent(context, HellTrackService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc) else context.startService(svc)
        } catch (e: Exception) {
        }
    }
}
