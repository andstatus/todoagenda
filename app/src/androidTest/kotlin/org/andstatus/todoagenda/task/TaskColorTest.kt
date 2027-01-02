package org.andstatus.todoagenda.task

import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.testsupport.WidgetTestBase

/**
 * @author yvolk@yurivolkov.com
 */
class TaskColorTest : WidgetTestBase() {
    @Test
    fun taskListColorOverridesPriority() {
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.all_day_tasks)
        playResults("taskListColorOverridesPriority")
        val task = factory.widgetEntries.filterIsInstance<TaskEntry>().first { it.title == "Task at noon" }
        task.event.color shouldBe 0xFF607D8B.toInt()
    }

    @Test
    fun unsetListColorKeepsPriorityColor() {
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.multi_day_ongoing)
        playResults("unsetListColorKeepsPriorityColor")
        val task = factory.widgetEntries.filterIsInstance<TaskEntry>().first { it.title == "My first task for Sunday morning" }
        task.event.color shouldBe testRig.context.getColor(R.color.tasks_priority_low)
    }
}
