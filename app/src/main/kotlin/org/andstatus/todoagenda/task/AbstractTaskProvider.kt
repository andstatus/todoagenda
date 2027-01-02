package org.andstatus.todoagenda.task

import android.content.Intent
import android.database.Cursor
import android.net.Uri
import org.andstatus.todoagenda.layout.EventEntryLayoutApplier
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.TaskScheduling
import org.andstatus.todoagenda.provider.EventProvider
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.widget.TaskEntry

abstract class AbstractTaskProvider(
    type: EventProviderType,
    settings: InstanceSettings,
) : EventProvider(type, settings) {
    abstract fun newViewEventIntent(eventId: Long): Intent

    override fun getVisualizer(layout: EventEntryLayoutApplier) = TaskVisualizer(this, layout)

    override fun queryEventEntries(): List<TaskEntry> = queryEvents().map { TaskEntry.fromEvent(settings, it) }

    fun queryEvents(): List<TaskEvent> {
        val query = EventQuery()
        return if (query.canQuery) query.queryTasks() else emptyList()
    }

    protected abstract fun EventQuery.queryTasks(): List<TaskEvent>

    protected abstract fun newTask(cursor: Cursor): TaskEvent

    protected fun EventQuery.readTasks(
        uri: Uri,
        projection: Array<String>?,
        listIdColumn: String,
        selection: String?,
    ): List<TaskEvent> {
        val lists = "$listIdColumn IN ( ${sourceIds.distinct().joinToString(",")} )"
        return resolver.foldEvents(
            uri = uri,
            projection = projection,
            selection = listOfNotNull(selection, lists).joinToString(" AND "),
            selectionArgs = null,
            sortOrder = null,
            identity = mutableListOf<TaskEvent>(),
        ) { tasks, cursor ->
            val task = newTask(cursor)
            if (matchesFilter(task)) tasks.add(task)
            tasks
        }
    }

    private fun EventQuery.matchesFilter(task: TaskEvent): Boolean {
        if (filterMode == FilterMode.NO_FILTERING) return true
        if (filterMode == FilterMode.DEBUG_FILTER) {
            if (task.status == TaskStatus.COMPLETED) return false
            if (task.startDate?.isAfter(endOfTimeRange) == true) return false
        }
        if (settings.taskScheduling == TaskScheduling.DATE_DUE && !task.hasStartDate() &&
            task.dueDate?.isAfter(endOfTimeRange) == true
        ) return false
        return matchesKeywords(task.title)
    }

    protected fun Cursor.positiveLongOrNull(name: String): Long? =
        columnIndexOrNull(name)?.let { getLong(it) }?.takeIf { it > 0 }
}
