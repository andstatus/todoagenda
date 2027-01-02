package org.andstatus.todoagenda.task

import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.prefs.TaskScheduling
import org.andstatus.todoagenda.task.Priority.Companion.priority
import org.andstatus.todoagenda.testsupport.BaseWidgetTest

class TaskOrderingTest : BaseWidgetTest() {
    @Test
    fun selectedDateComesBeforePriority() {
        val day = settings.clock.now().plusDays(1).withTimeAtStartOfDay()
        fun task(id: Long, title: String, startHour: Int, dueHour: Int, value: Int) =
            TaskEvent(
                eventSource = OrderedEventSource.EMPTY,
                eventId = id,
                title = title,
                startDate = day.plusHours(startHour),
                dueDate = day.plusHours(dueHour),
                priority = priority(value),
            )

        val tasks = listOf(
            task(1, "A", 10, 14, 0),
            task(2, "B", 10, 14, 9),
            task(3, "C", 10, 14, 5),
            task(4, "D", 10, 14, 1),
            task(5, "E", 9, 15, 0),
            task(6, "F", 11, 13, 1),
        )
        fun titles(scheduling: TaskScheduling): List<String> {
            val options = settings.copy(taskScheduling = scheduling)
            return tasks.map { TaskEntry.fromEvent(options, it) }.sorted().map { it.title }
        }

        titles(TaskScheduling.DATE_STARTED) shouldBe listOf("E", "D", "C", "B", "A", "F")
        titles(TaskScheduling.DATE_DUE) shouldBe listOf("F", "D", "C", "B", "A", "E")
    }
}
