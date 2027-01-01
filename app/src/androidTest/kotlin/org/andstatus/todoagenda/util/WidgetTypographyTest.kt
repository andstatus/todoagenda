package org.andstatus.todoagenda.util

import android.os.Parcel
import android.text.Spanned
import android.text.TextPaint
import android.text.style.TypefaceSpan
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.calendar.CalendarEvent
import org.andstatus.todoagenda.layout.EventEntryLayout
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.EntrySpacing
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.LastEntryAppearance
import org.andstatus.todoagenda.prefs.dateformat.DateFormatType
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.provider.FakeCalendarContentProvider
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.CurrentTimeEntry
import org.andstatus.todoagenda.widget.DayHeader
import org.andstatus.todoagenda.widget.LastEntry
import org.andstatus.todoagenda.widget.TaskEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTypographyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun countdownUsesTheColumnsOnlyWhenTheyHaveContent() {
        val id = generateSequence(893521) { it + 1 }.first { it !in AllSettings.getInstances(context) }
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
        try {
            for (auto in listOf(false, true)) for (multiline in listOf(false, true)) {
                val settings = base.copy(autoSizeColumns = auto, isMultilineDetails = multiline)
                AllSettings.loadedInstances[id] = settings
                val event = CalendarEvent(settings, context, false, source, startDateIn = start, endDateIn = start.plusHours(1))
                val timed = CalendarEntry.fromEvent(settings, event, start)
                val midnight = start.plusDays(1).withTimeAtStartOfDay()
                val allDayEvent = event.copy(isAllDay = true, startDateIn = midnight, endDateIn = midnight.plusDays(1))
                val allDay = CalendarEntry.fromEvent(settings, allDayEvent, midnight)
                val layout = settings.eventEntryLayout.applier(settings, listOf(timed, allDay))
                val visualizer = checkNotNull(type.getEventProvider(context, id)).getVisualizer(layout)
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
        } finally {
            AllSettings.loadedInstances.remove(id)
        }
    }

    @Test
    fun oneLineColumnsShareMeasuredWidthsAndCanRevertToFixedWidths() {
        val id = generateSequence(893521) { it + 1 }.first { it !in AllSettings.getInstances(context) }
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
        val settings = base.copy(
            activeEventSourcesIn = base.availableEventSources.filter {
                it.source.providerType == EventProviderType.FAKE_CALENDAR || it.source.providerType == EventProviderType.FAKE_TASKS
            },
        )
        val factory = RemoteViewsFactory(context, id)
        fun rows(options: InstanceSettings): List<RemoteViews> {
            AllSettings.loadedInstances[id] = options
            factory.reload()
            return factory.widgetEntries.mapIndexedNotNull { index, entry ->
                if (entry is CalendarEntry || entry is TaskEntry) factory.collectionRow(index) else null
            }
        }

        try {
            assertTrue(settings.autoSizeColumns)
            val measured: List<View> = rows(settings).map { it.apply(context, null) }
            assertTrue(factory.widgetEntries.any { it is CalendarEntry })
            assertTrue(factory.widgetEntries.any { it is TaskEntry })
            val widths = measured.map { row ->
                val date = row.findViewById<TextView>(R.id.event_entry_days)
                val time = row.findViewById<TextView>(R.id.event_entry_time)
                for (view in listOf(date, time)) {
                    assertTrue(android.text.Layout.getDesiredWidth(view.text, view.paint) <= view.minWidth)
                }
                date.minWidth to time.minWidth
            }.distinct().single()
            val fixed = settings.copy(autoSizeColumns = false)
            val row = measured.first()
            rows(fixed).first().reapply(context, row)
            fun scaled(dimen: Int) = Math.round(context.resources.getDimension(dimen) * settings.textSizeScale.scaleValue)
            val dateWidth = row.findViewById<TextView>(R.id.event_entry_days).minWidth
            assertTrue(widths.first in 1 until dateWidth)
            assertTrue(widths.second > 0)
            assertEquals(scaled(R.dimen.days_to_event_width), dateWidth)
            assertEquals(scaled(R.dimen.event_time_width), row.findViewById<TextView>(R.id.event_entry_time).minWidth)
            assertEquals(false, InstanceSettings.fromJson(context, null, id, fixed.toShortJson()).autoSizeColumns)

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

            val below = rows(settings.copy(eventEntryLayout = EventEntryLayout.TIME_BELOW_TITLE))
            assertTrue(below.isNotEmpty())
            for (views in below) {
                val root = views.apply(context, null)
                assertTrue(root.findViewById<View>(R.id.event_entry_details) != null)
            }
        } finally {
            AllSettings.loadedInstances.remove(id)
        }
    }

    @Test
    fun legacyCompactLayoutMigratesAndExplicitSpacingSurvivesSaving() {
        val legacy = buildJsonObject { put(InstanceSettings.PREF_COMPACT_LAYOUT, true) }
        val migrated = InstanceSettings.fromJson(context, null, 1, legacy)
        assertTrue(migrated.isCompactLayout)
        assertEquals(EntrySpacing.COMPACT, migrated.entrySpacing)

        val edited = migrated.copy(entrySpacing = EntrySpacing.NORMAL, fontFamily = "serif")
        val restored = InstanceSettings.fromJson(context, null, 1, edited.toShortJson())
        assertTrue(restored.isCompactLayout)
        assertEquals(EntrySpacing.NORMAL, restored.entrySpacing)
        assertEquals("serif", restored.fontFamily)
    }

    @Test
    fun spacingAppliesToAllRowsAndCompactLayoutControlsListEdges() {
        val provider = FakeCalendarContentProvider.contentProvider
        try {
            provider.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.start_hour_of_day)
            val factory = RemoteViewsFactory(context, provider.widgetId)
            val originalSettings = provider.settings
            val cases = listOf(
                EntrySpacing.COMPACT to false,
                EntrySpacing.LOOSE to false,
                EntrySpacing.LOOSE to true,
            )
            for ((spacing, compactLayout) in cases) {
                provider.settings = originalSettings.copy(
                    entrySpacing = spacing,
                    isCompactLayout = compactLayout,
                    showDayHeaders = true,
                    showCurrentTimeLine = true,
                    lastEntryAppearance = LastEntryAppearance.WITH_MESSAGE,
                )
                provider.updateAppSettings("WidgetTypographyTest")
                factory.reload()
                val entries = factory.widgetEntries
                assertTrue(entries.first() is DayHeader)
                assertTrue(entries.any { it is CurrentTimeEntry })
                assertTrue(entries.any { it is CalendarEntry })
                assertTrue(entries.last() is LastEntry)

                val inside = context.resources.getDimensionPixelSize(spacing.padding)
                val outside = if (compactLayout) 0 else context.resources.getDimensionPixelSize(R.dimen.entry_top_bottom_padding)
                for ((position, entry) in entries.withIndex()) {
                    val row = checkNotNull(factory.collectionRow(position)).apply(context, null)
                    assertEquals(entry.javaClass.simpleName, if (position == 0) outside else inside, row.paddingTop)
                    assertEquals(entry.javaClass.simpleName, if (position == entries.lastIndex) outside else inside, row.paddingBottom)
                }

                provider.settings = provider.settings.copy(
                    maxNumberOfEventsIn = 1,
                    showDayHeaders = false,
                    showCurrentTimeLine = false,
                    lastEntryAppearance = LastEntryAppearance.HIDDEN,
                )
                factory.reload()
                assertTrue(factory.widgetEntries.single() is CalendarEntry)
                val onlyRow = checkNotNull(factory.collectionRow(0)).apply(context, null)
                assertEquals(outside, onlyRow.paddingTop)
                assertEquals(outside, onlyRow.paddingBottom)
            }
        } finally {
            FakeCalendarContentProvider.tearDown()
        }
    }

    @Test
    fun monospaceRendersEqualWidthLettersAfterTransferToLauncher() {
        val settings = InstanceSettings(contextIn = context, widgetId = 1, fontFamily = "monospace")
        val views = RemoteViews(context.packageName, R.layout.event_entry)
        RemoteViewsUtil.setText(settings, views, R.id.event_entry_title, "Event title")

        val parcel = Parcel.obtain()
        try {
            views.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val root = RemoteViews.CREATOR.createFromParcel(parcel).apply(context, null)
            val text = root.findViewById<TextView>(R.id.event_entry_title).text as Spanned
            assertEquals("Event title", text.toString())
            val font = text.getSpans(0, text.length, TypefaceSpan::class.java).single()
            assertEquals("monospace", font.family)
            val paint = TextPaint().apply { textSize = 32f }
            assertTrue(paint.measureText("i") < paint.measureText("W"))
            font.updateMeasureState(paint)
            assertEquals(paint.measureText("i"), paint.measureText("W"), 0.1f)
        } finally {
            parcel.recycle()
        }
    }
}
