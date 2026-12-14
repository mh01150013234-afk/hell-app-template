package com.hellbuilder.app

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

class MainActivity : Activity() {

    private lateinit var web: WebView
    private var imageCallback: String = "HellCallbackImage"
    private var pendingPhotoUri: Uri? = null

    private val reqPick = 1001
    private val reqCamera = 1002
    private val reqNotifPerm = 1003

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)

        val s: WebSettings = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.allowFileAccess = true
        s.allowContentAccess = true
        s.mediaPlaybackRequiresUserGesture = false
        s.cacheMode = WebSettings.LOAD_DEFAULT
        @Suppress("DEPRECATION")
        s.allowFileAccessFromFileURLs = true
        @Suppress("DEPRECATION")
        s.allowUniversalAccessFromFileURLs = true

        web.webChromeClient = WebChromeClient()
        web.webViewClient = WebViewClient()
        web.setBackgroundColor(0xFF0F1115.toInt())
        web.addJavascriptInterface(Bridge(), "HellNative")

        createNotificationChannel()
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class Bridge {
        @JavascriptInterface
        fun appName(): String = getString(R.string.app_name)

        @JavascriptInterface
        fun platform(): String = "android"

        @JavascriptInterface
        fun pickImage(cb: String) {
            imageCallback = cb
            runOnUiThread { startPick() }
        }

        @JavascriptInterface
        fun takePhoto(cb: String) {
            imageCallback = cb
            runOnUiThread { startCamera() }
        }

        @JavascriptInterface
        fun notify(title: String, body: String) {
            runOnUiThread { showNotification(title, body) }
        }

        @JavascriptInterface
        fun requestNotificationPermission() {
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), reqNotifPerm)
                }
            }
        }

        @JavascriptInterface
        fun share(text: String) {
            runOnUiThread {
                try {
                    val i = Intent(Intent.ACTION_SEND)
                    i.type = "text/plain"
                    i.putExtra(Intent.EXTRA_TEXT, text)
                    startActivity(Intent.createChooser(i, "مشاركة"))
                } catch (e: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun toast(msg: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() }
        }

        @JavascriptInterface
        fun vibrate(ms: Int) {
            try {
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(ms.toLong())
                }
            } catch (e: Exception) {
            }
        }

        @JavascriptInterface
        fun hasTorch(): Boolean {
            return torchId() != null
        }

        @JavascriptInterface
        fun setTorch(on: Boolean): Boolean {
            return try {
                val id = torchId() ?: return false
                val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
                cm.setTorchMode(id, on)
                true
            } catch (e: Exception) {
                false
            }
        }

        @JavascriptInterface
        fun openUrl(url: String) {
            runOnUiThread {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "مش قادر أفتح الرابط", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun torchId(): String? {
        return try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun startPick() {
        try {
            val i = Intent(Intent.ACTION_GET_CONTENT)
            i.type = "image/*"
            i.addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(Intent.createChooser(i, "اختار صورة"), reqPick)
        } catch (e: Exception) {
            deliverImage(null)
        }
    }

    private fun startCamera() {
        try {
            val dir = File(cacheDir, "photos")
            if (!dir.exists()) dir.mkdirs()
            val f = File(dir, "photo_" + System.currentTimeMillis() + ".jpg")
            val uri = FileProvider.getUriForFile(this, packageName + ".fileprovider", f)
            pendingPhotoUri = uri
            val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            i.putExtra(MediaStore.EXTRA_OUTPUT, uri)
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            startActivityForResult(i, reqCamera)
        } catch (e: Exception) {
            deliverImage(null)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqPick && requestCode != reqCamera) return
        if (resultCode != RESULT_OK) {
            deliverImage(null)
            return
        }
        val uri: Uri? = if (requestCode == reqCamera) pendingPhotoUri else data?.data
        deliverImage(uri)
    }

    private fun deliverImage(uri: Uri?) {
        var b64 = ""
        if (uri != null) {
            try {
                var bmp: Bitmap? = null
                val input = contentResolver.openInputStream(uri)
                if (input != null) {
                    bmp = BitmapFactory.decodeStream(input)
                    input.close()
                }
                if (bmp != null) {
                    val maxSide = 1000
                    val longest = Math.max(bmp.width, bmp.height)
                    if (longest > maxSide) {
                        val scale = maxSide.toFloat() / longest.toFloat()
                        val w = Math.max(1, (bmp.width * scale).toInt())
                        val h = Math.max(1, (bmp.height * scale).toInt())
                        bmp = Bitmap.createScaledBitmap(bmp, w, h, true)
                    }
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
                    b64 = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }
            } catch (e: Exception) {
                b64 = ""
            }
        }
        val payload = if (b64.isEmpty()) "null" else "'" + b64 + "'"
        val js = "if(window.HellCallbacks&&window.HellCallbacks['" + imageCallback + "']){window.HellCallbacks['" + imageCallback + "'](" + payload + ")}"
        web.evaluateJavascript(js, null)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val ch = NotificationChannel("hell", "إشعارات التطبيق", NotificationManager.IMPORTANCE_DEFAULT)
                nm.createNotificationChannel(ch)
            } catch (e: Exception) {
            }
        }
    }

    private fun showNotification(title: String, body: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val intent = Intent(this, MainActivity::class.java)
            val flags = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
            val pi = PendingIntent.getActivity(this, 0, intent, flags)
            val n = NotificationCompat.Builder(this, "hell")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify((System.currentTimeMillis() % 100000).toInt(), n)
        } catch (e: Exception) {
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (this::web.isInitialized && web.canGoBack()) {
            web.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
