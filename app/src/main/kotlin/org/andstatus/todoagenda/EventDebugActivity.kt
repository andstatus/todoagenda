package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.calendar.CalendarEvent
import org.andstatus.todoagenda.calendar.CalendarEventProvider
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.task.TaskEvent
import org.andstatus.todoagenda.util.toPrettyJson
import org.andstatus.todoagenda.widget.WidgetEntryClick
import org.andstatus.todoagenda.widget.WidgetEvent

class EventDebugActivity : MyActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_event_debug)
        setTitle(R.string.event_debug_details)
        findViewById<Button>(R.id.close_debug).setOnClickListener { finish() }
        val text = findViewById<TextView>(R.id.event_details)
        if (savedInstanceState != null) return
        val click = intentToWidgetEntry(intent) as? WidgetEntryClick.Event ?: return finish()
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val event = findEvent(widgetId, click)
        updateWidget(this, widgetId)
        val details = buildJsonObject {
            click.toJson().forEach { (key, value) -> put(key, value) }
            put("widgetId", widgetId)
            if (event != null) put("source", event.eventSource.source.toJson())
            when (event) {
                is CalendarEvent -> {
                    put("title", event.title)
                    put("start", event.startDate.toString())
                    put("end", event.endDate.toString())
                    put("allDay", event.isAllDay)
                    put("status", event.status.name)
                    put("location", event.location)
                    put("description", event.description)
                    put("recurring", event.isRecurring)
                    put("alarm", event.isAlarmActive)
                    put("color", event.color)
                }
                is TaskEvent -> {
                    put("title", event.title)
                    put("start", event.startDate?.toString())
                    put("due", event.dueDate?.toString())
                    put("allDay", event.isAllDay)
                    put("status", event.status.name)
                    put("priority", event.priority.value)
                    put("color", event.color)
                }
            }
        }
        text.text = details.toPrettyJson()
    }

    private fun findEvent(widgetId: Int, click: WidgetEntryClick.Event): WidgetEvent? {
        AllSettings.ensureLoadedFromFiles(this)
        val settings = AllSettings.loadedInstances[widgetId]
        val type = click.providerType
        val generated = type == EventProviderType.FAKE_CALENDAR || type == EventProviderType.FAKE_TASKS
        RemoteViewsFactory.factories[widgetId]?.widgetEntries
            ?.firstOrNull {
                (!generated || it.settings === settings) && it.event != null && WidgetEntryClick.fromEntry(it) == click
            }?.let { return it.event }

        // After process death, replay local data without contacting a missing provider.
        if (settings == null || (!settings.isSnapshotMode && !generated)) return null
        return when (val provider = type.getEventProvider(applicationContext, widgetId)) {
            is CalendarEventProvider -> provider.queryEvents().firstOrNull {
                click is WidgetEntryClick.CalendarOccurrence && it.eventId == click.eventId &&
                    it.eventSource.source.id == click.sourceId &&
                    it.startMillis == click.startMillis && it.endMillis == click.endMillis
            }
            is AbstractTaskProvider -> provider.queryEvents().firstOrNull {
                it.eventId == click.eventId && it.eventSource.source.id == click.sourceId
            }
            else -> null
        }
    }
}
