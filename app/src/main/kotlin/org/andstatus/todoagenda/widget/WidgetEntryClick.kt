package org.andstatus.todoagenda.widget

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.TaskEntry
import org.andstatus.todoagenda.util.getString
import org.andstatus.todoagenda.util.optInt
import org.andstatus.todoagenda.util.optString

/** The part of a rendered widget entry needed to handle its click. */
internal sealed interface WidgetEntryClick {
    sealed interface Event : WidgetEntryClick {
        val providerType: EventProviderType
        val sourceId: Int
        val eventId: Long
    }

    data class CalendarOccurrence(
        override val eventId: Long,
        val startMillis: Long,
        val endMillis: Long,
        override val providerType: EventProviderType,
        override val sourceId: Int,
    ) : Event

    data class Task(
        override val providerType: EventProviderType,
        override val eventId: Long,
        override val sourceId: Int,
    ) : Event

    data class CalendarDay(val timeMillis: Long) : WidgetEntryClick

    fun toJson(): JsonObject = buildJsonObject {
        if (this@WidgetEntryClick is Event) {
            put(KEY_PROVIDER_TYPE, providerType.name)
            put(KEY_SOURCE_ID, sourceId)
        }
        when (val click = this@WidgetEntryClick) {
            is CalendarOccurrence -> {
                put(KEY_TYPE, CALENDAR_OCCURRENCE)
                put(KEY_EVENT_ID, click.eventId)
                put(KEY_START_MILLIS, click.startMillis)
                put(KEY_END_MILLIS, click.endMillis)
            }

            is Task -> {
                put(KEY_TYPE, TASK)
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
        private const val KEY_SOURCE_ID = "sourceId"
        private const val KEY_TYPE = "type"
        private const val KEY_EVENT_ID = "eventId"
        private const val KEY_START_MILLIS = "startMillis"
        private const val KEY_END_MILLIS = "endMillis"
        private const val KEY_PROVIDER_TYPE = "providerType"
        private const val KEY_TIME_MILLIS = "timeMillis"
        private const val CALENDAR_OCCURRENCE = "calendarOccurrence"
        private const val TASK = "task"
        private const val CALENDAR_DAY = "calendarDay"

        fun fromJson(json: JsonObject): WidgetEntryClick {
            val type = json.getString(KEY_TYPE)
            if (type == CALENDAR_DAY) return CalendarDay(json.requireLong(KEY_TIME_MILLIS))
            val provider = EventProviderType.entries.firstOrNull { it.name == json.optString(KEY_PROVIDER_TYPE) }
                ?: EventProviderType.EMPTY
            val sourceId = json.optInt(KEY_SOURCE_ID)
            val eventId = json.requireLong(KEY_EVENT_ID)
            return when (type) {
                CALENDAR_OCCURRENCE -> CalendarOccurrence(
                    eventId, json.requireLong(KEY_START_MILLIS), json.requireLong(KEY_END_MILLIS),
                    provider, sourceId,
                )
                TASK -> Task(provider, eventId, sourceId)
                else -> throw SerializationException("Unknown widget entry click type")
            }
        }

        private fun JsonObject.requireLong(key: String): Long =
            (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
                ?: throw SerializationException("Expected a long for '$key'")

        fun fromEntry(entry: WidgetEntry): WidgetEntryClick {
            val source = entry.source.source
            return when (entry) {
                is CalendarEntry -> entry.event.let {
                    CalendarOccurrence(it.eventId, it.startMillis, it.endMillis, source.providerType, source.id)
                }
                is TaskEntry -> Task(source.providerType, entry.event.eventId, source.id)
                else -> CalendarDay(entry.entryDate.millis)
            }
        }
    }
}
