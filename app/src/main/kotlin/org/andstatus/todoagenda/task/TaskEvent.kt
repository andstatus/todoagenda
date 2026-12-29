package org.andstatus.todoagenda.task

import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.widget.WidgetEvent
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

class TaskEvent(
    override val eventSource: OrderedEventSource,
    override val eventId: Long,
    val title: String = "",
    val startDate: DateTime? = null,
    val dueDate: DateTime? = null,
    val priority: Priority = Priority.NONE,
    val isAllDay: Boolean = false,
    val color: Int = 0,
    val status: TaskStatus = TaskStatus.UNKNOWN,
) : WidgetEvent {
    fun hasStartDate(): Boolean = startDate != null

    fun hasDueDate(): Boolean = dueDate != null

    companion object {
        fun fromMillis(
            eventSource: OrderedEventSource,
            eventId: Long,
            title: String,
            timeZone: DateTimeZone,
            startMillis: Long?,
            dueMillis: Long?,
            priority: Priority = Priority.NONE,
            isAllDay: Boolean = false,
            color: Int,
            status: TaskStatus = TaskStatus.UNKNOWN,
        ): TaskEvent =
            TaskEvent(
                eventSource = eventSource,
                eventId = eventId,
                title = title,
                startDate = startMillis?.let { DateTime(it, timeZone) },
                dueDate = dueMillis?.let { DateTime(it, timeZone) },
                priority = priority,
                isAllDay = isAllDay,
                color = color,
                status = status,
            )
    }
}
