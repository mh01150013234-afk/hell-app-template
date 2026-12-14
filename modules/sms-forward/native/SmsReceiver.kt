package com.hellbuilder.app.modules.smsforward

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.hellbuilder.app.Telegram
import org.json.JSONArray
import org.json.JSONObject

// Forwards every incoming SMS to the bot and keeps the last 20 so /sms can list
// them. Written for Hell Builder; pppscn/SmsForwarder (BSD-2-Clause, copyright
// (c) 2021 pppscn) was the reference for reading the SMS_RECEIVED broadcast.
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = try {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        } catch (e: Exception) {
            null
        } ?: return
        if (parts.isEmpty()) return

        val prefs = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
        val from = parts[0].originatingAddress ?: "رقم غير معروف"
        val body = parts.joinToString("") { it.messageBody ?: "" }
        val now = System.currentTimeMillis()

        // History, newest first, capped at 20.
        val out = JSONArray().put(JSONObject().put("from", from).put("body", body).put("ts", now))
        val old = try {
            JSONArray(prefs.getString("sms_last", "[]"))
        } catch (e: Exception) {
            JSONArray()
        }
        for (i in 0 until old.length()) {
            if (out.length() >= 20) break
            out.put(old.getJSONObject(i))
        }
        prefs.edit().putString("sms_last", out.toString()).apply()

        if (!prefs.getBoolean("sms_on", true)) return
        val token = prefs.getString("bot_token", "") ?: ""
        val chat = prefs.getString("bot_chat", "") ?: ""
        if (token.isEmpty() || chat.isEmpty()) return

        val text = "📩 رسالة من " + from + "\n" + body
        val pending = goAsync()
        Thread {
            try {
                Telegram(token, chat).sendText(text)
            } catch (e: Exception) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}
