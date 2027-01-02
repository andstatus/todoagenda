package org.andstatus.todoagenda.provider

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Color
import android.net.Uri
import io.vavr.control.Try
import org.andstatus.todoagenda.layout.EventEntryLayoutApplier
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.KeywordsFilter
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryVisualizer
import org.joda.time.DateTime

abstract class EventProvider(
    val type: EventProviderType,
    val settings: InstanceSettings,
) {
    protected val context: Context = settings.context
    protected val widgetId: Int = settings.widgetId
    protected val filterMode: FilterMode = settings.filterMode

    private val hideFilter = KeywordsFilter(false, settings.hideBasedOnKeywords)
    private val showFilter = KeywordsFilter(true, settings.showBasedOnKeywords)

    abstract val addEventIntent: Intent

    abstract fun getVisualizer(layout: EventEntryLayoutApplier): WidgetEntryVisualizer

    abstract fun queryEventEntries(): List<WidgetEntry>

    abstract fun fetchAvailableSources(): Try<List<EventSource>>

    protected fun matchesKeywords(title: String?): Boolean = !hideFilter.matched(title) && showFilter.matched(title)

    protected fun getAsOpaque(color: Int): Int = Color.argb(255, Color.red(color), Color.green(color), Color.blue(color))

    protected fun Cursor.columnIndexOrNull(name: String): Int? =
        getColumnIndex(name).takeIf { it >= 0 && !isNull(it) }

    protected fun fetchSources(
        uri: Uri,
        projection: Array<String>?,
        readSource: (Cursor) -> EventSource,
    ): Try<List<EventSource>> = MyContentResolver(type, settings).mapAvailableSources(uri, projection, readSource)

    // Each query has its own time window and snapshot replay position.
    protected inner class EventQuery {
        val resolver = MyContentResolver(type, settings)
        val startOfTimeRange: DateTime = requireNotNull(settings.startOfTimeRange)
        val endOfTimeRange: DateTime = settings.endOfTimeRange
        val sourceIds = settings.getActiveEventSources(type).map { it.source.id }
        val canQuery = sourceIds.isNotEmpty() && !(settings.isLiveMode && type.isPermissionNeeded)
    }
}
