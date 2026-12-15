package com.hellbuilder.app.modules.notifforward

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hellbuilder.app.Telegram

// Forwards other apps' notifications to the bot.
//
// This needs the "device and app notifications" toggle in system settings, not
// a permission dialog, and on Android 13+ a sideloaded app also needs "Allow
// restricted settings" before that toggle will stay on. Written for Hell
// Builder; pppscn/SmsForwarder (BSD-2-Clause, copyright (c) 2021 pppscn) was the
// reference for the notification listener approach.
class NotifListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn ?: return
        val prefs = getSharedPreferences("hell", MODE_PRIVATE)
        if (!prefs.getBoolean("notif_on", true)) return
        if (n.packageName == packageName) return
        if (n.isOngoing) return
        val notification: Notification = n.notification
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString() ?: ""
        if (title.isEmpty() && text.isEmpty()) return

        // The same notification repeats on every update; do not spam the bot.
        val key = n.packageName + "|" + title + "|" + text
        val now = System.currentTimeMillis()
        if (prefs.getString("notif_last_key", "") == key && now - prefs.getLong("notif_last_ts", 0L) < 60000L) return
        prefs.edit().putString("notif_last_key", key).putLong("notif_last_ts", now).apply()

        if (com.hellbuilder.app.BotCommands.quietNow(this)) {
            prefs.edit().putString("module_error_notifforward", "وقت الهدوء شغال، الإشعار ماتبعتش").apply()
            return
        }
        val token = prefs.getString("bot_token", "") ?: ""
        val chat = prefs.getString("bot_chat", "") ?: ""
        if (token.isEmpty() || chat.isEmpty()) {
            prefs.edit().putString("module_error_notifforward", "مفيش بوت متظبط، افتح تبويب ربط التطبيق").apply()
            return
        }

        val app = try {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(n.packageName, 0)).toString()
        } catch (e: Exception) {
            n.packageName
        }
        // Keep a rolling window so /notif can show what was captured, not only
        // whether forwarding is on. This is how a message the thief sent from
        // WhatsApp or Telegram becomes readable later.
        try {
            val hist = org.json.JSONArray(prefs.getString("notif_last", "[]") ?: "[]")
            val entry = org.json.JSONObject()
            entry.put("app", app)
            entry.put("title", title)
            entry.put("text", text)
            entry.put("ts", now)
            val out = org.json.JSONArray().put(entry)
            for (i in 0 until hist.length()) {
                if (out.length() >= 30) break
                out.put(hist.getJSONObject(i))
            }
            prefs.edit().putString("notif_last", out.toString()).apply()
        } catch (e: Exception) {
        }

        val body = "🔔 " + app + "\n" + (if (title.isNotEmpty()) title + "\n" else "") + text
        Thread {
            try {
                val ok = Telegram(token, chat).sendText(body)
                prefs.edit().putString("module_error_notifforward", if (ok) "" else "تليجرام رفض الإرسال").apply()
            } catch (e: Exception) {
                prefs.edit().putString("module_error_notifforward", "مش قادر أبعت: " + (e.message ?: "")).apply()
            }
        }.start()
    }
}
