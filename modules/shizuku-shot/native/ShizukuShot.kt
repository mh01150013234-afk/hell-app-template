package com.hellbuilder.app.modules.shizukushot

import android.content.Context
import android.content.pm.PackageManager

// Screenshot through Shizuku: Shizuku runs a shell as the app's own uid with shell
// privileges, so "screencap" is allowed and no accessibility service is involved.
//
// Nothing here grants anything by itself. If Shizuku is missing, stopped, or has not
// given this app permission, every call says which of the three it is and returns.
object ShizukuShot {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun installed(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun running(): Boolean {
        return try {
            rikka.shizuku.Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
    }

    fun granted(): Boolean {
        return try {
            if (!running()) false else rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }
    }

    // Asks Shizuku for permission. Shizuku shows its own dialog; nothing is granted
    // behind the user's back and this returns false when there is nothing to ask.
    fun request(): Boolean {
        return try {
            if (!running() || granted()) {
                false
            } else {
                rikka.shizuku.Shizuku.requestPermission(0)
                true
            }
        } catch (e: Throwable) {
            false
        }
    }

    fun openShizuku(context: Context): Boolean {
        return try {
            val i = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
            true
        } catch (e: Exception) {
            false
        }
    }

    // One line for the app to show, so /shot never fails silently.
    fun status(context: Context): String {
        return when {
            !installed(context) -> "شيزوكو مش متسطّب على التليفون."
            !running() -> "شيزوكو متسطّب بس مش شغال. افتحه وشغّله."
            !granted() -> "شيزوكو شغال بس التطبيق مش ماخد إذن منه. من تاب «لقطة الشاشة» دوس «اطلب إذن شيزوكو»."
            else -> "شيزوكو جاهز."
        }
    }

    // Returns null on success, or the reason it failed.
    fun shot(context: Context, out: java.io.File): String? {
        if (!installed(context)) return "شيزوكو مش متسطّب على التليفون."
        if (!running()) return "شيزوكو متسطّب بس مش شغال. افتحه وشغّله وبعدها جرّب تاني."
        if (!granted()) return "شيزوكو شغال بس التطبيق مش ماخد إذن منه. من تاب «لقطة الشاشة» دوس «اطلب إذن شيزوكو»."
        return try {
            // screencap writes the PNG to stdout, and this reads it into the app's own
            // file: the shell user cannot write inside the app's private folder.
            val p = rikka.shizuku.Shizuku.newProcess(arrayOf("sh", "-c", "screencap -p"), null, null)
            var ok = false
            try {
                out.outputStream().use { output ->
                    p.inputStream.copyTo(output)
                }
                ok = true
            } finally {
                try {
                    p.waitFor()
                } catch (e: Exception) {
                }
            }
            if (!ok || !out.exists() || out.length() < 1000L) {
                try {
                    out.delete()
                } catch (e: Exception) {
                }
                "screencap مردّش صورة"
            } else {
                null
            }
        } catch (e: Throwable) {
            try {
                out.delete()
            } catch (e2: Exception) {
            }
            e.javaClass.simpleName + ": " + (e.message ?: "")
        }
    }
}
