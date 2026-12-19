package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.RemoteViews
import org.andstatus.todoagenda.layout.TimeSection
import org.andstatus.todoagenda.layout.WidgetRootLayout
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.ApplicationPreferences
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.widget.LastEntry

private const val TAG = "GoToToday"
private const val SCROLL_MILLIS_PER_ENTRY = 17L
private const val SCROLL_SETTLE_MILLIS = 350L
private const val MAX_SCROLL_WAIT_MILLIS = 8000L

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

    val entries = RemoteViewsFactory.factories[widgetId]?.widgetEntries.orEmpty()
    if (entries.isEmpty()) {
        if (!delayed) {
            ApplicationPreferences.clearBootCompleted(context, widgetId)
            updateWidget(context, widgetId)
        }
        return
    }

    val lastPosition = entries.lastIndex
    val tomorrowsPosition = entries.indexOfFirst { it.timeSection == TimeSection.FUTURE }
        .let { if (it < 0) lastPosition else it }
    val todaysPosition = entries.indexOfFirst { it !is LastEntry && it.timeSection != TimeSection.PAST }
        .let { if (it < 0) entries.indexOfLast { it !is LastEntry }.coerceAtLeast(0) else it }
    Log.d(
        TAG,
        "gotoToday" +
            (if (delayed) " delayed" else "") +
            " for widgetId:$widgetId. today:$todaysPosition, tomorrow:$tomorrowsPosition",
    )

    // RemoteViews does not report the first visible row or when the scroll finishes.
    val maxScrollDistance = maxOf(tomorrowsPosition, lastPosition - tomorrowsPosition)
    // Allow roughly one frame per row at 60 Hz, with extra time for the launcher to apply RemoteViews.
    // The limit keeps the second command ahead of the usual cached-process freeze.
    val scrollWaitMillis = (SCROLL_SETTLE_MILLIS + maxScrollDistance * SCROLL_MILLIS_PER_ENTRY)
        .coerceAtMost(MAX_SCROLL_WAIT_MILLIS)
    val handler = Handler(Looper.getMainLooper())
    val initialDelayMillis = if (delayed) 500L else 100L
    handler.postDelayed(
        {
            gotoPosition(settings, widgetId, tomorrowsPosition)
            if (todaysPosition != tomorrowsPosition) {
                // Give the launcher time to scroll before sending the second position.
                handler.postDelayed(
                    { gotoPosition(settings, widgetId, todaysPosition) },
                    scrollWaitMillis,
                )
            }
        },
        initialDelayMillis,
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
