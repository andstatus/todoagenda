package org.andstatus.todoagenda.layout

import androidx.test.platform.app.InstrumentationRegistry
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.prefs.EntrySpacing
import org.andstatus.todoagenda.prefs.LastEntryAppearance
import org.andstatus.todoagenda.testsupport.WidgetTestRig
import org.andstatus.todoagenda.widget.CurrentTimeEntry
import org.andstatus.todoagenda.widget.DayHeader
import org.andstatus.todoagenda.widget.LastEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSpacingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun spacingAppliesToAllRowsAndCompactLayoutControlsListEdges() {
        val testRig = WidgetTestRig.create()
        try {
            testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.start_hour_of_day)
            val factory = RemoteViewsFactory(context, testRig.widgetId)
            val originalSettings = testRig.settings
            val cases = listOf(
                EntrySpacing.COMPACT to false,
                EntrySpacing.LOOSE to false,
                EntrySpacing.LOOSE to true,
            )
            for ((spacing, compactLayout) in cases) {
                testRig.settings = originalSettings.copy(
                    entrySpacing = spacing,
                    isCompactLayout = compactLayout,
                    showDayHeaders = true,
                    showCurrentTimeLine = true,
                    lastEntryAppearance = LastEntryAppearance.WITH_MESSAGE,
                )
                testRig.updateAppSettings("WidgetTypographyTest")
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

                testRig.settings = testRig.settings.copy(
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
            WidgetTestRig.tearDown()
        }
    }
}
