package org.andstatus.todoagenda.task

import io.kotest.assertions.withClue
import io.kotest.common.KotestInternal
import io.kotest.core.names.TestNameBuilder
import io.kotest.core.spec.TestDefinition
import io.kotest.core.spec.TestDefinitionBuilder
import io.kotest.core.test.TestType
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.andstatus.todoagenda.layout.EventEntryLayout
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.TaskScheduling
import org.andstatus.todoagenda.prefs.TasksWithoutDates
import org.andstatus.todoagenda.testsupport.WidgetTestBase
import org.andstatus.todoagenda.widget.LastEntryType
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryPosition

/**
 * See https://github.com/andstatus/todoagenda/issues/4
 * @author yvolk@yurivolkov.com
 */
class TaskFilteringTest : WidgetTestBase() {
    private data class Case(
        val name: String,
        val taskScheduling: TaskScheduling,
        val taskWithoutDates: TasksWithoutDates,
        val filterMode: FilterMode,
        val expected: List<String>,
    )

    private val cases = listOf(
        Case(
            name = "dateDueNoFilters",
            taskScheduling = TaskScheduling.DATE_DUE,
            taskWithoutDates = TasksWithoutDates.END_OF_TODAY,
            filterMode = FilterMode.NO_FILTERING,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task11 ",
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "a Today's event at midnight",
                "Today's event at 4AM",
                "Today's event at 8:05",
                "task3 ",
                "Today's event later at 9:05PM",
                "task1 ",
                "task10 ",
                "task9 ",
                "",
                "task6 ",
                "task7 ",
                "task12 ",
                "",
                "Test event that",
                "",
                "task17 ",
                "",
                "task16 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task14 ",
                "task8 ",
                "task4 ",
                "task2 ",
                "task15 ",
            ),
        ),
        // T1 at https://github.com/andstatus/todoagenda/issues/4#issue-551945909
        Case(
            name = "dateDueEndOfList",
            taskScheduling = TaskScheduling.DATE_DUE,
            taskWithoutDates = TasksWithoutDates.END_OF_LIST,
            filterMode = FilterMode.NO_FILTERING,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task11 ",
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "a Today's event at midnight",
                "Today's event at 4AM",
                "Today's event at 8:05",
                "task3 ",
                "Today's event later at 9:05PM",
                "task1 ",
                "",
                "task6 ",
                "task7 ",
                "task12 ",
                "",
                "Test event that",
                "",
                "task17 ",
                "",
                "task16 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task14 ",
                "task8 ",
                "task4 ",
                "task2 ",
                "task15 ",
                "task10 ",
                "task9 ",
            ),
        ),
        Case(
            name = "dateDueFiltered",
            taskScheduling = TaskScheduling.DATE_DUE,
            taskWithoutDates = TasksWithoutDates.END_OF_TODAY,
            filterMode = FilterMode.DEBUG_FILTER,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "a Today's event at midnight",
                "Today's event at 4AM",
                "Today's event at 8:05",
                "task3 ",
                "Today's event later at 9:05PM",
                "task1 ",
                "task10 ",
                "",
                "task12 ",
                "",
                "Test event that",
                "",
                "task17 ",
                "",
                "task16 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task8 ",
                "task2 ",
            ),
        ),
        Case(
            name = "dateDueFilteredHideNoDates",
            taskScheduling = TaskScheduling.DATE_DUE,
            taskWithoutDates = TasksWithoutDates.HIDE,
            filterMode = FilterMode.DEBUG_FILTER,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "a Today's event at midnight",
                "Today's event at 4AM",
                "Today's event at 8:05",
                "task3 ",
                "Today's event later at 9:05PM",
                "task1 ",
                "",
                "task12 ",
                "",
                "Test event that",
                "",
                "task17 ",
                "",
                "task16 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task8 ",
                "task2 ",
            ),
        ),
        Case(
            name = "dateStartedNoFilters",
            taskScheduling = TaskScheduling.DATE_STARTED,
            taskWithoutDates = TasksWithoutDates.END_OF_TODAY,
            filterMode = FilterMode.NO_FILTERING,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task11 ",
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "task3 ",
                "task1 ",
                "task6 ",
                "task16 ",
                "task4 ",
                "task2 ",
                "a Today's event at midnight",
                "Today's event at 4AM",
                "task12 ",
                "task7 ",
                "Today's event at 8:05",
                "Today's event later at 9:05PM",
                "task10 ",
                "task9 ",
                "",
                "Test event that",
                "",
                "task8 ",
                "",
                "task17 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task14 ",
                "task15 ",
            ),
        ),
        // T2 at https://github.com/andstatus/todoagenda/issues/4#issue-551945909
        Case(
            name = "dateStartedEndOfList",
            taskScheduling = TaskScheduling.DATE_STARTED,
            taskWithoutDates = TasksWithoutDates.END_OF_LIST,
            filterMode = FilterMode.NO_FILTERING,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task11 ",
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "task3 ",
                "task1 ",
                "task6 ",
                "task16 ",
                "task4 ",
                "task2 ",
                "a Today's event at midnight",
                "Today's event at 4AM",
                "task12 ",
                "task7 ",
                "Today's event at 8:05",
                "Today's event later at 9:05PM",
                "",
                "Test event that",
                "",
                "task8 ",
                "",
                "task17 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task14 ",
                "task15 ",
                "task10 ",
                "task9 ",
            ),
        ),
        Case(
            name = "dateStartedHideNoDates",
            taskScheduling = TaskScheduling.DATE_STARTED,
            taskWithoutDates = TasksWithoutDates.HIDE,
            filterMode = FilterMode.NO_FILTERING,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task11 ",
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "task3 ",
                "task1 ",
                "task6 ",
                "task16 ",
                "task4 ",
                "task2 ",
                "a Today's event at midnight",
                "Today's event at 4AM",
                "task12 ",
                "task7 ",
                "Today's event at 8:05",
                "Today's event later at 9:05PM",
                "",
                "Test event that",
                "",
                "task8 ",
                "",
                "task17 ",
                WidgetEntryPosition.END_OF_LIST_HEADER.value,
                "task14 ",
                "task15 ",
            ),
        ),
        Case(
            name = "dateStartedFiltered",
            taskScheduling = TaskScheduling.DATE_STARTED,
            taskWithoutDates = TasksWithoutDates.END_OF_TODAY,
            filterMode = FilterMode.DEBUG_FILTER,
            expected = listOf(
                WidgetEntryPosition.DAY_HEADER.value,
                "task5 ",
                WidgetEntryPosition.DAY_HEADER.value,
                "task3 ",
                "task1 ",
                "task16 ",
                "task4 ",
                "task2 ",
                "a Today's event at midnight",
                "Today's event at 4AM",
                "task12 ",
                "Today's event at 8:05",
                "Today's event later at 9:05PM",
                "task10 ",
                "",
                "Test event that",
                "",
                "task8 ",
                "",
                "task17 ",
            ),
        ),
    )

    @OptIn(KotestInternal::class)
    override fun tests(): List<TestDefinition> =
        super.tests() + cases.map { case ->
            val name = TestNameBuilder.builder(case.name).build()
            TestDefinitionBuilder.builder(name, TestType.Test).build { checkFiltering(case) }
        }

    private fun checkFiltering(case: Case) {
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.filter_tasks_308_no_filters)
        val base = settings.copy(
            taskScheduling = case.taskScheduling,
            taskWithoutDates = case.taskWithoutDates,
            filterModeIn = case.filterMode,
            showCurrentTimeLine = false,
        )
        for (layout in listOf(base.eventEntryLayout, EventEntryLayout.ONE_LINE)) {
            testRig.settings = base.copy(eventEntryLayout = layout)
            playResults(case.name)
            val entries = factory.widgetEntries
            case.expected.forEachIndexed { index, expected ->
                withClue("layout=$layout, index=$index") {
                    when (val position = WidgetEntryPosition.fromValue(expected)) {
                        WidgetEntryPosition.UNKNOWN -> entries[index].title shouldStartWith expected
                        else -> entries[index].entryPosition shouldBe position
                    }
                }
            }
        }
    }

    @Test
    fun hidingUndatedTasksRemovesEndOfListEntries() {
        val method = "hidingUndatedTasksRemovesEndOfListEntries"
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

    /** https://github.com/andstatus/todoagenda/issues/102 */
    @Test
    fun tomorrowsTasksAreExcludedFromTodaysRange() {
        val method = "tomorrowsTasksAreExcludedFromTodaysRange"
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
