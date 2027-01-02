package org.andstatus.todoagenda

import android.graphics.Color
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.SnapshotMode
import org.andstatus.todoagenda.prefs.TaskScheduling
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.provider.FakeTasks
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.task.TaskEvent
import org.andstatus.todoagenda.task.TaskStatus
import org.andstatus.todoagenda.task.astrid.AstridCloneTasksProvider

class FakeTasksTest : BaseWidgetTest() {
    private val type = EventProviderType.FAKE_TASKS

    @Test
    fun matchesOriginalRecordingBeforeAstridEncoding() {
        provider.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.filter_tasks_308_no_filters)
        provider.settings = settings.copy(filterModeIn = FilterMode.NO_FILTERING, snapshotModeIn = SnapshotMode.SNAPSHOT_TIME)
        val original = EventProviderType.DMFS_OPEN_TASKS.getEventProvider(settings)
        val taskProvider = original as AbstractTaskProvider
        val recorded = taskProvider.queryEvents()
        taskProvider.queryEvents().map { it.eventId } shouldBe recorded.map { it.eventId }
        val generated = FakeTasks.tasksFor(settings.clock.now())
        recorded.size shouldBe 16
        generated.map { it.id } shouldBe recorded.map { it.eventId }
        generated.zip(recorded).forEach { (actual, expected) ->
            actual.title shouldBe expected.title
            actual.start shouldBe expected.startDate
            actual.due shouldBe expected.dueDate
            actual.completed shouldBe (expected.status == TaskStatus.COMPLETED)
        }
    }

    @Test
    fun astridReadsTimedTasksAndUsesPriorityColors() {
        type.hasEventSources() shouldBe false
        val source = settings.availableEventSources.single { it.source.providerType == type }
        source.source.color shouldBe Color.TRANSPARENT
        settings.copy(proposedInstanceName = "Ordinary widget").availableEventSources
            .none { it.source.providerType == type } shouldBe true

        val colors = mapOf(
            0 to R.color.tasks_priority_none,
            1 to R.color.tasks_priority_high,
            5 to R.color.tasks_priority_medium,
            9 to R.color.tasks_priority_low,
        )
        val tasks = query(FilterMode.NO_FILTERING)
        val expected = FakeTasks.tasksFor(settings.clock.now()).associateBy { it.id }
        tasks.size shouldBe expected.size
        tasks.forEach { actual ->
            val task = expected.getValue(actual.eventId)
            actual.eventSource shouldBe source
            actual.title shouldBe task.title
            actual.priority shouldBe task.priority
            actual.color shouldBe provider.context.getColor(colors.getValue(task.priority.value))
            actual.status shouldBe if (task.completed) TaskStatus.COMPLETED else TaskStatus.NEEDS_ACTION
            actual.isAllDay shouldBe false
            actual.startDate shouldBe task.start?.plusSeconds(1)
            actual.dueDate shouldBe task.due?.plusSeconds(1)
        }
    }

    @Test
    fun normalAndDebugFiltersExcludeCompletedAndDistantTasks() {
        val expected = setOf(4L, 6L, 7L, 10L, 12L, 13L, 15L, 16L, 18L)
        query(FilterMode.NORMAL_FILTER).map { it.eventId }.toSet() shouldBe expected
        query(FilterMode.DEBUG_FILTER).map { it.eventId }.toSet() shouldBe expected
    }

    private fun query(mode: FilterMode): List<TaskEvent> {
        val querySettings = settings.copy(
            activeEventSourcesIn = settings.availableEventSources.filter { it.source.providerType == type },
            snapshotModeIn = SnapshotMode.LIVE_DATA,
            filterModeIn = mode,
            taskScheduling = TaskScheduling.DATE_DUE,
            eventRange = 30,
        )
        return (type.getEventProvider(querySettings) as AstridCloneTasksProvider).queryEvents()
    }
}
