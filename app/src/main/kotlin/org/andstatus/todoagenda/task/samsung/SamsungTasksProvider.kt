package org.andstatus.todoagenda.task.samsung

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Intent
import android.database.Cursor
import android.provider.CalendarContract
import androidx.core.database.getStringOrNull
import io.vavr.control.Try
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.task.TaskEvent
import org.andstatus.todoagenda.task.samsung.SamsungTasksContract.TaskLists
import org.andstatus.todoagenda.task.samsung.SamsungTasksContract.Tasks
import org.andstatus.todoagenda.util.IntentUtil

class SamsungTasksProvider(
    type: EventProviderType,
    settings: InstanceSettings,
) : AbstractTaskProvider(type, settings) {
    override val addEventIntent: Intent
        get() = Intent(ADD_TASK_INTENT)

    override fun newViewEventIntent(eventId: Long): Intent =
        IntentUtil
            .newViewIntent()
            .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId))
            .putExtra(SamsungTasksContract.INTENT_EXTRA_TASK, true)
            .putExtra(SamsungTasksContract.INTENT_EXTRA_SELECTED, eventId)
            .putExtra(SamsungTasksContract.INTENT_EXTRA_ACTION_VIEW_FOCUS, 0)
            .putExtra(SamsungTasksContract.INTENT_EXTRA_DETAIL_MODE, true)
            .putExtra(SamsungTasksContract.INTENT_EXTRA_LAUNCH_FROM_WIDGET, true)

    override fun EventQuery.queryTasks(): List<TaskEvent> = readTasks(
        uri = Tasks.PROVIDER_URI,
        projection = arrayOf(
            Tasks.COLUMN_ID,
            Tasks.COLUMN_TITLE,
            Tasks.COLUMN_DUE_DATE,
            Tasks.COLUMN_COLOR,
            Tasks.COLUMN_LIST_ID,
        ),
        listIdColumn = Tasks.COLUMN_LIST_ID,
        selection = if (filterMode == FilterMode.NORMAL_FILTER) {
            "${Tasks.COLUMN_DELETED} = 0 AND ${Tasks.COLUMN_COMPLETE} = 0"
        } else {
            "${Tasks.COLUMN_DELETED} = 0"
        },
    )

    @SuppressLint("Range")
    override fun newTask(cursor: Cursor): TaskEvent {
        val listId = cursor.getInt(cursor.getColumnIndex(Tasks.COLUMN_LIST_ID))
        return TaskEvent.fromMillis(
            eventSource = settings.getActiveEventSource(type, listId),
            eventId = cursor.getLong(cursor.getColumnIndex(Tasks.COLUMN_ID)),
            title = cursor.getStringOrNull(cursor.getColumnIndex(Tasks.COLUMN_TITLE)) ?: "",
            timeZone = settings.timeZone,
            startMillis = null,
            dueMillis = cursor.positiveLongOrNull(Tasks.COLUMN_DUE_DATE),
            color = getColor(cursor, cursor.getColumnIndex(Tasks.COLUMN_COLOR), listId),
        )
    }

    private fun getColor(
        cursor: Cursor,
        colorIdx: Int,
        accountId: Int,
    ): Int =
        if (!cursor.isNull(colorIdx)) {
            getAsOpaque(cursor.getInt(colorIdx))
        } else {
            val fixedColors = context.resources.getIntArray(R.array.task_list_colors)
            val arrayIdx = accountId % fixedColors.size
            fixedColors[arrayIdx]
        }

    @SuppressLint("Range")
    override fun fetchAvailableSources(): Try<List<EventSource>> =
        fetchSources(
            TaskLists.PROVIDER_URI,
            arrayOf(TaskLists.COLUMN_ID, TaskLists.COLUMN_NAME, TaskLists.COLUMN_COLOR),
        ) { cursor ->
            val id = cursor.getInt(cursor.getColumnIndex(TaskLists.COLUMN_ID))
            EventSource(
                providerType = type,
                id = id,
                title = context.getString(R.string.task_source_samsung),
                summary = cursor.getStringOrNull(cursor.getColumnIndex(TaskLists.COLUMN_NAME)),
                color = getColor(cursor, cursor.getColumnIndex(TaskLists.COLUMN_COLOR), id),
                isAvailable = true,
            )
        }

    companion object {
        // TODO: Check if the below Intent is correct
        private val ADD_TASK_INTENT =
            IntentUtil
                .newViewIntent()
                .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, 0))
    }
}
