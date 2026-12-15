package com.hellbuilder.app.modules.smscommand

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SmsManager

// Answers a command that arrives by SMS when the phone has no data connection.
// Only a number the user stored in the app is accepted, and every reply is a
// plain SMS back to that number.
class SmsCommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = try {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        } catch (e: Exception) {
            null
        } ?: return
        if (parts.isEmpty()) return
        val from = parts[0].originatingAddress ?: return
        val body = parts.joinToString("") { it.messageBody ?: "" }.trim()
        val prefs = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("smscmd_on", true)) return
        val trusted = (prefs.getString("smscmd_number", "") ?: "").filter { it.isDigit() }
        val fromDigits = from.filter { it.isDigit() }
        if (trusted.length < 6 || !(fromDigits.endsWith(trusted) || trusted.endsWith(fromDigits))) return
        val lower = body.lowercase()
        if (!lower.startsWith("hb#")) return
        val cmd = lower.removePrefix("hb#").trim()
        // The same dispatcher the chat uses, with a short reply: one SMS, trimmed to
        // 300 characters, so the two paths cannot drift apart.
        val words = cmd.split(" ").filter { it.isNotEmpty() }
        val word = if (words.isEmpty()) cmd else words[0]
        val reply = com.hellbuilder.app.BotCommands.smsReply(context, word, words)
        try {
            val sms = if (android.os.Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            sms.sendTextMessage(from, null, reply, null, null)
            prefs.edit().putString("module_error_smscommand", "").apply()
        } catch (e: Exception) {
            prefs.edit().putString("module_error_smscommand", "مش قادر أرد برسالة: " + (e.message ?: "")).apply()
        }
    }
}
