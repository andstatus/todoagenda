package org.andstatus.todoagenda.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

object IntentUtil {
    private val TAG = IntentUtil::class.java.simpleName

    /**
     * Vendor "app recovery" activities declare the same intent filters as calendar apps and win
     * the resolution instead of the really installed app: on ColorOS 17
     * com.oplus.apprecover shows "Install calendar" although Google Calendar is installed.
     */
    private const val STUB_PACKAGE_OPLUS_APPRECOVER = "com.oplus.apprecover"

    fun newViewIntent(): Intent {
        return newIntent(Intent.ACTION_VIEW)
    }

    fun newIntent(action: String?): Intent {
        return Intent(action)
            .setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    or Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
    }

    /**
     * @return first [variants] intent, which has a real handler on this device, with the handler
     *   set explicitly, so that the system doesn't pick a vendor stub instead
     */
    fun firstResolvable(
        context: Context,
        vararg variants: Intent,
    ): Intent? = variants.firstNotNullOfOrNull { it.withRealHandler(context) }

    private fun Intent.withRealHandler(context: Context): Intent? {
        val candidates =
            try {
                context.packageManager.queryIntentActivities(this, 0)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to query handlers for $this", e)
                emptyList()
            }
        val handler =
            candidates.firstOrNull {
                val packageName: String = it.activityInfo.packageName
                packageName != context.packageName && packageName != STUB_PACKAGE_OPLUS_APPRECOVER
            } ?: return null
        return Intent(this).setComponent(
            ComponentName(handler.activityInfo.packageName, handler.activityInfo.name),
        )
    }

    fun copyStringExtra(intentFrom: Intent?, intentTo: Intent?, extra: String?) {
        if (intentFrom != null && intentTo != null) {
            val value = intentFrom.getStringExtra(extra)
            if (StringUtil.nonEmpty(value)) {
                intentTo.putExtra(extra, value)
            }
        }
    }
}
