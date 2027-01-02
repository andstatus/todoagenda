package org.andstatus.todoagenda

import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.calendar.FakeCalendar
import org.andstatus.todoagenda.calendar.FakeCalendar.Companion.EVENTS_ON_EACH_SIDE
import org.andstatus.todoagenda.calendar.FakeCalendar.Companion.MAX_EVENTS_PER_DAY
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.testsupport.configureLongCalendar
import org.andstatus.todoagenda.widget.WidgetEntryClick
import org.joda.time.Minutes

class LongEventListTest : BaseWidgetTest() {
    private val recordedIds = listOf(578L, 577L, 575L, 576L, 525L).map { 2 * EVENTS_ON_EACH_SIDE + 2 + it }

    private fun loadEntries(source: OrderedEventSource): List<CalendarEntry> {
        initialFactory.reload()
        return initialFactory.widgetEntries.filterIsInstance<CalendarEntry>().filter { it.source == source }
    }

    @Test
    fun filtersNineMonthsOfEventsToSixMonthsOnBothSidesOfToday() {
        val calendar = FakeCalendar.current()
        val today = calendar.today
        val rangeStart = today.minusMonths(6)
        val rangeEnd = today.plusMonths(6).plusDays(1).minusMillis(1)
        val expected = calendar.events.filter { it.end.isAfter(rangeStart) && it.start.isBefore(rangeEnd) }
        (expected.first().start.isAfter(calendar.events.first().start)) shouldBe true
        (expected.last().start.isBefore(calendar.events.last().start)) shouldBe true

        val source = testRig.configureLongCalendar()
        // Check the filtered list before the widget applies its separate size limit.
        settings.startOfTimeRange shouldBe rangeStart
        settings.endOfTimeRange shouldBe rangeEnd
        val allEntries = loadEntries(source)
        val events = allEntries.filterNot { it.event.eventId in recordedIds }
        events.map { it.entryDate } shouldBe expected.map { it.start }
        events.map { it.source.source }.distinct() shouldBe listOf(source.source)
        events.map { it.event.endDate } shouldBe expected.map { it.end }
        events.map { it.allDay } shouldBe expected.map { it.isAllDay }
        events.map { it.event.color } shouldBe expected.map { it.color }
        (events.map { it.event.color }.distinct().size > 1) shouldBe true
        (WidgetEntryClick.fromEntry(events.first()) is WidgetEntryClick.CalendarOccurrence) shouldBe true
        events.map { it.description } shouldBe expected.map { it.description }
        events.map { it.location } shouldBe expected.map { it.location }
        events.map { it.isAlarmActive } shouldBe expected.map { it.hasReminder }
        val recurring = expected.filter { it.recurrenceRule != null }
        val recurringEntries = events.filter { it.isRecurring }
        recurringEntries.map { it.entryDate } shouldBe recurring.map { it.start }
        recurringEntries.map { it.event.eventId } shouldBe recurring.map { it.id }
        recurringEntries.map { it.title } shouldBe recurring.map { it.title }
        recurringEntries.map { it.event.eventId }.distinct().size shouldBe 2
    }

    @Test
    fun preservesRecordedEventDetails() {
        val source = testRig.configureLongCalendar()
        val allEntries = loadEntries(source)
        val recorded = allEntries.filter { it.event.eventId in recordedIds }
        recorded.map { it.event.eventId } shouldBe recordedIds
        recorded.map { it.title } shouldBe listOf(
            "a Today's event at midnight",
            "Today's event at 4AM",
            "Today's event at 8:05",
            "Today's event later at 9:05PM",
            "Test event that is a recurring all day event and has a reminder",
        )
        recorded.map { Minutes.minutesBetween(it.event.startDate, it.event.endDate).minutes } shouldBe
            listOf(60, 5, 15, 60, 1440)
        recorded.map { it.color } shouldBe listOf(-6644481, -6644481, -6644481, -6644481, -8722497)
        recorded.all { it.isAlarmActive } shouldBe true
        recorded.last().allDay shouldBe true
        recorded.last().isRecurring shouldBe true
        recorded.last().location shouldBe "Secret cafe, Rhodyho, 4220 Bardejov, Slovakia"
    }

    @Test
    fun keepsAllDayAndTimedEventsInDailyOrder() {
        val calendar = FakeCalendar.current()
        val today = calendar.today
        val source = testRig.configureLongCalendar()
        val allEntries = loadEntries(source)
        val events = allEntries.filterNot { it.event.eventId in recordedIds }
        val durations = events.filterNot { it.allDay }.map { Minutes.minutesBetween(it.entryDate, it.event.endDate).minutes }
        durations.min() shouldBe 15
        durations.max() shouldBe 180
        (durations.distinct().size > 2) shouldBe true
        events.filter { it.allDay }.forEach { entry ->
            entry.entryDate shouldBe entry.entryDay
            entry.event.endDate shouldBe entry.entryDay.plusDays(1)
        }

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
    }
}
