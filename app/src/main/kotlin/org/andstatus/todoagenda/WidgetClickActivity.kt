package org.andstatus.todoagenda

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.util.Log
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.util.CalendarIntentUtil
import org.andstatus.todoagenda.util.IntentUtil
import org.andstatus.todoagenda.util.PermissionsUtil
import org.andstatus.todoagenda.widget.WidgetEntry
import org.joda.time.DateTime

/**
 * Opens the screen, requested by a click on a widget's row.
 *
 * Since Android 17 a background process may not start an activity (Background Activity Launch
 * restrictions). A click on a widget was delivered to a broadcast receiver, whose process is in
 * the RECEIVER state, so its `startActivity` call was silently dropped: see issue #210.
 *
 * A click on a widget may be resolved to a [android.app.PendingIntent.getActivity], because the
 * system starts such an activity itself, on behalf of the visible widget host. This activity is
 * visible while it dispatches the click, so the target activity may be started from here.
 *
 * The destination is passed inside the click itself (see [WidgetEntry.newOnClickFillInIntent]),
 * so the click doesn't depend on the process state of this app: it works after the app's process
 * was killed and after the list of entries was reloaded.
 */
class WidgetClickActivity : Activity() {
    private var dispatched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AllSettings.ensureLoadedFromFiles(this)
    }

    override fun onResume() {
        super.onResume()
        if (dispatched) return
        dispatched = true
        dispatch()
    }

    private fun dispatch() {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        Log.d(TAG, "dispatch, widgetId:$widgetId, intent:$intent")
        if (widgetId != 0 && PermissionsUtil.mustRequestPermissions(this)) {
            AllSettings.reInitialize(this)
            if (PermissionsUtil.mustRequestPermissions(this)) {
                startDestination(MainActivity.intentToConfigure(this, widgetId))
                return
            }
        }
        val destination = destinationIntent(widgetId)
        if (destination == null) {
            val e = IllegalStateException("No destination for a widget click, widgetId:$widgetId")
            Log.w(TAG, e.message, e)
            ErrorReportActivity.showMessage(this, "Failed to open Calendar/Tasks app.", e)
            finish()
            return
        }
        startDestination(destination)
    }

    private fun destinationIntent(widgetId: Int): Intent? {
        intent.getStringExtra(EXTRA_WIDGET_DESTINATION)?.let { destination ->
            try {
                return Intent.parseUri(destination, Intent.URI_INTENT_SCHEME)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to parse the destination: $destination", e)
            }
        }
        // Click on a row, which was drawn by a previous version of the app
        return RemoteViewsFactory.getOnClickIntent(
            widgetId,
            intent.getLongExtra(WidgetEntry.EXTRA_WIDGET_ENTRY_ID, 0),
        )
    }

    private fun startDestination(destination: Intent) {
        if (!isAllowed(destination)) {
            Log.w(TAG, "Destination is not allowed: $destination")
            finish()
            return
        }
        // A vendor "app recovery" stub may win over the really installed app, so the handler is
        // chosen here explicitly (see IntentUtil.firstResolvable)
        val toStart =
            if (destination.component != null) {
                destination
            } else {
                IntentUtil.firstResolvable(this, destination) ?: fallbackDestination(destination)
            }
        if (toStart == null) {
            val e = IllegalStateException("No app to open: $destination")
            Log.w(TAG, e.message, e)
            ErrorReportActivity.showMessage(this, "Failed to open Calendar/Tasks app.", e)
            finish()
            return
        }
        Log.d(TAG, "Opening $toStart")
        try {
            startActivity(toStart)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to open Calendar/Tasks app. $toStart", e)
            ErrorReportActivity.showMessage(
                this,
                "Failed to open Calendar/Tasks app.\n$toStart",
                e,
            )
        }
        finish()
    }

    /**
     * Opens the calendar at the day of the event, if no app is able to show the event itself
     * (e.g. only vendor stubs handle the event intent on ColorOS).
     */
    private fun fallbackDestination(destination: Intent): Intent? {
        if (destination.action != Intent.ACTION_VIEW &&
            destination.action != Intent.ACTION_INSERT
        ) {
            return null
        }
        val begin: Long = destination.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0)
        return IntentUtil.firstResolvable(
            this,
            CalendarIntentUtil.newOpenCalendarAtDayIntent(if (begin != 0L) DateTime(begin) else DateTime()),
        )
    }

    /**
     * The click data comes from the widget host, so only well-known destinations are accepted.
     * This prevents this activity from being used for opening arbitrary components.
     */
    private fun isAllowed(destination: Intent): Boolean {
        destination.component?.let { component ->
            // The only screen of this app, which may be opened from the widget
            return component.packageName == packageName &&
                component.className == MainActivity::class.java.name
        }
        if (destination.action != Intent.ACTION_VIEW) return false
        val data: Uri? = destination.data
        if (data == null || data.scheme != "content") return false
        destination.flags = destination.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION.inv()
        return true
    }

    companion object {
        private val TAG = WidgetClickActivity::class.java.simpleName
        const val EXTRA_WIDGET_DESTINATION: String = RemoteViewsFactory.PACKAGE + ".extra.WIDGET_DESTINATION"
    }
}
