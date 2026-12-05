package org.andstatus.todoagenda

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.util.Log
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.util.CalendarIntentUtil
import org.andstatus.todoagenda.util.PermissionsUtil
import org.andstatus.todoagenda.widget.WidgetEntry
import org.joda.time.DateTime

/**
 * Performs an action requested by a click on a widget.
 *
 * Since Android 17 a background process may not start an activity (Background Activity Launch
 * restrictions), so a click delivered to [EnvironmentChangedReceiver] and the `startActivity`
 * call from there is silently dropped: see issue #210.
 *
 * A click on a widget may be resolved to [android.app.PendingIntent.getActivity] instead, because
 * the system itself starts such an activity on behalf of the visible widget host. This activity is
 * visible while it performs the action (a transparent theme is used, so it isn't seen), and
 * therefore it may start another activity on any Android version.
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
        finish()
    }

    private fun dispatch() {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val action: String? = intent.action
        Log.d(TAG, "widgetId:$widgetId, action:$action, intent:$intent")
        if (widgetId == 0 || action.isNullOrBlank()) return
        if (PermissionsUtil.mustRequestPermissions(this)) {
            AllSettings.reInitialize(this)
            if (PermissionsUtil.mustRequestPermissions(this)) {
                start(MainActivity.intentToConfigure(this, widgetId))
                return
            }
        }
        when (action) {
            ACTION_OPEN_CALENDAR -> {
                val settings: InstanceSettings =
                    AllSettings.instanceFromId(this, widgetId)
                start(CalendarIntentUtil.newOpenCalendarAtDayIntent(DateTime(settings.timeZone)))
            }

            ACTION_ADD_CALENDAR_EVENT -> addEvent(widgetId, calendarEvent = true)
            ACTION_ADD_TASK -> addEvent(widgetId, calendarEvent = false)
            ACTION_CONFIGURE ->
                start(MainActivity.intentToConfigure(this, widgetId))

            RemoteViewsFactory.ACTION_VIEW_ENTRY ->
                start(
                    RemoteViewsFactory.getOnClickIntent(
                        widgetId,
                        intent.getLongExtra(WidgetEntry.EXTRA_WIDGET_ENTRY_ID, 0),
                    ),
                )

            else -> Log.w(TAG, "Unsupported action: $action")
        }
    }

    private fun addEvent(
        widgetId: Int,
        calendarEvent: Boolean,
    ) {
        val settings: InstanceSettings = AllSettings.instanceFromId(this, widgetId)
        start(
            settings
                .getFirstSource(calendarEvent)
                .source.providerType
                .getEventProvider(this, widgetId)
                .addEventIntent,
        )
    }

    private fun start(activityIntent: Intent?) {
        if (activityIntent == null) return
        try {
            startActivity(activityIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start $activityIntent", e)
            ErrorReportActivity.showMessage(this, "Failed to open Calendar/Tasks app.", e)
        }
    }

    companion object {
        private val TAG = WidgetClickActivity::class.java.simpleName
        private const val ACTION_OPEN_CALENDAR = RemoteViewsFactory.ACTION_OPEN_CALENDAR
        private const val ACTION_ADD_CALENDAR_EVENT = RemoteViewsFactory.ACTION_ADD_CALENDAR_EVENT
        private const val ACTION_ADD_TASK = RemoteViewsFactory.ACTION_ADD_TASK
        private const val ACTION_CONFIGURE = RemoteViewsFactory.ACTION_CONFIGURE
    }
}
