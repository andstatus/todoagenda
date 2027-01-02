package org.andstatus.todoagenda.task

import android.content.Context
import android.database.MatrixCursor
import android.graphics.Color
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.astrid.AstridCloneTaskSource
import org.andstatus.todoagenda.task.astrid.AstridCloneTasksProvider
import org.joda.time.DateTime

internal object FakeTasksSource {
    fun source(context: Context): EventSource = EventSource(
        EventProviderType.FAKE_TASKS,
        -EventProviderType.FAKE_TASKS.id,
        context.getString(R.string.test_task_list),
        context.getString(R.string.test_task_list_summary),
        Color.TRANSPARENT,
        true,
    )

    fun query(settings: InstanceSettings): MatrixCursor {
        val cursor = MatrixCursor(
            arrayOf(
                AstridCloneTaskSource.ASTRID_TASKS.listColumnId,
                AstridCloneTasksProvider.TASKS_COLUMN_ID,
                AstridCloneTasksProvider.TASKS_COLUMN_TITLE,
                AstridCloneTasksProvider.TASKS_COLUMN_START_DATE,
                AstridCloneTasksProvider.TASKS_COLUMN_DUE_DATE,
                AstridCloneTasksProvider.TASKS_COLUMN_IMPORTANCE,
                AstridCloneTasksProvider.TASKS_COLUMN_COMPLETED,
            )
        )
        val listId = settings.getActiveEventSources(EventProviderType.FAKE_TASKS)
            .firstOrNull()?.source?.id ?: return cursor
        val end = settings.endOfTimeRange.millis
        for (task in FakeTasks.tasksFor(settings.clock.now())) {
            val start = task.start.asAstridMillis()
            if (settings.filterMode == FilterMode.NORMAL_FILTER && (task.completed || start > end)) continue
            val importance = when (task.priority.value) {
                1 -> 0
                5 -> 1
                9 -> 2
                else -> 3
            }
            cursor.addRow(
                arrayOf<Any>(listId, task.id, task.title, start, task.due.asAstridMillis(), importance, if (task.completed) 1 else 0)
            )
        }
        return cursor
    }

    // Tasks.org marks timed values with a nonzero seconds field and missing dates with zero.
    private fun DateTime?.asAstridMillis(): Long = this?.withSecondOfMinute(1)?.millis ?: 0L
}
