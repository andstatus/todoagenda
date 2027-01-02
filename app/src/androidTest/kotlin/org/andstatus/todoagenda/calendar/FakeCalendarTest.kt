package org.andstatus.todoagenda.calendar

import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.calendar.FakeCalendar.Companion.EVENTS_ON_EACH_SIDE
import org.andstatus.todoagenda.calendar.FakeCalendar.Companion.EVENTS_WITH_EACH_DETAIL
import org.junit.Test

class FakeCalendarTest {
    @Test
    fun sharesNineMonthsOfEventsOnEachSideOfToday() {
        val calendar = FakeCalendar.current()
        val today = calendar.today
        (FakeCalendar.current() === calendar) shouldBe true
        calendar.events.count { it.start.isBefore(calendar.snapshot) } shouldBe EVENTS_ON_EACH_SIDE
        calendar.events.count { it.start.isAfter(calendar.snapshot) } shouldBe EVENTS_ON_EACH_SIDE
        calendar.events.first().start.withTimeAtStartOfDay() shouldBe today.minusMonths(9)
        calendar.events.last().start.withTimeAtStartOfDay() shouldBe today.plusMonths(9)
    }

    @Test
    fun distributesDetailsAcrossGeneratedEvents() {
        val calendar = FakeCalendar.current()
        calendar.events.count { !it.description.isNullOrBlank() } shouldBe EVENTS_WITH_EACH_DETAIL
        calendar.events.count { !it.location.isNullOrBlank() } shouldBe EVENTS_WITH_EACH_DETAIL
        calendar.events.count { it.hasReminder } shouldBe EVENTS_WITH_EACH_DETAIL
    }

    @Test
    fun repeatsWeeklyAndMonthlyEventsAtTheirScheduledIntervals() {
        val calendar = FakeCalendar.current()
        val today = calendar.today
        val rangeStart = today.minusMonths(6)
        val rangeEnd = today.plusMonths(6).plusDays(1).minusMillis(1)
        val expected = calendar.events.filter { it.end.isAfter(rangeStart) && it.start.isBefore(rangeEnd) }
        val recurring = expected.filter { it.recurrenceRule != null }
        val weekly = recurring.filter { it.recurrenceRule?.startsWith("FREQ=WEEKLY") == true }
        val monthly = recurring.filter { it.recurrenceRule?.startsWith("FREQ=MONTHLY") == true }
        (weekly.size > 1) shouldBe true
        (monthly.size > 1) shouldBe true
        weekly.zipWithNext().forEach { (first, next) -> first.start.plusWeeks(1) shouldBe next.start }
        monthly.zipWithNext().forEach { (first, next) -> first.start.plusMonths(1) shouldBe next.start }
    }
}
