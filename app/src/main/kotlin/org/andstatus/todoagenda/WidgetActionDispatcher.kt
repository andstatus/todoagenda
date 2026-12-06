package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.util.Log
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.util.CalendarIntentUtil
import org.andstatus.todoagenda.util.PermissionsUtil
import org.andstatus.todoagenda.widget.WidgetEntry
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
        } else if (PermissionsUtil.mustRequestPermissions(context)) {
            // Recheck
            AllSettings.reInitialize(context)
            if (PermissionsUtil.mustRequestPermissions(context)) RemoteViewsFactory.ACTION_CONFIGURE else intent.action
        } else {
            intent.action
        }
    when (action) {
        RemoteViewsFactory.ACTION_OPEN_CALENDAR -> {
            val openCalendar =
                CalendarIntentUtil.newOpenCalendarAtDayIntent(
                    DateTime(
                        settings!!.timeZone,
                    ),
                )
            startActivity(context, openCalendar, action, widgetId, "Open Calendar")
            updateWidget(context, widgetId)
        }

        RemoteViewsFactory.ACTION_VIEW_ENTRY -> {
            viewEntry(context, intent, action, widgetId)
            updateWidget(context, widgetId)
        }

        RemoteViewsFactory.ACTION_GOTO_TODAY -> {
            gotoToday(context, widgetId)
        }

        RemoteViewsFactory.ACTION_ADD_CALENDAR_EVENT -> {
            val addCalendarEvent =
                settings!!
                    .getFirstSource(true)
                    .source.providerType
                    .getEventProvider(context, widgetId)
                    .addEventIntent
            startActivity(context, addCalendarEvent, action, widgetId, "Add calendar event")
        }

        RemoteViewsFactory.ACTION_ADD_TASK -> {
            val addTask =
                settings!!
                    .getFirstSource(false)
                    .source.providerType
                    .getEventProvider(context, widgetId)
                    .addEventIntent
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
    widgetId: Int,
) {
    val entry: WidgetEntry = intentToWidgetEntry(intent, widgetId) ?: return
    val activityIntent: Intent? = RemoteViewsFactory.getOnClickIntent(widgetId, entry)
    startActivity(
        context,
        activityIntent,
        action,
        widgetId,
        "View entry:${entry.title}",
    )
}

private fun intentToWidgetEntry(
    intent: Intent,
    widgetId: Int,
): WidgetEntry? {
    val entryId = intent.getLongExtra(WidgetEntry.EXTRA_WIDGET_ENTRY_ID, 0)
    return RemoteViewsFactory.getWidgetEntry(widgetId, entryId)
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
