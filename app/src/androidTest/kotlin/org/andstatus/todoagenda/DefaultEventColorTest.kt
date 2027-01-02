package org.andstatus.todoagenda

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.testsupport.BaseWidgetTest

/**
 * @author yvolk@yurivolkov.com
 */
class DefaultEventColorTest : BaseWidgetTest() {
    /**
     * [#327 Today's event color...](https://github.com/plusonelabs/calendar-widget/issues/327)
     * Updated results file to have an ongoing event also.
     */
    @Test
    fun ongoingEventUsesCalendarColorAndCustomColorsArePreserved() {
        val method = "ongoingEventUsesCalendarColorAndCustomColorsArePreserved"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.default_colors)
        playResults(method)
        withClue("Number of entries") {
            factory.widgetEntries.size shouldBe 14
        }
        val events = factory.widgetEntries.filterIsInstance<CalendarEntry>().map { it.event }
        val ongoing = events.single { it.title == "Ongoing event" }
        ongoing.isOngoing shouldBe true
        ongoing.color shouldBe 0xFF9A9CFF.toInt()
        ongoing.hasDefaultCalendarColor shouldBe true
        val custom = events.first { it.title == "Three days meeting with D" }
        custom.color shouldBe 0xFFFFB878.toInt()
        custom.hasDefaultCalendarColor shouldBe false
    }
}
