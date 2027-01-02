package org.andstatus.todoagenda.task

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.TasksWithoutDates
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryPosition

/**
 * @author yvolk@yurivolkov.com
 */
class RealTasksTest : BaseWidgetTest() {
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

    @Test
    fun testTasksWithoutStartAndDueDates() {
        val method = "testTasksWithoutStartAndDueDates"
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.real_tasks)
        playResults(method)
        withClue("No End of list entries although filters are off") {
            val hasEndOfList =
                factory.widgetEntries
                    .stream()
                    .anyMatch { entry: WidgetEntry -> entry.entryPosition == WidgetEntryPosition.END_OF_LIST }
            hasEndOfList shouldBe true
        }
        testRig.settings =
            settings.copy(
                filterModeIn = FilterMode.DEBUG_FILTER,
                taskWithoutDates = TasksWithoutDates.HIDE,
            )
        playResults(method)
        withClue("End of list entries although filters are on") {
            val hasEndOfList =
                factory.widgetEntries
                    .stream()
                    .anyMatch { entry: WidgetEntry -> entry.entryPosition == WidgetEntryPosition.END_OF_LIST }
            hasEndOfList shouldBe false
        }
    }
}
