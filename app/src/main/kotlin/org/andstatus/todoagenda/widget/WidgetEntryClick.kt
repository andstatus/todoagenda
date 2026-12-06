package org.andstatus.todoagenda.widget

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.util.getString

/** The part of a rendered widget entry needed to handle its click. */
internal sealed interface WidgetEntryClick {
    data class CalendarOccurrence(
        val eventId: Long,
        val startMillis: Long,
        val endMillis: Long,
    ) : WidgetEntryClick

    data class Task(
        val providerType: EventProviderType,
        val eventId: Long,
    ) : WidgetEntryClick

    data class CalendarDay(val timeMillis: Long) : WidgetEntryClick

    fun toJson(): JsonObject = buildJsonObject {
        when (val click = this@WidgetEntryClick) {
            is CalendarOccurrence -> {
                put(KEY_TYPE, CALENDAR_OCCURRENCE)
                put(KEY_EVENT_ID, click.eventId)
                put(KEY_START_MILLIS, click.startMillis)
                put(KEY_END_MILLIS, click.endMillis)
            }

            is Task -> {
                put(KEY_TYPE, TASK)
                put(KEY_PROVIDER_TYPE, click.providerType.name)
                put(KEY_EVENT_ID, click.eventId)
            }

            is CalendarDay -> {
                put(KEY_TYPE, CALENDAR_DAY)
                put(KEY_TIME_MILLIS, click.timeMillis)
            }
        }
    }

    companion object {
        const val EXTRA = RemoteViewsFactory.PACKAGE + ".extra.WIDGET_ENTRY"
        private const val KEY_TYPE = "type"
        private const val KEY_EVENT_ID = "eventId"
        private const val KEY_START_MILLIS = "startMillis"
        private const val KEY_END_MILLIS = "endMillis"
        private const val KEY_PROVIDER_TYPE = "providerType"
        private const val KEY_TIME_MILLIS = "timeMillis"
        private const val CALENDAR_OCCURRENCE = "calendarOccurrence"
        private const val TASK = "task"
        private const val CALENDAR_DAY = "calendarDay"

        fun fromJson(json: JsonObject): WidgetEntryClick = when (json.getString(KEY_TYPE)) {
            CALENDAR_OCCURRENCE -> CalendarOccurrence(
                json.requireLong(KEY_EVENT_ID),
                json.requireLong(KEY_START_MILLIS),
                json.requireLong(KEY_END_MILLIS),
            )

            TASK -> {
                val providerName = json.getString(KEY_PROVIDER_TYPE)
                val providerType = EventProviderType.entries.firstOrNull { it.name == providerName }
                    ?: throw SerializationException("Unknown task provider")
                Task(providerType, json.requireLong(KEY_EVENT_ID))
            }

            CALENDAR_DAY -> CalendarDay(json.requireLong(KEY_TIME_MILLIS))
            else -> throw SerializationException("Unknown widget entry click type")
        }

        private fun JsonObject.requireLong(key: String): Long =
            (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
                ?: throw SerializationException("Expected a long for '$key'")

        fun fromEntry(entry: WidgetEntry): WidgetEntryClick = when (entry) {
            is CalendarEntry -> entry.event.let { CalendarOccurrence(it.eventId, it.startMillis, it.endMillis) }
            is TaskEntry -> Task(entry.source.source.providerType, entry.event.eventId)
            else -> CalendarDay(entry.entryDate.millis)
        }
    }
}
