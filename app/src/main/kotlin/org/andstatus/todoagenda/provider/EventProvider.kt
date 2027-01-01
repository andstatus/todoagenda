package org.andstatus.todoagenda.provider

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Color
import io.vavr.control.Try
import org.andstatus.todoagenda.layout.EventEntryLayoutApplier
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.KeywordsFilter
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryVisualizer
import org.joda.time.DateTime
import java.util.Optional

abstract class EventProvider(val type: EventProviderType, val context: Context, val widgetId: Int) {
    protected val myContentResolver: MyContentResolver = MyContentResolver(type, context, widgetId)

    // Below are parameters, which may change in settings
    protected var hideBasedOnKeywordsFilter: KeywordsFilter? = null
    protected var showBasedOnKeywordsFilter: KeywordsFilter? = null
    protected var mStartOfTimeRange: DateTime? = null
    protected lateinit var mEndOfTimeRange: DateTime

    protected open fun initialiseParameters() {
        hideBasedOnKeywordsFilter = KeywordsFilter(false, settings.hideBasedOnKeywords)
        showBasedOnKeywordsFilter = KeywordsFilter(true, settings.showBasedOnKeywords)
        mStartOfTimeRange = settings.startOfTimeRange
        mEndOfTimeRange = settings.endOfTimeRange
    }

    val settings: InstanceSettings
        get() = myContentResolver.settings

    protected fun getAsOpaque(color: Int): Int {
        return Color.argb(255, Color.red(color), Color.green(color), Color.blue(color))
    }

    abstract fun queryEventEntries(): List<WidgetEntry>

    abstract fun getVisualizer(layout: EventEntryLayoutApplier): WidgetEntryVisualizer

    abstract fun fetchAvailableSources(): Try<MutableList<EventSource>>

    protected val filterMode: FilterMode
        get() = settings.filterMode
    abstract val addEventIntent: Intent

    companion object {
        const val OPEN_BRACKET = "( "
        const val CLOSING_BRACKET = " )"
        const val AND = " AND "
        const val OR = " OR "
        const val IN = " IN "
        const val EQUALS = " = "
        const val NOT_EQUALS = " != "
        const val LTE = " <= "
        const val IS_NULL = " IS NULL"
        fun getPositiveLongOrNull(cursor: Cursor, columnName: String?): Long? {
            return getColumnIndex(cursor, columnName)
                .map { columnIndex: Int? -> cursor.getLong(columnIndex!!) }
                .filter { value: Long? -> value!! > 0 }
                .orElse(null)
        }

        fun getColumnIndex(cursor: Cursor, columnName: String?): Optional<Int> {
            return Optional.of(cursor.getColumnIndex(columnName))
                .filter { ind: Int -> ind >= 0 }
                .filter { ind: Int? -> cursor.getType(ind!!) != Cursor.FIELD_TYPE_NULL }
        }
    }
}
