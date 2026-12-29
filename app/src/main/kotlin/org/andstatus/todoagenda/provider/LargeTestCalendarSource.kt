package org.andstatus.todoagenda.provider

import android.content.Context
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.InstanceSettings
import kotlin.random.Random

internal object LargeTestCalendarSource {
    private const val ID_KEY = "largeTestCalendarId"

    @Synchronized
    private fun persistentId(context: Context): Int {
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        val existing = preferences.getInt(ID_KEY, 0)
        if (existing < 0) return existing
        // Android CalendarContract rows use positive IDs.
        return Random.nextInt(Int.MIN_VALUE, 0).also { id ->
            preferences.edit { putInt(ID_KEY, id) }
        }
    }

    fun source(context: Context): EventSource = EventSource(
        EventProviderType.LARGE_TEST_CALENDAR,
        persistentId(context),
        context.getString(R.string.large_test_calendar),
        context.getString(R.string.large_test_calendar_summary),
        LargeTestCalendar.CALENDAR_COLOR,
        true,
    )

    fun query(
        settings: InstanceSettings,
        uri: Uri,
        projection: Array<String>,
        selection: String? = null,
    ): MatrixCursor {
        val cursor = MatrixCursor(projection)
        val calendarId = settings.getActiveEventSources(EventProviderType.LARGE_TEST_CALENDAR)
            .firstOrNull()?.source?.id ?: return cursor
        val segments = uri.pathSegments
        val start = segments.getOrNull(segments.lastIndex - 1)?.toLongOrNull() ?: return cursor
        val end = uri.lastPathSegment?.toLongOrNull() ?: return cursor
        val defaultColorCondition =
            CalendarContract.Instances.DISPLAY_COLOR + EventProvider.EQUALS + CalendarContract.Instances.CALENDAR_COLOR
        val onlyDefaultColor = selection?.contains(defaultColorCondition) == true
        for (event in LargeTestCalendar.current().events) {
            if (event.end.millis <= start || event.start.millis >= end) continue
            if (onlyDefaultColor && event.color != LargeTestCalendar.CALENDAR_COLOR) continue
            cursor.addRow(
                projection.map { column ->
                    when (column) {
                        CalendarContract.Instances.CALENDAR_ID -> calendarId
                        CalendarContract.Instances.EVENT_ID -> event.id
                        CalendarContract.Instances.TITLE -> event.title
                        CalendarContract.Instances.BEGIN -> event.start.millis
                        CalendarContract.Instances.END -> event.end.millis
                        CalendarContract.Instances.ALL_DAY -> if (event.isAllDay) 1 else 0
                        CalendarContract.Instances.DISPLAY_COLOR -> event.color
                        CalendarContract.Instances.CALENDAR_COLOR -> LargeTestCalendar.CALENDAR_COLOR
                        CalendarContract.Instances.DESCRIPTION -> event.description
                        CalendarContract.Instances.EVENT_LOCATION -> event.location
                        CalendarContract.Instances.HAS_ALARM -> if (event.hasReminder) 1 else 0
                        CalendarContract.Instances.RRULE -> event.recurrenceRule
                        else -> null
                    }
                }
            )
        }
        return cursor
    }
}
