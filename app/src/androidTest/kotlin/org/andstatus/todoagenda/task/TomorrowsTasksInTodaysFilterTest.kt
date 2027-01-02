package org.andstatus.todoagenda.task

import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.widget.LastEntryType

/**
 * @author yvolk@yurivolkov.com
 * https://github.com/andstatus/todoagenda/issues/102
 */
class TomorrowsTasksInTodaysFilterTest : BaseWidgetTest() {
    @Test
    fun testIssue102() {
        val method = "testIssue102"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.tomorrows_tasks_one_week)
        playResults(method)
        assertLastEntry(12, LastEntryType.END_OF_LIST)
        testRig.settings =
            settings.copy(
                eventRange = InstanceSettings.EVENT_RANGE_TODAY,
            )
        playResults(method)
        assertLastEntry(0, LastEntryType.NO_EVENTS)
        testRig.settings =
            settings.copy(
                eventRange = InstanceSettings.EVENT_RANGE_TODAY_AND_TOMORROW,
            )
        playResults(method)
        assertLastEntry(9, LastEntryType.END_OF_LIST)
    }
}
