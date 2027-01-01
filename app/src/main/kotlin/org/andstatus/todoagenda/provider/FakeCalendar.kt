package org.andstatus.todoagenda.provider

import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.joda.time.Days
import org.joda.time.LocalDate
import org.joda.time.Minutes
import kotlin.random.Random

/** A reproducible nine-month calendar on either side of the given UTC date. */
internal class FakeCalendar private constructor(private val date: LocalDate) {
    val today: DateTime = date.toDateTimeAtStartOfDay(DateTimeZone.UTC)
    val snapshot: DateTime = today.plusHours(12)
    private val pastDays = Days.daysBetween(today.minusMonths(MONTHS_ON_EACH_SIDE), today).days
    private val futureDays = Days.daysBetween(today, today.plusMonths(MONTHS_ON_EACH_SIDE)).days
    val events: List<Event> = generateEvents()

    data class Event(
        val id: Long,
        val title: String,
        val start: DateTime,
        val end: DateTime,
        val isAllDay: Boolean,
        val color: Int,
        val description: String?,
        val location: String?,
        val hasReminder: Boolean,
        val recurrenceRule: String?,
    )

    // The five occurrences from filter_tasks_308_no_filters, relative to the same local day as FakeTasks.
    fun eventsFor(now: DateTime): List<Event> {
        // Place recorded IDs after the generated events and their two recurring series.
        val idOffset = 2L * EVENTS_ON_EACH_SIDE + 2
        fun timed(id: Long, title: String, hour: Int, minute: Int, duration: Int): Event {
            val start = now.withTime(hour, minute, 0, 0)
            return Event(
                idOffset + id, title, start, start.plusMinutes(duration), false, -6644481,
                description = null, location = "", hasReminder = true, recurrenceRule = null,
            )
        }

        // CalendarContract stores all-day dates at midnight UTC.
        val allDay = now.toLocalDate().plusDays(2).toDateTimeAtStartOfDay(DateTimeZone.UTC)
        val recorded = listOf(
            timed(578, "a Today's event at midnight", 0, 0, 60),
            timed(577, "Today's event at 4AM", 4, 0, 5),
            timed(575, "Today's event at 8:05", 8, 5, 15),
            timed(576, "Today's event later at 9:05PM", 21, 5, 60),
            Event(
                id = idOffset + 525,
                title = "Test event that is a recurring all day event and has a reminder",
                start = allDay,
                end = allDay.plusDays(1),
                isAllDay = true,
                color = -8722497,
                description = null,
                location = "Secret cafe, Rhodyho, 4220 Bardejov, Slovakia",
                hasReminder = true,
                recurrenceRule = "FREQ=MONTHLY;WKST=SU",
            ),
        )
        return (events + recorded).sortedBy(Event::start)
    }

    private fun generateEvents(): List<Event> {
        val yesterdayTimes = listOf(6 * 60 + 30, 9 * 60 + 45, 13 * 60 + 20, 17 * 60 + 10, 21 * 60 + 40)
        val todayTimes = listOf(6 * 60 + 15, 9 * 60, 11 * 60 + 5, 13 * 60 + 15, 17 * 60 + 30, 21 * 60)
        val tomorrowTimes = listOf(7 * 60 + 5, 10 * 60 + 30, 14 * 60 + 25, 18 * 60 + 20, 22 * 60 + 10)
        val todayPastCount = todayTimes.count { it < 12 * 60 }
        val random = Random(today.millis)
        val recurring = recurringEvents(today, pastDays, futureDays)
        val recurringByDay = recurring.keys.groupingBy { it.withTimeAtStartOfDay() }.eachCount()
        val recurringPastCount = recurring.keys.count { it.isBefore(today) }
        val ordinaryStarts = buildList {
            addAll(
                scatterEvents(
                    (pastDays downTo 2).map { today.minusDays(it) },
                    EVENTS_ON_EACH_SIDE - yesterdayTimes.size - todayPastCount - recurringPastCount,
                    today.minusMonths(MONTHS_ON_EACH_SIDE),
                    recurringByDay,
                    random,
                )
            )
            addAll(yesterdayTimes.map { today.minusDays(1).plusMinutes(it) })
            addAll(todayTimes.map(today::plusMinutes))
            addAll(tomorrowTimes.map { today.plusDays(1).plusMinutes(it) })
            addAll(
                scatterEvents(
                    (2..futureDays).map { today.plusDays(it) },
                    EVENTS_ON_EACH_SIDE - tomorrowTimes.size - (todayTimes.size - todayPastCount) -
                        (recurring.size - recurringPastCount),
                    today.plusMonths(MONTHS_ON_EACH_SIDE),
                    recurringByDay,
                    random,
                    lastDayEndHour = 12,
                )
            )
        }

        // Pick each field independently while keeping the date-based fixture reproducible.
        val descriptions = ordinaryStarts.shuffled(random).take(EVENTS_WITH_EACH_DETAIL).toSet()
        val locations = ordinaryStarts.shuffled(random).take(EVENTS_WITH_EACH_DETAIL).toSet()
        val reminders = ordinaryStarts.shuffled(random).take(EVENTS_WITH_EACH_DETAIL).toSet()
        // Make at most one all-day event per date by moving its first ordinary event
        // to midnight. The number of events and their chronological names stay stable.
        val allDayStarts = ordinaryStarts.groupBy { it.withTimeAtStartOfDay() }
            .filterKeys { it == today || random.nextInt(6) == 0 }
            .values.map { it.first() }.toSet()
        var pastNumber = ordinaryStarts.count { it.isBefore(today) }
        var todayNumber = 0
        var futureNumber = 0
        val tomorrow = today.plusDays(1)
        return (ordinaryStarts + recurring.keys).sorted().mapIndexed { index, start ->
            val occurrence = recurring[start]
            val title = when {
                occurrence != null -> occurrence.title
                start.isBefore(today) -> "Past event #${pastNumber--}"
                start.isBefore(tomorrow) -> "Today's event #${++todayNumber}"
                else -> "Future event #${++futureNumber}"
            }
            val isAllDay = start in allDayStarts
            val midnight = start.withTimeAtStartOfDay().plusDays(1)
            val end = when {
                isAllDay -> midnight
                occurrence != null -> start.plusMinutes(occurrence.durationMinutes)
                // Leave a visible overlap at noon with today's 11:05 event.
                start == today.plusHours(9) -> start.plusHours(3)
                start == today.plusHours(11).plusMinutes(5) -> start.plusMinutes(15)
                else -> {
                    val available = Minutes.minutesBetween(start, midnight).minutes
                    val slots = minOf(180, available) / 15
                    start.plusMinutes(15 * random.nextInt(1, slots + 1))
                }
            }
            Event(
                id = (occurrence?.id ?: (index + 1)).toLong(),
                title = title,
                start = if (isAllDay) start.withTimeAtStartOfDay() else start,
                end = end,
                isAllDay = isAllDay,
                color = EVENT_COLORS[(occurrence?.id ?: index) % EVENT_COLORS.size],
                description = if (start in descriptions) "Agenda for $title. Bring notes for the discussion." else null,
                location = if (start in locations) "Meeting room ${index % 12 + 1}" else null,
                hasReminder = start in reminders,
                recurrenceRule = occurrence?.rule,
            )
        }.sortedBy(Event::start)
    }

    private data class Occurrence(val id: Int, val title: String, val rule: String, val durationMinutes: Int)

    private fun recurringEvents(today: DateTime, pastDays: Int, futureDays: Int): Map<DateTime, Occurrence> {
        val weekly = (-pastDays..futureDays)
            .filter { (it - 2) % 7 == 0 }
            .map { today.plusDays(it).plusHours(10).plusMinutes(7) }
        val monthlyDay = today.plusDays(5).dayOfMonth.coerceAtMost(28)
        val monthly = (-MONTHS_ON_EACH_SIDE..MONTHS_ON_EACH_SIDE)
            .map { today.withDayOfMonth(monthlyDay).plusMonths(it).plusHours(11).plusMinutes(11) }
            .filter { !it.isBefore(today.minusDays(pastDays)) && it.isBefore(today.plusDays(futureDays + 1)) }

        fun series(
            starts: List<DateTime>,
            id: Int,
            label: String,
            frequency: String,
            durationMinutes: Int,
        ): Map<DateTime, Occurrence> =
            starts.mapIndexed { index, start ->
                start to Occurrence(
                    id,
                    "$label #${index + 1}/${starts.size}",
                    "FREQ=$frequency;COUNT=${starts.size}",
                    durationMinutes,
                )
            }.toMap()

        return series(weekly, 2 * EVENTS_ON_EACH_SIDE + 1, "Weekly event", "WEEKLY", 60) +
            series(monthly, 2 * EVENTS_ON_EACH_SIDE + 2, "Monthly event", "MONTHLY", 90)
    }

    private fun scatterEvents(
        days: List<DateTime>,
        eventCount: Int,
        boundary: DateTime,
        recurringByDay: Map<DateTime, Int>,
        random: Random,
        lastDayEndHour: Int = 23,
    ): List<DateTime> {
        // Reserve one slot at the nine-month boundary, then sample the rest across all days.
        val slots = days.flatMap { day ->
            val reserved = recurringByDay.getOrDefault(day, 0) + if (day == boundary) 1 else 0
            List(MAX_EVENTS_PER_DAY - reserved) { day }
        }
        val counts = (slots.shuffled(random).take(eventCount - 1) + boundary).groupingBy { it }.eachCount()
        return days.flatMap { day ->
            val endHour = if (day == boundary) lastDayEndHour else 23
            val minutes = (6 * 60 until endHour * 60 step 15).shuffled(random)
            minutes.take(counts[day] ?: 0).sorted().map(day::plusMinutes)
        }
    }

    companion object {
        private var cached: FakeCalendar? = null

        @Synchronized
        fun current(): FakeCalendar {
            val date = LocalDate.now(DateTimeZone.UTC)
            return cached?.takeIf { it.date == date } ?: FakeCalendar(date).also { cached = it }
        }

        private const val MONTHS_ON_EACH_SIDE = 9
        const val CALENDAR_COLOR = 0xff1565c0.toInt()
        private val EVENT_COLORS = intArrayOf(
            CALENDAR_COLOR, 0xff2e7d32.toInt(), 0xffc62828.toInt(),
            0xff6a1b9a.toInt(), 0xffef6c00.toInt(), 0xff00838f.toInt(),
        )
        const val EVENTS_ON_EACH_SIDE = 1_000
        const val MAX_EVENTS_PER_DAY = 10
        const val EVENTS_WITH_EACH_DETAIL = 2 * EVENTS_ON_EACH_SIDE * 30 / 100
    }
}
