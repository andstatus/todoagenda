package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.TransactionTooLargeException
import android.provider.CalendarContract
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.prefs.AllDayEventsPlacement
import org.andstatus.todoagenda.prefs.EndedSomeTimeAgo
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.SnapshotMode
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.provider.LargeTestCalendar
import org.andstatus.todoagenda.provider.LargeTestCalendar.Companion.EVENTS_ON_EACH_SIDE
import org.andstatus.todoagenda.provider.LargeTestCalendar.Companion.EVENTS_WITH_EACH_DETAIL
import org.andstatus.todoagenda.provider.LargeTestCalendar.Companion.MAX_EVENTS_PER_DAY
import org.andstatus.todoagenda.provider.LargeTestCalendarSource
import org.andstatus.todoagenda.provider.QueryResultsStorage
import org.andstatus.todoagenda.provider.WidgetData
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.WidgetEntryClick
import org.joda.time.DateTimeZone
import org.joda.time.Days
import org.joda.time.Minutes

class LongEventListTest : BaseWidgetTest() {
    @Test
    fun filtersNineMonthsOfEventsToSixMonthsOnBothSidesOfToday() {
        EventProviderType.LARGE_TEST_CALENDAR.hasEventSources() shouldBe false
        val calendar = LargeTestCalendar.current()
        val today = calendar.today
        (LargeTestCalendar.current() === calendar) shouldBe true
        val type = EventProviderType.LARGE_TEST_CALENDAR
        val source = settings.availableEventSources.single { it.source.providerType == type }
        settings.getActiveEventSources(type) shouldBe listOf(source)

        val ordinaryWidget = settings.copy(proposedInstanceName = "Ordinary widget")
        ordinaryWidget.availableEventSources.none { it.source.providerType == type } shouldBe true
        ordinaryWidget.getActiveEventSources(type).isEmpty() shouldBe true
        (source.source.id < 0) shouldBe true
        provider.settings = settings.copy(
            lockedTimeZoneIdIn = DateTimeZone.UTC.id,
            isScrollableLayout = true,
            filterModeIn = FilterMode.NORMAL_FILTER,
            eventsEnded = EndedSomeTimeAgo.SIX_MONTHS,
            eventRange = -Days.daysBetween(today, today.plusMonths(6)).days,
            maxNumberOfEventsIn = -1,
            allDayEventsPlacement = AllDayEventsPlacement.TOP_DAY,
            showEndTime = true,
            showDescription = true,
            showLocation = true,
            indicateAlerts = true,
            indicateRecurring = true,
            activeEventSourcesIn = listOf(source),
            snapshotModeIn = SnapshotMode.LIVE_DATA,
        )

        verifySharedCalendar(calendar)
        calendar.events.count { it.start.isBefore(calendar.snapshot) } shouldBe EVENTS_ON_EACH_SIDE
        calendar.events.count { it.start.isAfter(calendar.snapshot) } shouldBe EVENTS_ON_EACH_SIDE
        calendar.events.first().start.withTimeAtStartOfDay() shouldBe today.minusMonths(9)
        calendar.events.last().start.withTimeAtStartOfDay() shouldBe today.plusMonths(9)

        val rangeStart = today.minusMonths(6)
        val rangeEnd = today.plusMonths(6).plusDays(1).minusMillis(1)
        val expected = calendar.events.filter { it.end.isAfter(rangeStart) && it.start.isBefore(rangeEnd) }
        (expected.first().start.isAfter(calendar.events.first().start)) shouldBe true
        (expected.last().start.isBefore(calendar.events.last().start)) shouldBe true

        // Check the filtered list before the widget applies its separate size limit.
        settings.startOfTimeRange shouldBe rangeStart
        settings.endOfTimeRange shouldBe rangeEnd
        factory1.onDataSetChanged()
        val events = factory1.widgetEntries.filterIsInstance<CalendarEntry>()
            .filter { it.source == source }
        events.map { it.entryDate } shouldBe expected.map { it.start }
        events.map { it.source.source }.distinct() shouldBe listOf(source.source)
        events.map { it.event.endDate } shouldBe expected.map { it.end }
        events.map { it.allDay } shouldBe expected.map { it.isAllDay }
        events.map { it.event.color } shouldBe expected.map { it.color }
        (events.map { it.event.color }.distinct().size > 1) shouldBe true
        (WidgetEntryClick.fromEntry(events.first()) is WidgetEntryClick.CalendarOccurrence) shouldBe true
        val durations = events.filterNot { it.allDay }.map { Minutes.minutesBetween(it.entryDate, it.event.endDate).minutes }
        durations.min() shouldBe 15
        durations.max() shouldBe 180
        (durations.distinct().size > 2) shouldBe true
        events.filter { it.allDay }.forEach { entry ->
            entry.entryDate shouldBe entry.entryDay
            entry.event.endDate shouldBe entry.entryDay.plusDays(1)
        }
        calendar.events.count { !it.description.isNullOrBlank() } shouldBe EVENTS_WITH_EACH_DETAIL
        calendar.events.count { !it.location.isNullOrBlank() } shouldBe EVENTS_WITH_EACH_DETAIL
        calendar.events.count { it.hasReminder } shouldBe EVENTS_WITH_EACH_DETAIL
        events.map { it.description } shouldBe expected.map { it.description }
        events.map { it.location } shouldBe expected.map { it.location }
        events.map { it.isAlarmActive } shouldBe expected.map { it.hasReminder }
        val recurring = expected.filter { it.recurrenceRule != null }
        val recurringEntries = events.filter { it.isRecurring }
        recurringEntries.map { it.entryDate } shouldBe recurring.map { it.start }
        recurringEntries.map { it.event.eventId } shouldBe recurring.map { it.id }
        recurringEntries.map { it.title } shouldBe recurring.map { it.title }
        recurringEntries.map { it.event.eventId }.distinct().size shouldBe 2
        val weekly = recurring.filter { it.recurrenceRule?.startsWith("FREQ=WEEKLY") == true }
        val monthly = recurring.filter { it.recurrenceRule?.startsWith("FREQ=MONTHLY") == true }
        (weekly.size > 1) shouldBe true
        (monthly.size > 1) shouldBe true
        weekly.zipWithNext().forEach { (first, next) -> first.start.plusWeeks(1) shouldBe next.start }
        monthly.zipWithNext().forEach { (first, next) -> first.start.plusMonths(1) shouldBe next.start }

        val eventsByDay = events.groupBy { it.entryDay }
        val yesterday = eventsByDay.getValue(today.minusDays(1))
        val todaysEvents = eventsByDay.getValue(today)
        val tomorrow = eventsByDay.getValue(today.plusDays(1))
        yesterday.size shouldBe 5
        yesterday.last().title shouldBe "Past event #1"
        todaysEvents.map { it.title } shouldBe (1..6).map { "Today's event #$it" }
        todaysEvents.first().allDay shouldBe true
        todaysEvents.drop(1).zipWithNext().any { (first, next) -> first.event.endDate.isAfter(next.entryDate) } shouldBe true
        tomorrow.size shouldBe 5
        tomorrow.first().title shouldBe "Future event #1"
        val distantCounts = eventsByDay
            .filterKeys { it.isBefore(today.minusDays(1)) || it.isAfter(today.plusDays(1)) }
            .values.map { it.size }
        (distantCounts.max() <= MAX_EVENTS_PER_DAY) shouldBe true
        (distantCounts.distinct().size > 1) shouldBe true

        verifySnapshot(events, source.source.id)

        if (provider.usesActualWidget) {
            RemoteViewsFactory.updateWidget(provider.context, provider.widgetId) shouldBe true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val displayed = factory.widgetEntries
                factory.truncatedAtStart shouldBe true
                factory.truncatedAtEnd shouldBe true
                displayed.indexOfFirst { !it.entryDay.isBefore(today) } shouldBe displayed.size / 2
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            verifySmallerCollectionAfterSendFailure()
        }
    }

    private fun verifySmallerCollectionAfterSendFailure() {
        val widgetSettings = settings
        val widgetId = widgetSettings.widgetId
        val manager = AppWidgetManager.getInstance(provider.context)
        val parcelSizes = mutableListOf<Int>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val previousEntries = factory.widgetEntries
            val reloadsBefore = InstanceState[widgetId].listReloaded
            RemoteViewsFactory.sendWidgetUpdate(widgetSettings, widgetSettings.widgetHeaderLayout) { views ->
                parcelSizes.add(parcelSize(views))
                (factory.widgetEntries === previousEntries) shouldBe true
                (InstanceState[widgetId].listReloaded - reloadsBefore) shouldBe 1L
                if (parcelSizes.size == 1) throw TransactionTooLargeException("Simulated first widget update failure")
                if (provider.usesActualWidget) manager.updateAppWidget(widgetId, views)
            }
            (InstanceState[widgetId].listReloaded - reloadsBefore) shouldBe 1L
            parcelSizes.size shouldBe 2
            (parcelSizes[0] in (200 * 1024 + 1)..(400 * 1024)) shouldBe true
            (parcelSizes[1] in 1..(200 * 1024)) shouldBe true
            factory.truncatedAtStart shouldBe true
            factory.truncatedAtEnd shouldBe true
            val displayed = factory.widgetEntries
            displayed.indexOfFirst { !it.entryDay.isBefore(settings.clock.thisDay()) } shouldBe displayed.size / 2
            requireNotNull(QueryResultsStorage.getNewResults(provider.context, widgetId))
            (factory.widgetEntries === displayed) shouldBe true
        }
    }

    private fun verifySharedCalendar(calendar: LargeTestCalendar) {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(calendar.events.first().start.millis.toString())
            .appendPath(calendar.events.last().end.millis.toString())
            .build()
        val projection = arrayOf(CalendarContract.Instances.BEGIN)
        fun queryStarts(widget: InstanceSettings, selection: String? = null): List<Long> =
            LargeTestCalendarSource.query(widget, uri, projection, selection).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getLong(0))
                }
            }

        val expected = calendar.events.map { it.start.millis }
        for (zone in listOf("Pacific/Kiritimati", "Pacific/Honolulu")) {
            queryStarts(settings.copy(lockedTimeZoneIdIn = zone)) shouldBe expected
        }

        val defaultColorSelection =
            "${CalendarContract.Instances.DISPLAY_COLOR} = ${CalendarContract.Instances.CALENDAR_COLOR}"
        val expectedDefaultColors = calendar.events.filter { it.color == LargeTestCalendar.CALENDAR_COLOR }
        queryStarts(settings, defaultColorSelection) shouldBe expectedDefaultColors.map { it.start.millis }
    }

    private fun verifySnapshot(liveEntries: List<CalendarEntry>, calendarId: Int) {
        val context = provider.context
        val widgetId = provider.widgetId
        val liveSettings = settings
        val captured = requireNotNull(QueryResultsStorage.getNewResults(context, widgetId))
        val json = captured.toJson(context, widgetId, withSettings = true)
        val snapshot = WidgetData.fromJson(json).getSettingsForWidget(context, liveSettings, widgetId)
            .copy(snapshotModeIn = SnapshotMode.SNAPSHOT_TIME)
        snapshot.getActiveEventSources(EventProviderType.LARGE_TEST_CALENDAR).single().source.id shouldBe calendarId
        try {
            provider.settings = snapshot
            factory1.onDataSetChanged()
            val replayed = factory1.widgetEntries.filterIsInstance<CalendarEntry>()
                .filter { it.source.source.providerType == EventProviderType.LARGE_TEST_CALENDAR }
            replayed.map { it.event } shouldBe liveEntries.map { it.event }
            replayed.map { it.title to it.event.color } shouldBe liveEntries.map { it.title to it.event.color }
        } finally {
            provider.settings = liveSettings
        }
    }

}
