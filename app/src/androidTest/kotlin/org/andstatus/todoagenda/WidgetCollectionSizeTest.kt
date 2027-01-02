package org.andstatus.todoagenda

import android.appwidget.AppWidgetHostView
import android.widget.ListView
import android.widget.RemoteViews
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.RemoteViewsFactory.CollectionWindow
import org.andstatus.todoagenda.RemoteViewsFactory.Companion.COLLECTION_BYTE_BUDGET
import org.andstatus.todoagenda.RemoteViewsFactory.Companion.fitCollectionToParcel
import org.andstatus.todoagenda.testsupport.WidgetTestRig
import org.andstatus.todoagenda.testsupport.configureLongCalendar
import org.andstatus.todoagenda.testsupport.parcelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCollectionSizeTest {
    @Test
    fun centersTodayWhenBothEndsOfTheCalendarAreTruncated() {
        val testRig = WidgetTestRig.create()
        try {
            testRig.configureLongCalendar()
            val settings = testRig.settings
            if (testRig.usesActualWidget) {
                RemoteViewsFactory.updateWidget(testRig.context, testRig.widgetId) shouldBe true
            } else {
                RemoteViewsFactory.sendWidgetUpdate(settings, settings.widgetHeaderLayout) { }
            }
            val factory = requireNotNull(RemoteViewsFactory.factories[testRig.widgetId])
            val today = settings.clock.thisDay()
            val displayed = factory.widgetEntries
            factory.truncatedAtStart shouldBe true
            factory.truncatedAtEnd shouldBe true
            displayed.indexOfFirst { !it.entryDay.isBefore(today) } shouldBe displayed.size / 2
        } finally {
            WidgetTestRig.tearDown()
        }
    }

    @Test
    fun keepsTodayInTheMiddleOfTheLargestWindowThatFits() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val rowCount = 2057
        val todayIndex = 900
        val longTitle = "Calendar event ".repeat(128)
        // RemoteViews parcel sizes vary across Android releases.
        val fullCollectionSizeBytes = parcelSize(buildWidget(CollectionWindow(0, rowCount, rowCount), "Event"))
        val (full, _) = fitCollectionToParcel(rowCount, todayIndex, fullCollectionSizeBytes) { window ->
            buildWidget(window, "Event")
        }
        val (trimmed, result) = fitCollectionToParcel(rowCount, todayIndex, COLLECTION_BYTE_BUDGET) { window ->
            buildWidget(window, longTitle)
        }

        assertEquals(rowCount, full.size)
        assertFalse(full.truncatedAtStart)
        assertFalse(full.truncatedAtEnd)
        assertTrue(trimmed.truncatedAtStart)
        assertTrue(trimmed.truncatedAtEnd)
        assertEquals(trimmed.size / 2, todayIndex - trimmed.start)
        assertTrue(parcelSize(result) <= COLLECTION_BYTE_BUDGET)
        val nextCount = trimmed.size + 1
        val nextStart = todayIndex - nextCount / 2
        val nextWindow = CollectionWindow(nextStart, nextStart + nextCount, rowCount)
        assertTrue(parcelSize(buildWidget(nextWindow, longTitle)) > COLLECTION_BYTE_BUDGET)
        instrumentation.runOnMainSync {
            val list = result.apply(context, AppWidgetHostView(context)).findViewById<ListView>(R.id.event_list)
            assertEquals(trimmed.size, list.adapter.count)
            assertEquals(trimmed.start.toLong(), list.adapter.getItemId(0))
            assertEquals((trimmed.endExclusive - 1).toLong(), list.adapter.getItemId(trimmed.size - 1))
        }
    }

    @Test
    fun usesAvailableRowsWhenTodayIsAtEitherEnd() {
        val rowCount = 500
        val longTitle = "Calendar event ".repeat(128)
        val (future, _) = fitCollectionToParcel(rowCount, 0, COLLECTION_BYTE_BUDGET) { window ->
            buildWidget(window, longTitle)
        }
        val (past, _) = fitCollectionToParcel(rowCount, rowCount, COLLECTION_BYTE_BUDGET) { window ->
            buildWidget(window, longTitle)
        }

        assertEquals(0, future.start)
        assertFalse(future.truncatedAtStart)
        assertTrue(future.truncatedAtEnd)
        assertEquals(rowCount, past.endExclusive)
        assertTrue(past.truncatedAtStart)
        assertFalse(past.truncatedAtEnd)
    }

    @Test
    fun keepsAnEmptyListWhenNoRowFits() {
        val budget = parcelSize(buildWidget(CollectionWindow(0, 0, 0), ""))
        for (count in 0..1) {
            val (window, views) = fitCollectionToParcel(count, 0, budget) { buildWidget(it, "Event") }
            assertEquals(CollectionWindow(0, 0, count), window)
            assertEquals(budget, parcelSize(views))
        }
    }

    private fun buildWidget(window: CollectionWindow, title: String): RemoteViews {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val items = RemoteViews.RemoteCollectionItems.Builder()
        for (index in window.start until window.endExclusive) {
            val row = RemoteViews("android", android.R.layout.simple_list_item_1)
            row.setTextViewText(android.R.id.text1, "$index $title")
            items.addItem(index.toLong(), row)
        }
        return RemoteViews(context.packageName, R.layout.widget_scrollable_no_header).apply {
            setRemoteAdapter(R.id.event_list, items.build())
        }
    }
}
