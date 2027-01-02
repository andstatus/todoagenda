package org.andstatus.todoagenda.layout

import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.calendar.CalendarEvent
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.dateformat.DateFormatType
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.TaskEntry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryColumnsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val id = generateSequence(893521) { it + 1 }.first { it !in AllSettings.getInstances(context) }

    private val factory = RemoteViewsFactory(context, id)

    @After
    fun removeWidgetSettings() {
        AllSettings.loadedInstances.remove(id)
    }

    @Test
    fun countdownUsesTheColumnsOnlyWhenTheyHaveContent() {
        val type = EventProviderType.FAKE_CALENDAR
        val base = InstanceSettings(
            contextIn = context,
            widgetId = id,
            proposedInstanceName = "Columns ${InstanceSettings.TEST_REPLAY_SUFFIX}",
            eventEntryLayout = EventEntryLayout.ONE_LINE,
            entryDateFormat = DateFormatType.HIDDEN.defaultValue,
            isMultilineTitle = false,
            showEndTime = false,
            timeFormat = "24",
            fontFamily = "monospace",
            showTimeUntilTag = true,
        )
        val source = base.availableEventSources.single { it.source.providerType == type }
        val start = base.clock.now().plusHours(2)
        for (auto in listOf(false, true)) for (multiline in listOf(false, true)) {
            val settings = base.copy(autoSizeColumns = auto, isMultilineDetails = multiline)
            AllSettings.loadedInstances[id] = settings
            val event = CalendarEvent(settings, context, false, source, startDateIn = start, endDateIn = start.plusHours(1))
            val timed = CalendarEntry.fromEvent(settings, event, start)
            val midnight = start.plusDays(1).withTimeAtStartOfDay()
            val allDayEvent = event.copy(isAllDay = true, startDateIn = midnight, endDateIn = midnight.plusDays(1))
            val allDay = CalendarEntry.fromEvent(settings, allDayEvent, midnight)
            val layout = settings.eventEntryLayout.applier(settings, listOf(timed, allDay))
            val visualizer = checkNotNull(type.getEventProvider(settings)).getVisualizer(layout)
            timed.showTimeUntil = true
            val row = visualizer.getRemoteViews(timed, 0).apply(context, null)
            val tag = row.findViewById<TextView>(R.id.time_until)
            val title = row.findViewById<TextView>(R.id.event_entry_title)
            val columns = row.findViewById<View>(R.id.date_time_columns)
            fun titleStart(): Int {
                row.measure(View.MeasureSpec.makeMeasureSpec(context.resources.displayMetrics.widthPixels, View.MeasureSpec.EXACTLY), 0)
                row.layout(0, 0, row.measuredWidth, row.measuredHeight)
                return title.left
            }
            val startWithTag = titleStart()
            assertEquals(View.VISIBLE, tag.visibility)
            val columnWidth = columns.width
            assertTrue(tag.width > columnWidth)
            assertEquals(title.textSize, tag.textSize, 0f)
            assertEquals(1, tag.lineCount)
            assertEquals(0, tag.layout.getEllipsisCount(0))
            assertTrue(columns.top >= tag.bottom)
            assertEquals(2, title.maxLines)

            timed.showTimeUntil = false
            visualizer.getRemoteViews(timed, 1).reapply(context, row)
            assertTrue(startWithTag > titleStart())
            assertEquals(columnWidth, columns.width)
            assertEquals(View.GONE, tag.visibility)
            assertEquals(1, title.maxLines)

            allDay.showTimeUntil = true
            visualizer.getRemoteViews(allDay, 2).reapply(context, row)
            assertEquals(View.VISIBLE, tag.visibility)
            assertEquals(View.GONE, columns.visibility)
            assertEquals(1, title.maxLines)
        }
    }

    @Test
    fun autoSizedColumnsShareMeasuredWidths() {
        val settings = columnSettings()
        assertTrue(settings.autoSizeColumns)
        val measured: List<View> = rows(settings).map { it.apply(context, null) }
        val widths = measured.map { row ->
            val date = row.findViewById<TextView>(R.id.event_entry_days)
            val time = row.findViewById<TextView>(R.id.event_entry_time)
            for (view in listOf(date, time)) {
                assertTrue(android.text.Layout.getDesiredWidth(view.text, view.paint) <= view.minWidth)
            }
            date.minWidth to time.minWidth
        }.distinct().single()
        assertTrue(widths.second > 0)
    }

    @Test
    fun fixedWidthsAreRestoredWhenAutoSizingIsDisabled() {
        val settings = columnSettings()
        val row = rows(settings).first().apply(context, null)
        val measuredWidth = row.findViewById<TextView>(R.id.event_entry_days).minWidth
        val fixed = settings.copy(autoSizeColumns = false)
        rows(fixed).first().reapply(context, row)
        fun scaled(dimen: Int) = Math.round(context.resources.getDimension(dimen) * settings.textSizeScale.scaleValue)
        val dateWidth = row.findViewById<TextView>(R.id.event_entry_days).minWidth
        assertTrue(measuredWidth in 1 until dateWidth)
        assertEquals(scaled(R.dimen.days_to_event_width), dateWidth)
        assertEquals(scaled(R.dimen.event_time_width), row.findViewById<TextView>(R.id.event_entry_time).minWidth)
    }

    @Test
    fun numericDateMarginsAreRestoredWhenReusingViews() {
        val settings = columnSettings()
        val row = rows(settings.copy(autoSizeColumns = false)).first().apply(context, null)
        val numeric = settings.copy(entryDateFormat = DateFormatType.NUMBER_OF_DAYS.defaultValue, isMultilineDetails = false)
        fun numericRow(auto: Boolean): RemoteViews = rows(numeric.copy(autoSizeColumns = auto)).first {
            it.apply(context, null).findViewById<View>(R.id.event_entry_days_right).visibility == View.VISIBLE
        }
        numericRow(true).reapply(context, row)
        val number = row.findViewById<TextView>(R.id.event_entry_days_right)
        assertEquals(View.VISIBLE, number.visibility)
        fun margin(view: View): Int {
            val date = view.findViewById<View>(R.id.event_entry_days_right)
            return (date.layoutParams as ViewGroup.MarginLayoutParams).rightMargin
        }
        val autoMargin = margin(row)
        val fallback = numericRow(false)
        fallback.reapply(context, row)
        val fresh = fallback.apply(context, null)
        assertTrue(autoMargin < margin(row))
        assertEquals(margin(fresh), margin(row))
        assertEquals(
            fresh.findViewById<TextView>(R.id.event_entry_time).maxWidth,
            row.findViewById<TextView>(R.id.event_entry_time).maxWidth,
        )
    }

    @Test
    fun timeBelowTitleLayoutShowsEventDetails() {
        val settings = columnSettings()
        val below = rows(settings.copy(eventEntryLayout = EventEntryLayout.TIME_BELOW_TITLE))
        assertTrue(below.isNotEmpty())
        for (views in below) {
            val root = views.apply(context, null)
            assertTrue(root.findViewById<View>(R.id.event_entry_details) != null)
        }
    }

    private fun columnSettings(): InstanceSettings {
        val base = InstanceSettings(
            contextIn = context,
            widgetId = id,
            proposedInstanceName = "Columns ${InstanceSettings.TEST_REPLAY_SUFFIX}",
            eventEntryLayout = EventEntryLayout.ONE_LINE,
            entryDateFormat = DateFormatType.DAY_IN_MONTH.defaultValue,
            fontFamily = "monospace",
            isMultilineDetails = true,
            eventRange = 7,
        )
        return base.copy(
            activeEventSourcesIn = base.availableEventSources.filter {
                it.source.providerType == EventProviderType.FAKE_CALENDAR || it.source.providerType == EventProviderType.FAKE_TASKS
            },
        )
    }

    private fun rows(options: InstanceSettings): List<RemoteViews> {
        AllSettings.loadedInstances[id] = options
        factory.reload()
        assertTrue(factory.widgetEntries.any { it is CalendarEntry })
        assertTrue(factory.widgetEntries.any { it is TaskEntry })
        return factory.widgetEntries.mapIndexedNotNull { index, entry ->
            if (entry is CalendarEntry || entry is TaskEntry) factory.collectionRow(index) else null
        }
    }
}
