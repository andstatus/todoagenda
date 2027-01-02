package org.andstatus.todoagenda.provider

import android.database.Cursor
import android.net.Uri
import android.util.Log
import io.vavr.control.Try
import org.andstatus.todoagenda.calendar.FakeCalendarSource
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.QueryResult.Companion.rowsToTake
import org.andstatus.todoagenda.task.FakeTasksSource
import java.util.Arrays
import java.util.concurrent.atomic.AtomicInteger

/**
 * Testing and mocking Calendar and Tasks Providers
 *
 * @author yvolk@yurivolkov.com
 */
class MyContentResolver(val type: EventProviderType, val settings: InstanceSettings) {
    private val context = settings.context
    private val widgetId = settings.widgetId
    private val requestsCounter = AtomicInteger()

    fun mapAvailableSources(
        uri: Uri,
        projection: Array<String>?,
        readSource: (Cursor) -> EventSource,
    ): Try<List<EventSource>> {
        val sources = mutableListOf<EventSource>()
        try {
            queryAvailableSources(uri, projection).use { cursor ->
                checkNotNull(cursor) { "No cursor returned for $uri" }
                for (i in 0 until cursor.count) {
                    check(cursor.moveToPosition(i)) { "Cannot read source $i from $uri" }
                    sources.add(readSource(cursor))
                }
            }
        } catch (e: Exception) {
            return Try.failure(e)
        }
        return Try.success(sources)
    }

    private fun queryAvailableSources(uri: Uri, projection: Array<String>?): Cursor? {
        val cursor: Cursor? =
            if (widgetId != 0 && settings.isSnapshotMode) {
                settings.resultsStorage!!
                    .getResult(type, requestsCounter.incrementAndGet() - 1)
                    .map { r: QueryResult? -> r!!.querySource(projection) }
                    .orElse(null)
            } else {
                context.contentResolver
                    .query(uri, projection, null, null, null)
            }
        Log.d(
            "queryAvailableSources",
            "URI:" + uri + ", projection:" + Arrays.toString(projection) +
                ", result:" + cursor
        )
        return cursor
    }

    fun <R> foldEvents(
        uri: Uri,
        projection: Array<String>?,
        selection: String,
        selectionArgs: Array<String>?,
        sortOrder: String?,
        identity: R,
        foldingFunction: (R, Cursor) -> R,
    ): R {
        var folded = identity
        val needToStoreResults: Boolean = QueryResultsStorage.getNeedToStoreResults(widgetId)
        val result =
            if (needToStoreResults) QueryResult(type, settings, uri, projection, selection, null, sortOrder) else null
        try {
            queryForEvents(uri, projection, selection, selectionArgs, sortOrder).use { cursor ->
                if (cursor != null) {
                    for (i in 0 until rowsToTake("queryForEvents", cursor.count)) {
                        cursor.moveToPosition(i)
                        if (needToStoreResults) result!!.addRow(cursor)
                        folded = foldingFunction(folded, cursor)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(
                type.name,
                widgetId.toString() + " Failed to query events" +
                    " uri:" + uri +
                    ", projection:" + projection.contentToString() +
                    ", selection:" + selection +
                    ", args:" + selectionArgs.contentToString() +
                    ", sort:" + sortOrder,
                e
            )
        }
        if (needToStoreResults) QueryResultsStorage.store(result!!.dropNullColumns())
        return folded
    }

    private fun queryForEvents(
        uri: Uri, projection: Array<String>?, selection: String?,
        selectionArgs: Array<String>?, sortOrder: String?
    ): Cursor? {
        return if (widgetId != 0 && settings.isSnapshotMode) {
            settings.resultsStorage!!.getResult(type, requestsCounter.incrementAndGet() - 1)
                .map { it.query(projection) }
                .orElse(null)
        } else if (type == EventProviderType.FAKE_CALENDAR) {
            FakeCalendarSource.query(settings, uri, requireNotNull(projection), selection)
        } else if (type == EventProviderType.FAKE_TASKS) {
            FakeTasksSource.query(settings)
        } else {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)
        }
    }
}
