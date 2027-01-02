package org.andstatus.todoagenda.calendar

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.andstatus.todoagenda.provider.QueryRow
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.widget.WidgetEntry
import java.util.concurrent.TimeUnit
import java.util.stream.Collectors

/**
 * @author yvolk@yurivolkov.com
 */
class RecurringEventsTest : BaseWidgetTest() {
    private var eventId = 0

    /**
     * See [Issue 191](https://github.com/plusonelabs/calendar-widget/issues/191) and
     * [Issue 46](https://github.com/plusonelabs/calendar-widget/issues/46)
     */
    @Test
    fun closestInstanceSettingReducesRecurringEventsToOne() {
        generateEventInstances()
        withClue("Entries: " + factory.widgetEntries.size) {
            countCalendarEntries() shouldBe 15
        }
        testRig.settings =
            settings.copy(
                showOnlyClosestInstanceOfRecurringEvent = true,
            )
        generateEventInstances()
        withClue("Entries: " + factory.widgetEntries.size) {
            countCalendarEntries() shouldBe 1
        }
    }

    @Test
    fun closestInstancesWithDifferentEventIdsRemainSeparate() {
        val method = "closestInstancesWithDifferentEventIdsRemainSeparate"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.closest_event)
        playResults(method)
        withClue("SnaphotDate") {
            settings.clock.now().withTimeAtStartOfDay() shouldBe dateTime(2020, 2, 15)
        }
        val entries =
            factory.widgetEntries
                .stream()
                .filter { e: WidgetEntry -> e.title.startsWith("Test event 2 that") }
                .collect(Collectors.toList())
        withClue("Number of entries of the test event $entries") {
            entries.size shouldBe 2
        }
        withClue("Entries should have different IDs\n$entries\n") {
            (entries[1] as CalendarEntry).event.eventId shouldNotBe
                (entries[0] as CalendarEntry).event.eventId
        }
    }

    fun countCalendarEntries(): Int {
        var count = 0
        for (widgetEntry in factory.widgetEntries) {
            if (CalendarEntry::class.java.isAssignableFrom(widgetEntry.javaClass)) {
                count++
            }
        }
        return count
    }

    fun generateEventInstances() {
        testRig.clear()
        val date = settings.clock.now().withTimeAtStartOfDay()
        var millis = date.millis + TimeUnit.HOURS.toMillis(10)
        eventId++
        for (ind in 0..14) {
            millis += TimeUnit.DAYS.toMillis(1)
            testRig.addRow(
                QueryRow()
                    .setEventId(eventId)
                    .setTitle("Work each day")
                    .setBegin(millis)
                    .setEnd(millis + TimeUnit.HOURS.toMillis(9)),
            )
        }
        playResults(BaseWidgetTest.Companion.TAG)
    }
}
