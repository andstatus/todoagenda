package org.andstatus.todoagenda.layout

import android.view.View
import android.widget.RemoteViews
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.calendar.EventStatus
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.colors.TextColorPref
import org.andstatus.todoagenda.util.RemoteViewsUtil
import org.andstatus.todoagenda.widget.WidgetEntry

/**
 * @author yvolk@yurivolkov.com
 */
abstract class EventEntryLayoutApplier(
    protected val settings: InstanceSettings,
) {
    open fun apply(
        entry: WidgetEntry,
        rv: RemoteViews,
    ): RemoteViews {
        val showTimeUntil = setTimeUntil(entry, rv)
        setTitle(entry, rv, showTimeUntil)
        setDetails(entry, rv)
        setDate(entry, rv)
        setTime(entry, rv)
        setTextStrikethrough(entry, rv)
        setBackground(rv, entry)
        return rv
    }

    private fun setTimeUntil(entry: WidgetEntry, rv: RemoteViews): Boolean {
        val viewId = R.id.time_until
        val strTime = if (entry.showTimeUntil && settings.showTimeUntilTag) {
            settings.clock.timeUntil(entry)
                .takeIf { it.days == null || it.days < 1000 }
                ?.format(settings)
                ?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        if (strTime != null) {
            RemoteViewsUtil.setText(settings, rv, viewId, strTime)
            RemoteViewsUtil.setTextSize(settings, rv, viewId, R.dimen.event_entry_title)
            val textColorPref = TextColorPref.forTitle(entry)
            val colors = settings.colors()
            colors.timeUntilBackgroundSource.textColor?.let { color ->
                rv.setTextColor(viewId, color)
            } ?: RemoteViewsUtil.setTextColor(
                settings,
                textColorPref,
                rv,
                viewId,
                R.attr.eventEntryTitle
            )
            val timeUntilBackgroundSource = colors.timeUntilBackgroundSource(textColorPref)
            timeUntilBackgroundSource.drawableResId?.let { resId ->
                RemoteViewsUtil.setBackgroundResource(rv, viewId, resId)
            }
            rv.setViewVisibility(viewId, View.VISIBLE)
        } else {
            rv.setViewVisibility(viewId, View.GONE)
        }
        return strTime != null
    }

    private fun setTitle(entry: WidgetEntry, rv: RemoteViews, showTimeUntil: Boolean) {
        val viewId = R.id.event_entry_title
        RemoteViewsUtil.setText(settings, rv, viewId, getTitleString(entry))
        RemoteViewsUtil.setTextSize(settings, rv, viewId, R.dimen.event_entry_title)
        RemoteViewsUtil.setTextColor(
            settings,
            TextColorPref.forTitle(entry),
            rv,
            viewId,
            R.attr.eventEntryTitle,
        )
        val lines = titleLines(entry, rv, showTimeUntil)
        RemoteViewsUtil.setMultiline(rv, viewId, lines > 1)
        if (lines > 1) RemoteViewsUtil.setMaxLines(rv, viewId, lines)
    }

    protected open fun titleLines(
        entry: WidgetEntry,
        rv: RemoteViews,
        showTimeUntil: Boolean
    ): Int =
        if (settings.isMultilineTitle) settings.maxLinesTitle else 1

    abstract fun getTitleString(event: WidgetEntry): CharSequence

    abstract fun setDetails(entry: WidgetEntry, rv: RemoteViews)

    abstract fun setDate(entry: WidgetEntry, rv: RemoteViews)

    abstract fun setTime(entry: WidgetEntry, rv: RemoteViews)

    open fun setTextStrikethrough(entry: WidgetEntry, rv: RemoteViews) {
        val viewId = R.id.event_entry_title
        RemoteViewsUtil.setTextStrikethrough(rv, viewId, entry.status == EventStatus.CANCELED)
    }

    open fun setBackground(rv: RemoteViews, entry: WidgetEntry) {
        RemoteViewsUtil.setBackgroundColor(
            rv,
            R.id.event_entry,
            settings.colors().getEntryBackgroundColor(entry)
        )
    }

    fun dayXY(entry: WidgetEntry): String? =
        if (settings.showDayXY && entry is CalendarEntry && entry.isPartOfMultiDayEvent) {
            val day = entry.context.resources.getString(R.string.day)
            val dayOfEvent = entry.event.dayOfEvent(entry.entryDay)
            val daysOfEvent = entry.event.daysOfEvent
            "($day $dayOfEvent/$daysOfEvent)"
        } else {
            null
        }

    companion object {
        const val SPACE_PIPE_SPACE = "  |  "
    }
}
