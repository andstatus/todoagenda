package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.andstatus.todoagenda.calendar.CalendarIntentUtil
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.util.PermissionsUtil
import org.andstatus.todoagenda.widget.WidgetEntryClick
import org.joda.time.DateTime

private const val TAG = "WidgetActionDispatcher"

internal fun dispatchWidgetAction(
    context: Context,
    intent: Intent,
) {
    AllSettings.ensureLoadedFromFiles(context)
    val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
    val settings = AllSettings.loadedInstances[widgetId]
    val action =
        if (settings == null || intent.action.isNullOrBlank()) {
            RemoteViewsFactory.ACTION_REFRESH
        } else if (intent.action == RemoteViewsFactory.ACTION_VIEW_ENTRY) {
            // Saved rows can still be inspected when the provider permission is gone.
            intent.action
        } else if (PermissionsUtil.mustRequestPermissions(context) ||
            (intent.action == RemoteViewsFactory.ACTION_REFRESH && settings.hasUnavailableSources)
        ) {
            // Rediscover providers and resolve the saved selections before rebuilding the widget.
            AllSettings.reInitialize(context)
            if (PermissionsUtil.mustRequestPermissions(context)) RemoteViewsFactory.ACTION_CONFIGURE else intent.action
        } else {
            intent.action
        }
    when (action) {
        RemoteViewsFactory.ACTION_OPEN_CALENDAR -> {
            val openCalendar =
                CalendarIntentUtil.newOpenCalendarAtDayIntent(
                    DateTime(settings!!.timeZone).millis,
                )
            startActivity(context, openCalendar, action, widgetId, "Open Calendar")
            updateWidget(context, widgetId)
        }

        RemoteViewsFactory.ACTION_VIEW_ENTRY -> {
            viewEntry(context, intent, action, settings!!)
        }

        RemoteViewsFactory.ACTION_GOTO_TODAY -> {
            gotoToday(context, widgetId)
        }

        RemoteViewsFactory.ACTION_ADD_CALENDAR_EVENT -> {
            val addCalendarEvent =
                settings!!
                    .getFirstSource(true)
                    .source.providerType
                    .getEventProvider(settings)
                    ?.addEventIntent ?: MainActivity.intentToConfigure(context, widgetId)
            startActivity(context, addCalendarEvent, action, widgetId, "Add calendar event")
        }

        RemoteViewsFactory.ACTION_ADD_TASK -> {
            val addTask =
                settings!!
                    .getFirstSource(false)
                    .source.providerType
                    .getEventProvider(settings)
                    ?.addEventIntent ?: MainActivity.intentToConfigure(context, widgetId)
            startActivity(context, addTask, action, widgetId, "Add task")
        }

        RemoteViewsFactory.ACTION_CONFIGURE -> {
            val activityIntent: Intent = MainActivity.intentToConfigure(context, widgetId)
            startActivity(context, activityIntent, action, widgetId, "Open widget Settings")
        }

        else -> {
            updateAllWidgets(context)
        }
    }
}

private fun viewEntry(
    context: Context,
    intent: Intent,
    action: String,
    settings: InstanceSettings,
) {
    val widgetId = settings.widgetId
    val entry = intentToWidgetEntry(intent) ?: return
    val debug = entry is WidgetEntryClick.Event && !hasAvailableSource(context, settings, entry)
    val activityIntent = if (debug) {
        Intent(context, EventDebugActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(WidgetEntryClick.EXTRA, entry.toJson().toString())
    } else when (entry) {
        is WidgetEntryClick.CalendarDay -> CalendarIntentUtil.newOpenCalendarAtDayIntent(entry.timeMillis)
        is WidgetEntryClick.CalendarOccurrence ->
            CalendarIntentUtil.newViewEventIntent(entry.eventId, entry.startMillis, entry.endMillis)

        is WidgetEntryClick.Task ->
            (entry.providerType.getEventProvider(settings) as? AbstractTaskProvider)
                ?.newViewEventIntent(entry.eventId)
    }
    startActivity(
        context,
        activityIntent,
        action,
        widgetId,
        "View entry",
    )
    // Keep the rendered row available until the debug screen has read it.
    if (!debug) updateWidget(context, widgetId)
}

private fun hasAvailableSource(context: Context, settings: InstanceSettings, click: WidgetEntryClick.Event): Boolean {
    val type = click.providerType
    if (type == EventProviderType.FAKE_CALENDAR || type == EventProviderType.FAKE_TASKS ||
        !PermissionsUtil.isPermissionGranted(context, type.permission)
    ) return false

    val source = settings.getActiveEventSources(type).firstOrNull { it.source.id == click.sourceId }?.source
        ?: return false
    return source.isAvailable && EventProviderType.availableSources.any { it.source == source && it.source.isAvailable }
}

internal fun intentToWidgetEntry(intent: Intent): WidgetEntryClick? {
    val json = intent.getStringExtra(WidgetEntryClick.EXTRA) ?: return null
    return try {
        WidgetEntryClick.fromJson(Json.decodeFromString(json))
    } catch (_: SerializationException) {
        Log.w(TAG, "Invalid widget entry click payload")
        null
    }
}

private fun startActivity(
    context: Context,
    activityIntent: Intent?,
    action: String,
    widgetId: Int,
    msg1: String,
) {
    var msgLog =
        msg1 + "; " + (activityIntent ?: "(no intent), action:$action") +
            ", widgetId:" + widgetId
    if (activityIntent != null) {
        try {
            context.startActivity(activityIntent)
        } catch (e: Exception) {
            msgLog = "Failed to open Calendar/Tasks app.\n$msgLog"
            ErrorReportActivity.showMessage(context, msgLog, e)
        }
    }
    Log.d(TAG, msgLog)
}

fun updateWidget(
    context: Context,
    widgetId: Int,
) {
    val intent = Intent(context, AppWidgetProvider::class.java)
    intent.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
    intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
    Log.d(TAG, "updateWidget:$widgetId, context:$context")
    context.sendBroadcast(intent)
}

fun updateAllWidgets(context: Context) {
    val intent = Intent(context, AppWidgetProvider::class.java)
    intent.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
    val widgetIds: IntArray = AppWidgetProvider.getWidgetIds(context)
    intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, widgetIds)
    Log.d(TAG, "updateAllWidgets:" + widgetIds.toList() + ", context:" + context)
    context.sendBroadcast(intent)
}
