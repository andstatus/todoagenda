package org.andstatus.todoagenda.task.dmfs

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Intent
import android.database.Cursor
import androidx.core.database.getIntOrNull
import androidx.core.database.getStringOrNull
import io.vavr.control.Try
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.task.Priority.Companion.priority
import org.andstatus.todoagenda.task.TaskEvent
import org.andstatus.todoagenda.task.TaskStatus
import org.andstatus.todoagenda.task.dmfs.DmfsOpenTasksContract.TaskLists
import org.andstatus.todoagenda.task.dmfs.DmfsOpenTasksContract.Tasks
import org.andstatus.todoagenda.util.IntentUtil

class DmfsOpenTasksProvider(
    type: EventProviderType,
    settings: InstanceSettings,
) : AbstractTaskProvider(type, settings) {
    override val addEventIntent: Intent
        get() = Intent(ADD_TASK_INTENT)

    override fun newViewEventIntent(eventId: Long): Intent {
        return IntentUtil.newViewIntent()
            .setData(ContentUris.withAppendedId(Tasks.PROVIDER_URI, eventId))
    }

    override fun EventQuery.queryTasks(): List<TaskEvent> = readTasks(
        uri = Tasks.PROVIDER_URI,
        projection = arrayOf(
            Tasks.COLUMN_LIST_ID,
            Tasks.COLUMN_ID,
            Tasks.COLUMN_TITLE,
            Tasks.COLUMN_DUE_DATE,
            Tasks.COLUMN_START_DATE,
            Tasks.COLUMN_PRIORITY,
            Tasks.COLUMN_IS_ALLDAY,
            Tasks.COLUMN_COLOR,
            Tasks.COLUMN_STATUS,
        ),
        listIdColumn = Tasks.COLUMN_LIST_ID,
        selection = if (filterMode == FilterMode.NORMAL_FILTER) {
            "${Tasks.COLUMN_STATUS} != ${Tasks.STATUS_COMPLETED} AND " +
                "( ${Tasks.COLUMN_START_DATE} <= ${endOfTimeRange.millis} OR ${Tasks.COLUMN_START_DATE} IS NULL )"
        } else null,
    )

    @SuppressLint("Range")
    override fun newTask(cursor: Cursor): TaskEvent {
        val allDayEventIdx = cursor.getColumnIndex(Tasks.COLUMN_IS_ALLDAY)
        return TaskEvent.fromMillis(
            eventSource = settings.getActiveEventSource(
                type,
                cursor.getInt(cursor.getColumnIndex(Tasks.COLUMN_LIST_ID)),
            ),
            eventId = cursor.getLong(cursor.getColumnIndex(Tasks.COLUMN_ID)),
            title = cursor.getStringOrNull(cursor.getColumnIndex(Tasks.COLUMN_TITLE)) ?: "",
            timeZone = settings.timeZone,
            startMillis = cursor.positiveLongOrNull(Tasks.COLUMN_START_DATE),
            dueMillis = cursor.positiveLongOrNull(Tasks.COLUMN_DUE_DATE),
            priority = priority(cursor.getIntOrNull(cursor.getColumnIndex(Tasks.COLUMN_PRIORITY))),
            isAllDay = !cursor.isNull(allDayEventIdx) && cursor.getInt(allDayEventIdx) != 0,
            color = getAsOpaque(cursor.getInt(cursor.getColumnIndex(Tasks.COLUMN_COLOR))),
            status = loadStatus(cursor),
        )
    }

    private fun loadStatus(cursor: Cursor): TaskStatus {
        val columnIndex = cursor.getColumnIndex(Tasks.COLUMN_STATUS)
        return if (columnIndex < 0) {
            TaskStatus.UNKNOWN
        } else {
            when (cursor.getInt(columnIndex)) {
                0 -> TaskStatus.NEEDS_ACTION
                1 -> TaskStatus.IN_PROGRESS
                2 -> TaskStatus.COMPLETED
                3 -> TaskStatus.CANCELLED
                else -> TaskStatus.UNKNOWN
            }
        }
    }

    @SuppressLint("Range")
    override fun fetchAvailableSources(): Try<List<EventSource>> =
        fetchSources(
            TaskLists.PROVIDER_URI,
            arrayOf(TaskLists.COLUMN_ID, TaskLists.COLUMN_NAME, TaskLists.COLUMN_COLOR, TaskLists.COLUMN_ACCOUNT_NAME),
        ) { cursor ->
            val id = cursor.getInt(cursor.getColumnIndex(TaskLists.COLUMN_ID))
            EventSource(
                providerType = type,
                id = id,
                title = cursor.getStringOrNull(cursor.getColumnIndex(TaskLists.COLUMN_NAME)),
                summary = cursor.getStringOrNull(cursor.getColumnIndex(TaskLists.COLUMN_ACCOUNT_NAME)),
                color = cursor.getInt(cursor.getColumnIndex(TaskLists.COLUMN_COLOR)),
                isAvailable = true,
            )
        }

    companion object {
        private val ADD_TASK_INTENT = IntentUtil.newIntent(Intent.ACTION_INSERT)
            .setDataAndType(Tasks.PROVIDER_URI, "vnd.android.cursor.dir/org.dmfs.tasks.tasks")
    }
}
