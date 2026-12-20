package org.andstatus.todoagenda.layout

import android.view.View
import android.widget.RemoteViews
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.colors.TextColorPref
import org.andstatus.todoagenda.util.MyStringBuilder
import org.andstatus.todoagenda.util.RemoteViewsUtil
import org.andstatus.todoagenda.widget.EventEntryVisualizer
import org.andstatus.todoagenda.widget.WidgetEntry

/**
 * "Clean" layout: a thin full-height colour bar, the title, the time on its own line,
 * then the location after a pin. The secondary lines use the title colour at reduced opacity,
 * so the user's colour settings still apply while the title stays the most prominent line.
 */
class CleanLayoutApplier(
    visualizer: EventEntryVisualizer,
) : EventEntryLayoutApplier(visualizer) {
    override fun getTitleString(event: WidgetEntry): CharSequence = event.title

    override fun setTitle(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
        super.setTitle(entry, rv)
        RemoteViewsUtil.setTextSize(settings, rv, R.id.event_entry_title, R.dimen.clean_title)
    }

    override fun setDetails(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
        val time: MyStringBuilder =
            MyStringBuilder
                .of(entry.formatEntryDate())
                .withSpace(dayXY(entry))
                .withSpace(entry.eventTimeString)
        setSecondaryLine(entry, rv, R.id.event_entry_details, time, R.dimen.clean_time, TIME_ALPHA)

        val location = entry.locationShown
        if (location.isNullOrEmpty()) {
            rv.setViewVisibility(R.id.event_entry_location_row, View.GONE)
        } else {
            rv.setViewVisibility(R.id.event_entry_location_row, View.VISIBLE)
            setSecondaryLine(entry, rv, R.id.event_entry_location, location, R.dimen.clean_location, LOCATION_ALPHA)
            RemoteViewsUtil.setColorFilter(rv, R.id.event_entry_location_icon, secondaryColor(entry, LOCATION_ALPHA))
            RemoteViewsUtil.setMultiline(rv, R.id.event_entry_location, settings.isMultilineDetails)
            if (settings.isMultilineDetails) {
                RemoteViewsUtil.setMaxLines(rv, R.id.event_entry_location, settings.maxLinesDetails)
            }
        }
    }

    private fun setSecondaryLine(
        entry: WidgetEntry,
        rv: RemoteViews,
        viewId: Int,
        text: CharSequence,
        sizeDimenId: Int,
        alpha: Int,
    ) {
        if (text.isEmpty()) {
            rv.setViewVisibility(viewId, View.GONE)
            return
        }
        rv.setViewVisibility(viewId, View.VISIBLE)
        RemoteViewsUtil.setText(settings, rv, viewId, text)
        RemoteViewsUtil.setTextSize(settings, rv, viewId, sizeDimenId)
        rv.setTextColor(viewId, secondaryColor(entry, alpha))
    }

    private fun secondaryColor(
        entry: WidgetEntry,
        alpha: Int,
    ): Int {
        val color = settings.colors().getTextColor(settings.context, TextColorPref.forTitle(entry), R.attr.eventEntryTitle)
        val scaled = ((color ushr 24) and 0xFF) * alpha / 255
        return (scaled shl 24) or (color and 0x00FFFFFF)
    }

    override fun setDate(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
    }

    override fun setTime(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
    }

    companion object {
        /** Opacity of the time line, out of 255 (about 70%). */
        private const val TIME_ALPHA = 178

        /** Opacity of the location line and pin, out of 255 (about 55%). */
        private const val LOCATION_ALPHA = 140
    }
}
