package org.andstatus.todoagenda

import org.andstatus.todoagenda.testsupport.WidgetTestBase
import org.andstatus.todoagenda.widget.LastEntryType
import org.andstatus.todoagenda.widget.WidgetEntryPosition

/**
 * @author yvolk@yurivolkov.com
 */
class EndOfListHeaderTest : WidgetTestBase() {
    @Test
    fun endOfListHeaderPrecedesUndatedEntries() {
        val method = "endOfListHeaderPrecedesUndatedEntries"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.weird_day_header)
        testRig.settings = settings.copy(showCurrentTimeLine = false)
        playResults(method)
        assertPosition(0, WidgetEntryPosition.END_OF_LIST_HEADER)
        assertPosition(1, WidgetEntryPosition.END_OF_LIST)
        assertPosition(2, WidgetEntryPosition.END_OF_LIST)
        assertLastEntry(3, LastEntryType.END_OF_LIST)
    }
}
