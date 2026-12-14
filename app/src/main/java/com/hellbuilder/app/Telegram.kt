package com.hellbuilder.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

// Thin wrapper over the Telegram Bot API. Every call needs the bot token and
// the chat id the user paired in Hell Builder's connection step.
class Telegram(private val token: String, private val chatId: String) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .build()

    private fun base(): String = "https://api.telegram.org/bot" + token

    fun sendText(text: String): Boolean {
        val body = "chat_id=" + enc(chatId) + "&text=" + enc(text)
        val req = Request.Builder()
            .url(base() + "/sendMessage")
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        return run(req) != null
    }

    // The bot's own menu: the "/" list Telegram shows and the keyboard buttons,
    // both built from the modules this app actually has.
    fun setCommands(commands: List<String>): Boolean {
        val arr = org.json.JSONArray()
        for (c in commands) {
            val o = JSONObject()
            o.put("command", c)
            o.put("description", "/" + c)
            arr.put(o)
        }
        val body = "commands=" + enc(arr.toString()) + "&scope=" + enc("{\"type\":\"all_private_chats\"}")
        val req = Request.Builder()
            .url(base() + "/setMyCommands")
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        return run(req) != null
    }

    fun sendKeyboard(text: String, buttons: List<Pair<String, String>>): Boolean {
        val rows = org.json.JSONArray()
        for (b in buttons) {
            val row = org.json.JSONArray()
            val btn = JSONObject()
            // Telegram sends the button's text as the message, so the text has to
            // be the command itself, otherwise tapping it does nothing.
            btn.put("text", b.first)
            row.put(btn)
            rows.put(row)
        }
        val markup = JSONObject()
        markup.put("keyboard", rows)
        markup.put("resize_keyboard", true)
        val body = "chat_id=" + enc(chatId) + "&text=" + enc(text) + "&reply_markup=" + enc(markup.toString())
        val req = Request.Builder()
            .url(base() + "/sendMessage")
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        return run(req) != null
    }

    fun sendLocation(lat: Double, lon: Double, caption: String): Boolean {
        val body = "chat_id=" + enc(chatId) + "&latitude=" + lat + "&longitude=" + lon + "&text=" + enc(caption)
        val req = Request.Builder()
            .url(base() + "/sendLocation")
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        return run(req) != null
    }

    fun sendFile(kind: String, file: File, caption: String): Boolean {
        val media = "application/octet-stream".toMediaType()
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId)
            .addFormDataPart("caption", caption)
            .addFormDataPart(kind, file.name, file.asRequestBody(media))
            .build()
        val req = Request.Builder().url(base() + "/send" + kind.replaceFirstChar { it.uppercase() }).post(body).build()
        return run(req) != null
    }

    // Returns the pending updates as raw JSON, or null when the long poll fails.
    fun getUpdates(offset: Long): JSONObject? {
        val req = Request.Builder()
            .url(base() + "/getUpdates?timeout=25&offset=" + offset)
            .get()
            .build()
        val text = run(req) ?: return null
        return try {
            JSONObject(text)
        } catch (e: Exception) {
            null
        }
    }

    private fun run(req: Request): String? {
        return try {
            http.newCall(req).execute().use { resp -> if (resp.isSuccessful) resp.body?.string() else null }
        } catch (e: Exception) {
            null
        }
    }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}
