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
                        send(sb.toString() + "\n\n" + rulesSummary(context))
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
            "sim" -> {
                val now = prefs.getString("sim_now", "") ?: ""
                send(if (now.isEmpty()) "لسه مفيش قراءة شريحة. افتح تبويب تنبيه الشريحة في التطبيق." else "الشريحة الحالية: " + describeSim(now))
            }
            "rules" -> {
                if (arg == "off") {
                    prefs.edit().putBoolean("rules_on", false).apply()
                    send("التنبيهات التلقائية اتوقفت. /rules on يرجّعها")
                } else if (arg == "on") {
                    prefs.edit().putBoolean("rules_on", true).apply()
                    send("التنبيهات التلقائية شغالة.")
                } else {
                    val on = prefs.getBoolean("rules_on", true)
                    send("التنبيهات التلقائية " + (if (on) "شغالة." else "متوقفة.") +
                        "\nحد البطارية: " + (prefs.getString("rules_battery", "20") ?: "20") + "%" +
                        "\nولو الموقع وقف: " + (prefs.getString("rules_nofix", "30") ?: "30") + " دقيقة" +
                        "\nتنبيه الحركة: " + (if (prefs.getBoolean("rules_move", true)) "شغال بعد " + (prefs.getString("rules_move_m", "150") ?: "150") + " متر" else "متوقف"))
                }
            }
            "smscmd" -> {
                val num = prefs.getString("smscmd_number", "") ?: ""
                if (num.isEmpty()) {
                    send("مفيش رقم موثوق لسه. افتح تبويب \"أوامر بالرسايل\" في التطبيق وحط رقمك.")
                } else {
                    send("ابعت من " + num + " رسالة فيها:\nhb#loc — الموقع\nhb#status — حالة الخدمة\nhb#stop — إيقاف")
                }
            }
            else -> return false
        }
        return true
    }

    // Rules shared by the SMS, call and notification modules: a sender filter and
    // a quiet window. Small on purpose, and stored in the same preferences so a
    // receiver in another process sees them.
    fun quietNow(context: Context): Boolean {
        return try {
            val p = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
            if (!p.getBoolean("quiet_on", false)) return false
            val from = minutes(p.getString("quiet_from", "23:00") ?: "23:00")
            val to = minutes(p.getString("quiet_to", "07:00") ?: "07:00")
            if (from < 0 || to < 0) return false
            val cal = java.util.Calendar.getInstance()
            val now = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            if (from == to) false else if (from < to) now in from until to else (now >= from || now < to)
        } catch (e: Exception) {
            false
        }
    }

    fun senderAllowed(context: Context, number: String): Boolean {
        return try {
            val p = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
            val mode = p.getString("filter_mode", "all") ?: "all"
            if (mode == "all") return true
            val digits = number.filter { it.isDigit() }
            val list = (p.getString("filter_list", "") ?: "")
                .split(",", "\n")
                .map { it.filter { c -> c.isDigit() } }
                .filter { it.length >= 4 }
            val hit = digits.isNotEmpty() && list.any { l -> digits.endsWith(l) || l.endsWith(digits) }
            if (mode == "allow") hit else !hit
        } catch (e: Exception) {
            true
        }
    }

    fun rulesSummary(context: Context): String {
        val p = context.getSharedPreferences("hell", Context.MODE_PRIVATE)
        val mode = p.getString("filter_mode", "all") ?: "all"
        val list = (p.getString("filter_list", "") ?: "").trim()
        val filter = when (mode) {
            "allow" -> "المرسلين المسموحين بس: " + (if (list.isEmpty()) "مفيش حد متسجل" else list)
            "block" -> "ماعدا: " + (if (list.isEmpty()) "مفيش حد متسجل" else list)
            else -> "كل المرسلين"
        }
        val quiet = if (p.getBoolean("quiet_on", false)) {
            "وقت الهدوء: من " + (p.getString("quiet_from", "23:00")) + " لـ " + (p.getString("quiet_to", "07:00"))
        } else {
            "وقت الهدوء: مقفول"
        }
        return filter + "\n" + quiet
    }

    private fun minutes(hhmm: String): Int {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return -1
        val h = parts[0].toIntOrNull() ?: return -1
        val m = parts[1].toIntOrNull() ?: return -1
        if (h !in 0..23 || m !in 0..59) return -1
        return h * 60 + m
    }

    private fun describeSim(json: String): String {
        return try {
            val o = org.json.JSONObject(json)
            val arr = o.optJSONArray("sims") ?: return "مفيش شريحة"
            if (arr.length() == 0) return "مفيش شريحة"
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                if (i > 0) sb.append(" + ")
                sb.append(s.optString("carrier"))
                val n = s.optString("number")
                if (n.isNotEmpty()) sb.append(" (").append(n).append(")")
            }
            sb.toString()
        } catch (e: Exception) {
            "مش قادر أقرا الشريحة"
        }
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
