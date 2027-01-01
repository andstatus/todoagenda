package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.andstatus.todoagenda.calendar.CalendarEventProvider
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.SnapshotMode
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.AbstractTaskProvider
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.TaskEntry
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryClick

class EventDebugActivityTest : BaseWidgetTest() {
    @Test
    fun loadsGeneratedDetailsFromIdentifiers() {
        val calendar = EventProviderType.FAKE_CALENDAR
        val tasks = EventProviderType.FAKE_TASKS
        provider.settings = settings.copy(
            activeEventSourcesIn = settings.availableEventSources.filter { it.source.providerType in listOf(calendar, tasks) },
            snapshotModeIn = SnapshotMode.LIVE_DATA,
            filterModeIn = FilterMode.NO_FILTERING,
        )
        val event = (calendar.getEventProvider(provider.context, provider.widgetId) as CalendarEventProvider)
            .queryEvents().first { it.isRecurring }
        val task = (tasks.getEventProvider(provider.context, provider.widgetId) as AbstractTaskProvider)
            .queryEvents().first { it.dueDate != null }
        checkDetails(CalendarEntry.fromEvent(settings, event, event.startDate), event.startDate.toString())
        checkDetails(TaskEntry.fromEvent(settings, task), task.dueDate.toString())
    }

    @Test
    fun restoresCurrentTestSourceAfterReloadingOldWidgetSettings() {
        val saved = Json.decodeFromString<JsonObject>(
            """
            {
                "widgetInstanceName": "Saved ${provider.widgetId} Test replay",
                "activeSources": [{
                    "providerType": 10, "id": -10, "title": "Test tasks",
                    "summary": "Generated sample tasks", "color": -26624, "isAvailable": false
                }]
            }
            """.trimIndent(),
        )
        provider.settings = InstanceSettings.fromJson(provider.context, settings, provider.widgetId, saved)
            .copy(filterModeIn = FilterMode.NO_FILTERING)
        val type = EventProviderType.FAKE_TASKS
        val current = settings.availableEventSources.single { it.source.providerType == type }.source
        settings.activeEventSources.single().source.toJson() shouldBe current.toJson()
        settings.hasUnavailableSources shouldBe false
        val task = (type.getEventProvider(provider.context, provider.widgetId) as AbstractTaskProvider)
            .queryEvents().first { it.dueDate != null }
        checkDetails(TaskEntry.fromEvent(settings, task), task.dueDate.toString())
    }

    private fun checkDetails(entry: WidgetEntry, date: String) {
        val intent = entry.newOnClickFillInIntent()
            .setClass(provider.context, EventDebugActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, provider.widgetId)
        val payload = requireNotNull(intent.getStringExtra(WidgetEntryClick.EXTRA))
        payload.contains(entry.title) shouldBe false
        payload.contains("isAvailable") shouldBe false
        ActivityScenario.launch<EventDebugActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val text = activity.findViewById<TextView>(R.id.event_details).text.toString()
                text.contains(entry.title) shouldBe true
                text.contains(date) shouldBe true
                val details = Json.decodeFromString<JsonObject>(text)
                details["source"] shouldBe entry.source.source.toJson()
            }
        }
    }
}
