package org.andstatus.todoagenda.provider

import org.andstatus.todoagenda.task.Priority
import org.joda.time.DateTime
import org.joda.time.LocalTime

internal object FakeTasks {
    data class Task(
        val id: Long,
        val priority: Priority,
        val title: String,
        val start: DateTime?,
        val due: DateTime?,
        val completed: Boolean = false,
    )

    private val high = Priority.priority(1)
    private val medium = Priority.priority(5)
    private val low = Priority.priority(9)

    fun tasksFor(now: DateTime): List<Task> {
        val today = now.toLocalDate()
        fun at(days: Int, hour: Int, minute: Int): DateTime =
            today.plusDays(days).toDateTime(LocalTime(hour, minute), now.zone)

        return listOf(
            // filter_tasks_308_no_filters, relative to December 22, 2019 in Europe/Moscow.
            Task(8, low, "task14 starting in 39 days, and without due date (incomplete)", at(40, 10, 35), null),
            Task(9, medium, "task9 without start date and without due date (complete)", null, null, completed = true),
            Task(10, low, "task10 without start date and without due date (incomplete)", null, null),
            Task(18, medium, "task17 starting in 10 days, without due date (incomplete)", at(10, 13, 35), null),
            Task(
                3,
                medium,
                "task11 starting last month (after task5) and due last week (at the same time as task5) (complete)",
                at(-25, 13, 0),
                at(-7, 14, 0),
                completed = true,
            ),
            Task(4, high, "task5 starting last month and due last week (incomplete)", at(-27, 13, 0), at(-7, 14, 0)),
            Task(6, medium, "task3 without start date and due later today (incomplete)", null, at(0, 17, 45)),
            Task(7, high, "task1 starting last week and due later today at 10PM (incomplete)", at(-4, 18, 24), at(0, 22, 0)),
            Task(
                5,
                low,
                "task6 starting last month and due tomorrow at 8AM (complete)",
                at(-41, 10, 20),
                at(1, 8, 0),
                completed = true,
            ),
            Task(
                11,
                high,
                "task7 starting today at 8AM and due tomorrow at 9AM (complete)",
                at(0, 8, 0),
                at(1, 9, 0),
                completed = true,
            ),
            Task(12, Priority.NONE, "task12 starting today at 7AM and due tomorrow at 10AM (incomplete)", at(0, 7, 0), at(1, 10, 0)),
            Task(13, high, "task16 without start date and due in 20 days (incomplete)", null, at(20, 15, 0)),
            Task(15, medium, "task8 starting next week, due in 41 days (incomplete)", at(4, 11, 42), at(42, 12, 0)),
            Task(14, low, "task4 without start date and due in 42 days (incomplete)", null, at(43, 19, 5)),
            Task(16, low, "task2 starting last week and due in 43 days (incomplete)", at(-6, 10, 4), at(44, 19, 30)),
            Task(17, high, "task15 starting in 40 days, due in 45 days (incomplete)", at(41, 9, 0), at(46, 9, 0)),
        )
    }
}
