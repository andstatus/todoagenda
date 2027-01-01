package org.andstatus.todoagenda.task.astrid

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.text.TextUtils
import androidx.annotation.ColorRes
import androidx.core.database.getIntOrNull
import androidx.core.database.getStringOrNull
import io.vavr.control.Try
import org.andstatus.todoagenda.BuildConfig
import org.andstatus.todoagenda.MainActivity
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.task.Priority.Companion.priority
import org.andstatus.todoagenda.task.TaskEvent
import org.andstatus.todoagenda.task.TaskStatus
import org.andstatus.todoagenda.util.IntentUtil
import java.util.function.Function

class AstridCloneTasksProvider private constructor(
    type: EventProviderType, context: Context, widgetId: Int, private val taskSource: AstridCloneTaskSource
) : AbstractTaskProvider(type, context, widgetId) {
    override fun queryTasks(): List<TaskEvent> {
        myContentResolver.onQueryEvents()
        val where = whereClause
        return myContentResolver.foldEvents(
            TODOAGENDA_URI,
            null,
            where,
            null,
            null,
            ArrayList()
        ) { tasks: ArrayList<TaskEvent> ->
            Function { cursor: Cursor ->
                val task = newTask(cursor)
                if (matchedFilter(task)) {
                    tasks.add(task)
                }
                tasks
            }
        }
    }

    private val whereClause: String
        get() {
            val whereBuilder = StringBuilder()
            if (filterMode == FilterMode.NORMAL_FILTER) {
                whereBuilder
                    .append(TASKS_COLUMN_COMPLETED)
                    .append(EQUALS)
                    .append(0)
                    .append(AND)
                    .append(TASKS_COLUMN_START_DATE)
                    .append(LTE)
                    .append(mEndOfTimeRange.millis)
            }
            val taskLists: MutableSet<String> = HashSet()
            for (orderedSource in settings.getActiveEventSources(type)) {
                taskLists.add(orderedSource.source.id.toString())
            }
            if (taskLists.isNotEmpty()) {
                if (whereBuilder.isNotEmpty()) {
                    whereBuilder.append(AND)
                }
                whereBuilder
                    .append(taskSource.listColumnId)
                    .append(IN)
                    .append(OPEN_BRACKET)
                    .append(TextUtils.join(",", taskLists))
                    .append(CLOSING_BRACKET)
            }
            return whereBuilder.toString()
        }

    @SuppressLint("Range")
    private fun newTask(cursor: Cursor): TaskEvent {
        val dueMillisRaw = getPositiveLongOrNull(cursor, TASKS_COLUMN_DUE_DATE)
        val importance = cursor.getIntOrNull(cursor.getColumnIndex(TASKS_COLUMN_IMPORTANCE))
        val listColor = cursor.getColumnIndex(taskSource.listColumnListColor)
            .takeIf { it >= 0 }
            ?.let { cursor.getIntOrNull(it) }
            ?.takeIf { it != 0 }
        return TaskEvent.fromMillis(
            eventSource = settings.getActiveEventSource(
                type,
                cursor.getInt(cursor.getColumnIndex(taskSource.listColumnId)),
            ),
            eventId = cursor.getLong(cursor.getColumnIndex(TASKS_COLUMN_ID)),
            title = cursor.getStringOrNull(cursor.getColumnIndex(TASKS_COLUMN_TITLE)) ?: "",
            timeZone = settings.timeZone,
            startMillis = getPositiveLongOrNull(cursor, TASKS_COLUMN_START_DATE),
            dueMillis = taskSource.toDueMillis(dueMillisRaw, settings.timeZone),
            priority = astridPriority(importance),
            isAllDay = taskSource.isAllDay(dueMillisRaw),
            color = getAsOpaque(listColor ?: context.getColor(priorityToColor(importance))),
            status = when {
                cursor.getColumnIndex(TASKS_COLUMN_COMPLETED) < 0 -> TaskStatus.UNKNOWN
                getPositiveLongOrNull(cursor, TASKS_COLUMN_COMPLETED) != null -> TaskStatus.COMPLETED
                else -> TaskStatus.NEEDS_ACTION
            },
        )
    }

    // Use the same iCalendar values as Tasks.org for high, medium and low.
    private fun astridPriority(importance: Int?) =
        when (importance) {
            0 -> priority(1)
            1 -> priority(5)
            2 -> priority(9)
            else -> priority(0)
        }

    @ColorRes
    private fun priorityToColor(importance: Int?): Int =
        when (importance) {
            0 -> R.color.tasks_priority_high
            1 -> R.color.tasks_priority_medium
            2 -> R.color.tasks_priority_low
            else -> R.color.tasks_priority_none
        }

    override fun fetchAvailableSources(): Try<MutableList<EventSource>> {
        return myContentResolver.foldAvailableSources(
            taskSource.listUri, null, ArrayList()
        ) { eventSources: MutableList<EventSource> -> loadList(eventSources) }
    }

    @SuppressLint("Range")
    private fun loadList(eventSources: MutableList<EventSource>): (Cursor) -> MutableList<EventSource> {
        return { cursor: Cursor ->
            val indSummary = cursor.getColumnIndex(taskSource.listColumnAccount)
            val source = EventSource(
                type,
                cursor.getInt(cursor.getColumnIndex(taskSource.listColumnId)),
                cursor.getStringOrNull(cursor.getColumnIndex(taskSource.listColumnTitle)),
                if (indSummary >= 0) cursor.getStringOrNull(indSummary) else null,
                cursor.getInt(cursor.getColumnIndex(taskSource.listColumnListColor)),
                true
            )
            eventSources.add(source)
            eventSources
        }
    }

    override fun newViewEventIntent(eventId: Long): Intent {
        if (type == EventProviderType.FAKE_TASKS) return MainActivity.intentToConfigure(context, widgetId)
        return IntentUtil.newViewIntent()
            .setData(ContentUris.withAppendedId(TASKS_URI, eventId))
    }

    override val addEventIntent: Intent
        get() = if (type == EventProviderType.FAKE_TASKS) MainActivity.intentToConfigure(context, widgetId) else ADD_TASK_INTENT

    companion object {
        const val AUTHORITY = BuildConfig.ORG_TASKS_AUTHORITY
        const val PERMISSION = "$AUTHORITY.permission.READ_TASKS"
        private const val CONTENT_URI_STRING = "content://$AUTHORITY"
        private val TASKS_URI = Uri.parse("$CONTENT_URI_STRING/tasks")
        val TASKS_LISTS_URI: Uri = Uri.parse("$CONTENT_URI_STRING/lists")
        val GOOGLE_LISTS_URI: Uri = Uri.parse("$CONTENT_URI_STRING/google_lists")
        private val TODOAGENDA_URI: Uri = Uri.parse("$CONTENT_URI_STRING/todoagenda")
        private val ADD_TASK_INTENT = IntentUtil.newViewIntent()
            .setData(ContentUris.withAppendedId(TASKS_URI, 0))
        internal const val TASKS_COLUMN_ID = "_id"
        internal const val TASKS_COLUMN_TITLE = "title"
        internal const val TASKS_COLUMN_DUE_DATE = "dueDate"
        internal const val TASKS_COLUMN_START_DATE = "hideUntil"
        internal const val TASKS_COLUMN_IMPORTANCE = "importance"
        internal const val TASKS_COLUMN_COMPLETED = "completed"

        fun newTasksProvider(type: EventProviderType, context: Context, widgetId: Int): AstridCloneTasksProvider {
            return AstridCloneTasksProvider(type, context, widgetId, AstridCloneTaskSource.ASTRID_TASKS)
        }

        fun newGoogleTasksProvider(
            type: EventProviderType,
            context: Context,
            widgetId: Int
        ): AstridCloneTasksProvider {
            return AstridCloneTasksProvider(type, context, widgetId, AstridCloneTaskSource.GOOGLE_TASKS)
        }
    }
}
