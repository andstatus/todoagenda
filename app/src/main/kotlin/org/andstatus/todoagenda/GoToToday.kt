package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.RemoteViews
import org.andstatus.todoagenda.layout.WidgetRootLayout
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.ApplicationPreferences
import org.andstatus.todoagenda.prefs.InstanceSettings

private const val TAG = "GoToToday"

fun clearBootCompleted(context: Context) {
    Log.d(TAG, "clearBootCompleted")
    ApplicationPreferences.clearBootCompleted(context)
}

fun gotoTodayOnBootCompleted(settings: InstanceSettings) {
    val context = settings.context
    val widgetId = settings.widgetId
    if (!settings.isScrollableLayout ||
        ApplicationPreferences.hasBootCompleted(context, widgetId)
    ) {
        return
    }
    ApplicationPreferences.addBootCompleted(context, widgetId)
    Log.d(TAG, "gotoTodayOnBootCompleted for widgetId:$widgetId")
    gotoToday(context, widgetId, true)
}

fun gotoToday(
    context: Context,
    widgetId: Int,
    delayed: Boolean = false,
) {
    val settings = AllSettings.instanceFromId(context, widgetId)
    if (!settings.isScrollableLayout) return

    val factory: RemoteViewsFactory? = RemoteViewsFactory.factories[widgetId]
    val tomorrowsPosition = factory?.tomorrowsOrLastPosition ?: -1
    val todaysPosition = factory?.todaysOrPastPosition ?: -1
    Log.d(
        TAG,
        "gotoToday" +
            (if (delayed) " delayed" else "") +
            " for widgetId:$widgetId. today:$todaysPosition, tomorrow:$tomorrowsPosition",
    )
    if (tomorrowsPosition < 0) return

    val tomorrowsDelayMillis = if (delayed) 500L else 100L
    gotoPositionDelayed(settings, widgetId, tomorrowsPosition, tomorrowsDelayMillis)
    if (todaysPosition != tomorrowsPosition) {
        // Wait till previous scroll ends.
        val scrollEntriesPerSecond = 20
        val delayMillis = tomorrowsDelayMillis + 1000L * (1 + todaysPosition / scrollEntriesPerSecond)
        gotoPositionDelayed(settings, widgetId, todaysPosition, delayMillis)
    }
}

private fun gotoPositionDelayed(
    settings: InstanceSettings,
    widgetId: Int,
    todaysPosition: Int,
    delayMillis: Long,
) {
    Handler(Looper.getMainLooper()).postDelayed(
        { gotoPosition(settings, widgetId, todaysPosition) },
        delayMillis,
    )
}

private fun gotoPosition(
    settings: InstanceSettings,
    widgetId: Int,
    position: Int,
) {
    if (widgetId == 0 || position < 0) return
    val appWidgetManager = AppWidgetManager.getInstance(settings.context)
    val rv =
        RemoteViews(
            settings.context.packageName,
            WidgetRootLayout.forWidget(true, settings.widgetHeaderLayout).layoutId,
        )
    Log.d(TAG, "gotoPosition, Scrolling widget $widgetId to position $position")
    rv.setScrollPosition(R.id.event_list, position)
    appWidgetManager.partiallyUpdateAppWidget(widgetId, rv)
}
