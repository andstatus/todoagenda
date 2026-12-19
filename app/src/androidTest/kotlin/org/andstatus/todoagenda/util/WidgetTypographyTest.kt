package org.andstatus.todoagenda.util

import android.os.Parcel
import android.text.Spanned
import android.text.TextPaint
import android.text.style.TypefaceSpan
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.prefs.EntrySpacing
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.LastEntryAppearance
import org.andstatus.todoagenda.provider.FakeCalendarContentProvider
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.CurrentTimeEntry
import org.andstatus.todoagenda.widget.DayHeader
import org.andstatus.todoagenda.widget.LastEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTypographyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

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
            val factory = RemoteViewsFactory(context, provider.widgetId, false)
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
                factory.onDataSetChanged()
                val entries = factory.widgetEntries
                assertTrue(entries.first() is DayHeader)
                assertTrue(entries.any { it is CurrentTimeEntry })
                assertTrue(entries.any { it is CalendarEntry })
                assertTrue(entries.last() is LastEntry)

                val inside = context.resources.getDimensionPixelSize(spacing.padding)
                val outside = if (compactLayout) 0 else context.resources.getDimensionPixelSize(R.dimen.entry_top_bottom_padding)
                for ((position, entry) in entries.withIndex()) {
                    val row = checkNotNull(factory.getViewAt(position)).apply(context, null)
                    assertEquals(entry.javaClass.simpleName, if (position == 0) outside else inside, row.paddingTop)
                    assertEquals(entry.javaClass.simpleName, if (position == entries.lastIndex) outside else inside, row.paddingBottom)
                }

                provider.settings = provider.settings.copy(
                    maxNumberOfEventsIn = 1,
                    showDayHeaders = false,
                    showCurrentTimeLine = false,
                    lastEntryAppearance = LastEntryAppearance.HIDDEN,
                )
                factory.onDataSetChanged()
                assertTrue(factory.widgetEntries.single() is CalendarEntry)
                val onlyRow = checkNotNull(factory.getViewAt(0)).apply(context, null)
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
