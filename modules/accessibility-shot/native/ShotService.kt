package com.hellbuilder.app.modules.accessibilityshot

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// Screenshot through an accessibility service, used only when Shizuku is not
// available. The service config sets canTakeScreenshot and explicitly NOT
// canRetrieveWindowContent, so this service cannot read what is on the screen or in
// any text field: its single action is takeScreenshot() when the owner asks for one.
class ShotService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    // Deliberately empty: the service never inspects events, it only waits to be
    // asked for a screenshot.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
    }

    companion object {
        @Volatile
        private var instance: ShotService? = null

        fun enabled(): Boolean = instance != null

        // null on success, or the reason it failed.
        fun shot(context: Context, out: File): String? {
            val svc = instance ?: return "خدمة لقطة الشاشة مش مفعّلة. افتح تاب «لقطة الشاشة» وفعّلها من إعدادات إمكانية الوصول."
            if (Build.VERSION.SDK_INT < 30) return "لقطة الشاشة من الخدمة دي محتاجة أندرويد ١١ أو أحدث."
            val latch = CountDownLatch(1)
            var error: String? = null
            try {
                svc.takeScreenshot(Display.DEFAULT_DISPLAY, svc.mainExecutor, object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        try {
                            val bitmap = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                            if (bitmap == null) {
                                error = "الصورة رجعت فاضية"
                            } else {
                                out.outputStream().use { stream ->
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                                }
                                bitmap.recycle()
                            }
                            result.hardwareBuffer.close()
                        } catch (e: Throwable) {
                            error = e.javaClass.simpleName + ": " + (e.message ?: "")
                        } finally {
                            latch.countDown()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        error = "النظام رفض اللقطة (كود " + errorCode + ")"
                        latch.countDown()
                    }
                })
            } catch (e: Throwable) {
                return e.javaClass.simpleName + ": " + (e.message ?: "")
            }
            if (!latch.await(6, TimeUnit.SECONDS)) return "اللقطة اتأخرت أكتر من ٦ ثواني"
            val why = error
            if (why != null) return why
            return if (out.exists() && out.length() > 1000L) null else "الملف طلع فاضي"
        }
    }
}
