package org.andstatus.todoagenda

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.testsupport.BaseWidgetTest

/**
 * @author yvolk@yurivolkov.com
 */
class DefaultColorsEventsTest : BaseWidgetTest() {
    /**
     * [#327 Today's event color...](https://github.com/plusonelabs/calendar-widget/issues/327)
     * Updated results file to have an ongoing event also.
     * Default colors will be shown (no colors in the JSON file)
     */
    @Test
    fun testIssue327() {
        val method = "testIssue327"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.default_colors)
        playResults(method)
        withClue("Number of entries") {
            factory.widgetEntries.size shouldBe 14
        }
    }
}
