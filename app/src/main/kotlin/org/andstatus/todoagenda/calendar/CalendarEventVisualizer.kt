package org.andstatus.todoagenda.calendar

import android.view.View
import android.widget.RemoteViews
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.layout.EventEntryLayoutApplier
import org.andstatus.todoagenda.prefs.colors.Shading
import org.andstatus.todoagenda.prefs.colors.TextColorPref
import org.andstatus.todoagenda.provider.EventProvider
import org.andstatus.todoagenda.util.RemoteViewsUtil
import org.andstatus.todoagenda.widget.AlarmIndicatorScaled
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.EventEntryVisualizer
import org.andstatus.todoagenda.widget.RecurringIndicatorScaled
import org.andstatus.todoagenda.widget.WidgetEntry

class CalendarEventVisualizer(
    eventProvider: EventProvider,
    layout: EventEntryLayoutApplier,
) : EventEntryVisualizer(eventProvider, layout) {

    override fun setIndicators(
        entry: WidgetEntry?,
        rv: RemoteViews,
    ) {
        val calendarEntry = entry as CalendarEntry
        setAlarmActive(calendarEntry, rv)
        setRecurring(calendarEntry, rv)
    }

    private fun setAlarmActive(
        entry: CalendarEntry,
        rv: RemoteViews,
    ) {
        val showIndicator = entry.isAlarmActive && settings.indicateAlerts
        for (indicator in AlarmIndicatorScaled.entries) {
            setIndicator(
                entry,
                rv,
                showIndicator && indicator == settings.textSizeScale.alarmIndicator,
                indicator.indicatorResId,
                R.attr.eventEntryAlarm,
            )
        }
    }

    private fun setRecurring(
        entry: CalendarEntry,
        rv: RemoteViews,
    ) {
        val showIndicator = entry.isRecurring && settings.indicateRecurring
        for (indicator in RecurringIndicatorScaled.entries) {
            setIndicator(
                entry,
                rv,
                showIndicator && indicator == settings.textSizeScale.recurringIndicator,
                indicator.indicatorResId,
                R.attr.eventEntryRecurring,
            )
        }
    }

    private fun setIndicator(
        entry: CalendarEntry,
        rv: RemoteViews,
        showIndication: Boolean,
        viewId: Int,
        imageAttrId: Int,
    ) {
        if (showIndication) {
            rv.setViewVisibility(viewId, View.VISIBLE)
            val pref: TextColorPref = TextColorPref.forTitle(entry)
            RemoteViewsUtil.setImageFromAttr(
                settings.colors().getThemeContext(settings.context, pref), rv, viewId, imageAttrId
            )
            val shading = settings.colors().getShading(pref)
            var alpha = 255
            if (shading == Shading.DARK || shading == Shading.LIGHT) {
                alpha = 128
            }
            RemoteViewsUtil.setAlpha(rv, viewId, alpha)
        } else {
            rv.setViewVisibility(viewId, View.GONE)
        }
    }

    override fun setIcon(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
        if (settings.showEventIcon) {
            rv.setViewVisibility(R.id.event_entry_color, View.VISIBLE)
            RemoteViewsUtil.setBackgroundColor(
                rv,
                R.id.event_entry_color,
                (entry as CalendarEntry).color
            )
        } else {
            rv.setViewVisibility(R.id.event_entry_color, View.GONE)
        }
        rv.setViewVisibility(R.id.event_entry_icon, View.GONE)
    }
}
