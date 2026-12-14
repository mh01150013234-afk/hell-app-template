package com.hellbuilder.app

import android.content.Context
import android.os.BatteryManager
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray

// Bot commands for the modules that have no service of their own: SMS, calls and
// notifications. Their receivers write what they saw into the shared
// preferences, and this answers from there. The poller lives in the tracking
// service, so this is the one place that knows how to reply for those modules.
//
// The SMS and call reading follows pppscn/SmsForwarder as a reference (BSD-2-Clause,
// copyright (c) 2021 pppscn); the code here is written for Hell Builder.
object BotCommands {

    fun handle(context: Context, cmd: String, parts: List<String>, send: (String) -> Unit): Boolean {
        val prefs = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
        val arg = parts.getOrNull(1)?.lowercase() ?: ""
        when (cmd) {
            "sms" -> {
                if (arg == "off") {
                    prefs.edit().putBoolean("sms_on", false).apply()
                    send("التحويل اتوقف. ترجّعه بـ /sms on")
                } else if (arg == "on") {
                    prefs.edit().putBoolean("sms_on", true).apply()
                    send("التحويل شغال. كل رسالة هتوصلك هنا.")
                } else {
                    val arr = json(prefs.getString("sms_last", "[]"))
                    if (arr.length() == 0) {
                        send("مفيش رسايل متسجلة لسه. اتأكد إن صلاحية الرسايل مفتوحة من تبويب \"تحويل الرسايل\".")
                    } else {
                        val sb = StringBuilder("آخر الرسايل:")
                        for (i in 0 until minOf(arr.length(), 5)) {
                            val o = arr.optJSONObject(i) ?: continue
                            sb.append("\n\n📩 ").append(o.optString("from")).append("\n").append(o.optString("body"))
                        }
                        send(sb.toString())
                    }
                }
            }
            "calls" -> {
                if (arg == "off") {
                    prefs.edit().putBoolean("call_on", false).apply()
                    send("تنبيه المكالمات اتوقف. ترجّعه بـ /calls on")
                } else if (arg == "on") {
                    prefs.edit().putBoolean("call_on", true).apply()
                    send("تنبيه المكالمات شغال.")
                } else {
                    val arr = json(prefs.getString("call_last", "[]"))
                    if (arr.length() == 0) {
                        send("مفيش مكالمات متسجلة لسه.")
                    } else {
                        val sb = StringBuilder("آخر المكالمات:")
                        for (i in 0 until minOf(arr.length(), 8)) {
                            val o = arr.optJSONObject(i) ?: continue
                            sb.append("\n\n📞 ").append(o.optString("who")).append(" — ").append(o.optString("type"))
                        }
                        send(sb.toString())
                    }
                }
            }
            "notif" -> {
                if (arg == "off") {
                    prefs.edit().putBoolean("notif_on", false).apply()
                    send("تحويل إشعارات التطبيقات اتوقف. ترجّعه بـ /notif on")
                } else if (arg == "on") {
                    prefs.edit().putBoolean("notif_on", true).apply()
                    send("تحويل إشعارات التطبيقات شغال.")
                } else if (notifAccess(context)) {
                    val on = prefs.getBoolean("notif_on", true)
                    send(if (on) "تحويل الإشعارات شغال. /notif off يوقفه." else "الوصول للإشعارات مفتوح بس التحويل متوقف. /notif on يرجعه.")
                } else {
                    send("تحويل الإشعارات مش متفعّل: افتح التطبيق ← تبويب \"إشعارات التطبيقات\" ودوس تفعيل، وبعدها اسمح بالإعدادات المقيدة لو أندرويد طلبها.")
                }
            }
            else -> return false
        }
        return true
    }

    fun notifAccess(context: Context): Boolean {
        return try {
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        } catch (e: Exception) {
            false
        }
    }

    fun battery(context: Context): String {
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            "البطارية: " + level + "%" + (if (charging) " وبتتشحن" else "")
        } catch (e: Exception) {
            "مش قادر أقرا البطارية"
        }
    }

    private fun json(s: String?): JSONArray {
        return try {
            JSONArray(s ?: "[]")
        } catch (e: Exception) {
            JSONArray()
        }
    }
}
