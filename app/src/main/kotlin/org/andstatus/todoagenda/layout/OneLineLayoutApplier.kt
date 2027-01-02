package org.andstatus.todoagenda.layout

import android.graphics.Paint
import android.text.Layout
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.colors.TextColorPref
import org.andstatus.todoagenda.prefs.dateformat.DateFormatType
import org.andstatus.todoagenda.util.MyStringBuilder
import org.andstatus.todoagenda.util.RemoteViewsUtil
import org.andstatus.todoagenda.widget.WidgetEntry
import kotlin.math.ceil

/**
 * @author yvolk@yurivolkov.com
 */
class OneLineLayoutApplier(
    settings: InstanceSettings,
    entries: List<WidgetEntry>,
) : EventEntryLayoutApplier(settings) {
    private data class Columns(val dateWidth: Int, val timeWidth: Int, val time: TimeColumn)

    private val columns: Columns? = if (settings.autoSizeColumns) measureColumns(entries) else null

    private fun measureColumns(entries: List<WidgetEntry>): Columns {
        val metrics = settings.context.resources.displayMetrics
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            density = metrics.density
            val sp = RemoteViewsUtil.getScaledValueInScaledPixels(
                settings,
                R.dimen.event_entry_details
            )
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
        }

        fun measure(text: CharSequence): Float {
            if (text.isEmpty()) return 0f
            val styled = RemoteViewsUtil.withFontFamily(settings.fontFamily, text)
            // getDesiredWidth returns the width of the longest newline-delimited line.
            return Layout.getDesiredWidth(styled, paint)
        }

        var date = 0f
        val times = mutableSetOf<String>()
        for (entry in entries) {
            date = maxOf(date, measure(entry.formatEntryDate()))
            times.add(entry.eventTimeString)
        }
        val maxLines = if (settings.isMultilineDetails) settings.maxLinesDetails else 1
        val time = TimeColumn(times, maxLines, ::measure)

        // Allow one dp for rounding differences in the launcher.
        fun pixels(width: Float) = if (width > 0) ceil(width + metrics.density).toInt() else 0
        return Columns(pixels(date), pixels(time.width), time)
    }

    override fun titleLines(entry: WidgetEntry, rv: RemoteViews, showTimeUntil: Boolean): Int {
        val lines = super.titleLines(entry, rv, showTimeUntil)
        val timeUntilOnly =
            showTimeUntil && entry.formatEntryDate().isBlank() && entry.eventTimeString.isBlank()
        rv.setViewVisibility(R.id.date_time_columns, if (timeUntilOnly) View.GONE else View.VISIBLE)
        return if (showTimeUntil && !timeUntilOnly) maxOf(2, lines) else lines
    }

    override fun getTitleString(entry: WidgetEntry): CharSequence =
        MyStringBuilder
            .of(entry.title)
            .withSpace(dayXY(entry))
            .withSeparator(entry.locationShown, SPACE_PIPE_SPACE)
            .withSeparator(entry.descriptionShown, SPACE_PIPE_SPACE)

    override fun setDetails(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
    }

    override fun setDate(
        entry: WidgetEntry,
        rv: RemoteViews,
    ) {
        if (settings.entryDateFormat.type == DateFormatType.HIDDEN) {
            rv.setViewVisibility(R.id.event_entry_days, View.GONE)
            rv.setViewVisibility(R.id.event_entry_days_right, View.GONE)
        } else {
            val days = settings.clock.getNumberOfDaysTo(entry.entryDate)
            val daysAsText =
                settings.entryDateFormat.type != DateFormatType.NUMBER_OF_DAYS || days > -2 && days < 2
            val viewToShow = if (daysAsText) R.id.event_entry_days else R.id.event_entry_days_right
            val viewToHide = if (daysAsText) R.id.event_entry_days_right else R.id.event_entry_days
            rv.setViewVisibility(viewToHide, View.GONE)
            rv.setViewVisibility(viewToShow, View.VISIBLE)
            RemoteViewsUtil.setText(settings, rv, viewToShow, entry.formatEntryDate())
            if (!daysAsText) {
                // Match the text date's margin so mixed dates share the same time origin.
                rv.setViewLayoutMargin(
                    viewToShow,
                    RemoteViews.MARGIN_RIGHT,
                    if (columns == null) 8f else 4f,
                    TypedValue.COMPLEX_UNIT_DIP
                )
            }
            RemoteViewsUtil.setViewWidth(
                settings,
                rv,
                viewToShow,
                if (daysAsText) R.dimen.days_to_event_width else R.dimen.days_to_event_right_width,
                columns?.dateWidth,
            )
            RemoteViewsUtil.setTextSize(settings, rv, viewToShow, R.dimen.event_entry_details)
            RemoteViewsUtil.setTextColor(
                settings,
                TextColorPref.forDetails(entry),
                rv,
                viewToShow,
                R.attr.dayHeaderTitle,
            )
        }
    }

    override fun setTime(entry: WidgetEntry, rv: RemoteViews) {
        val viewId = R.id.event_entry_time
        RemoteViewsUtil.setMultiline(rv, viewId, settings.isMultilineDetails)
        val time = entry.eventTimeString
        val text = columns?.time?.text(time) ?: time.replace(CalendarEntry.SPACE_DASH_SPACE, "\n")
        RemoteViewsUtil.setText(settings, rv, viewId, text)
        if (settings.isMultilineDetails || columns != null) {
            RemoteViewsUtil.setViewWidth(
                settings,
                rv,
                viewId,
                R.dimen.event_time_width,
                columns?.timeWidth
            )
            if (settings.isMultilineDetails) {
                RemoteViewsUtil.setMaxLines(rv, viewId, settings.maxLinesDetails)
            }
        } else {
            RemoteViewsUtil.setViewMinWidth(settings, rv, viewId, R.dimen.event_time_width)
        }
        RemoteViewsUtil.setTextSize(settings, rv, viewId, R.dimen.event_entry_details)
        RemoteViewsUtil.setTextColor(
            settings,
            TextColorPref.forDetails(entry),
            rv,
            viewId,
            R.attr.dayHeaderTitle,
        )
    }
}
