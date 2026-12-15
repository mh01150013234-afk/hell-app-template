package com.hellbuilder.app.modules.deviceadmin

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

// An active device admin makes the app harder to remove: uninstalling needs the
// admin deactivated first, which is a deliberate step rather than a swipe.
//
// It requests no policies. There is no lockNow, no wipe, no resetPassword, and
// nothing that can destroy data: the admin XML declares an empty <uses-policies/>,
// so the system grants it nothing beyond the uninstall protection itself.
class AdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }

    companion object {
        fun component(context: Context): ComponentName {
            return ComponentName(context, AdminReceiver::class.java)
        }

        fun active(context: Context): Boolean {
            return try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
                dpm.isAdminActive(component(context))
            } catch (e: Throwable) {
                false
            }
        }

        fun status(context: Context): String {
            return if (active(context)) {
                "الحماية مفعّلة: مش هينفع حد يشيل التطبيق من غير ما يلغي المدير أول."
            } else {
                "الحماية مش مفعّلة. افتح تاب «حماية الإزالة» ودوس «فعّل»."
            }
        }

        // Opens the system screen that activates this admin. Returns false if it
        // could not be opened.
        fun ask(context: Context): String {
            return try {
                val i = Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                i.putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
                i.putExtra(
                    android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "الحماية دي بتخلي إزالة التطبيق محتاجة خطوة زيادة. مفيش فيها قفل ولا مسح."
                )
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                "افتحت شاشة التفعيل."
            } catch (e: Exception) {
                "مش قادر أفتح شاشة التفعيل: " + (e.message ?: "")
            }
        }
    }
}

// The module's own bot command handler: /admin reports whether the protection is on.
object CommandEntry {
    @JvmStatic
    fun handle(context: Context, command: String, arg: String): String? {
        return when (command) {
            "admin" -> AdminReceiver.status(context)
            else -> null
        }
    }
}
