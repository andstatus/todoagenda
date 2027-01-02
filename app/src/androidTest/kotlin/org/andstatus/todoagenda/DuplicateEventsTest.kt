package org.andstatus.todoagenda

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.testsupport.WidgetTestBase

/**
 * @author yvolk@yurivolkov.com
 */
class DuplicateEventsTest : WidgetTestBase() {
    /**
     * https://github.com/plusonelabs/calendar-widget/issues/354
     */
    @Test
    fun duplicateCalendarOccurrencesAreShownOnce() {
        val method = "duplicateCalendarOccurrencesAreShownOnce"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.duplicates)
        playResults(method)
        withClue("Number of entries") {
            factory.widgetEntries.size shouldBe 42
        }
        val entries = factory.widgetEntries.filterIsInstance<CalendarEntry>()
        // The recording contains two copies of each weekly occurrence.
        entries.filter { it.title == "R&C" }.map { it.entryDate } shouldBe listOf(
            dateTime(2019, 11, 30, 10),
            dateTime(2019, 12, 7, 10),
        )
        val occurrences = entries.map { Triple(it.title, it.entryDate, it.endDate) }
        occurrences.distinct().size shouldBe occurrences.size
    }
}
