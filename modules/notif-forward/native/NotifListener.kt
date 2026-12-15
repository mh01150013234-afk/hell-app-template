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
        val isSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

        val extras = notification.extras
        val conversation = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString() ?: ""
        val title = (if (conversation.isNotEmpty()) conversation else extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "")
        // The short line in EXTRA_TEXT is what the status bar shows, and on WhatsApp it
        // is cut ("محمد: خلاص أنا مش…"). Every longer source is collected and the
        // longest one wins, because a missing half of a sentence changes the meaning.
        val candidates = ArrayList<String>()
        candidates.add(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "")
        candidates.add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: "")
        // EXTRA_TEXT_LINES is the InboxStyle body: one entry per line, and on several
        // apps it is the only place the full lines exist.
        try {
            val arr = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (arr != null && arr.isNotEmpty()) {
                candidates.add(arr.map { it.toString() }.filter { it.isNotEmpty() }.joinToString("\n"))
            }
        } catch (e: Exception) {
        }
        // WhatsApp and Telegram put the conversation lines in EXTRA_MESSAGES; read all
        // of them (a group summary can carry a dozen), not just the last few.
        try {
            val msgs = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            if (msgs != null && msgs.isNotEmpty()) {
                val lines = ArrayList<String>()
                for (i in 0 until msgs.size) {
                    val b = msgs[i] as? android.os.Bundle ?: continue
                    var who = b.getCharSequence("sender")?.toString() ?: ""
                    if (who.isEmpty()) {
                        try {
                            val person = b.getParcelable("sender_person") as? android.app.Person
                            who = person?.name?.toString() ?: ""
                        } catch (e: Exception) {
                        }
                    }
                    val what = b.getCharSequence("text")?.toString() ?: ""
                    if (what.isEmpty()) continue
                    lines.add(if (who.isNotEmpty()) who + ": " + what else what)
                }
                if (lines.isNotEmpty()) candidates.add(lines.joinToString("\n"))
            }
        } catch (e: Exception) {
        }
        val sub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: ""
        var text = candidates.filter { it.isNotEmpty() }.maxByOrNull { it.length } ?: ""
        if (sub.isNotEmpty() && !text.contains(sub)) {
            text = if (text.isEmpty()) sub else text + "\n" + sub
        }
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
        if (isSummary) return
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
