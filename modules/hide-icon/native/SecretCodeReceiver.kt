package com.hellbuilder.app.modules.hideicon

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast

// Dialer code *#*#2020#*#* brings the launcher icon back even when the app has
// no icon anywhere. This is the way back the user is told about at setup.
class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "android.provider.Telephony.SECRET_CODE") return
        try {
            val alias = ComponentName(context, context.packageName + ".Launcher")
            context.packageManager.setComponentEnabledSetting(
                alias,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            Toast.makeText(context, "رجعت أيقونة التطبيق", Toast.LENGTH_LONG).show()
            // The dialer code must work when the app is down as well as hidden, so
            // bring tracking back too instead of only restoring the icon.
            val prefs = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
            if (prefs.getBoolean("track_armed", false)) {
                try {
                    val i = Intent()
                    i.setClassName(context.packageName, "com.hellbuilder.app.modules.tracklocation.TrackService")
                    if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
                } catch (e: Exception) {
                }
            }
        } catch (e: Exception) {
        }
    }
}
