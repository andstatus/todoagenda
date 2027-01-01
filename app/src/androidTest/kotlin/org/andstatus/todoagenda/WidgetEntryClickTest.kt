package org.andstatus.todoagenda

import android.app.Activity
import android.app.ActivityOptions
import android.app.Instrumentation
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import androidx.core.net.toUri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleCallback
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.andstatus.todoagenda.RemoteViewsFactory.Companion.ACTION_VIEW_ENTRY
import org.andstatus.todoagenda.calendar.CalendarEvent
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.LastEntryAppearance
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.TaskEvent
import org.andstatus.todoagenda.task.samsung.SamsungTasksContract
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.CurrentTimeEntry
import org.andstatus.todoagenda.widget.DayHeader
import org.andstatus.todoagenda.widget.LastEntry
import org.andstatus.todoagenda.widget.LastEntryType
import org.andstatus.todoagenda.widget.TaskEntry
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryPosition
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class WidgetEntryClickTest {
    @Test
    fun savedClicksOpenTheirOriginalTargetsAfterTheListChanges() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        AllSettings.ensureLoadedFromFiles(context)
        val sources = listOf(EventProviderType.CALENDAR, EventProviderType.SAMSUNG_TASKS, EventProviderType.DMFS_OPEN_TASKS)
            .map(::eventSource)
        val settings = InstanceSettings(
            activeEventSourcesIn = sources,
            contextIn = context,
            widgetId = Int.MAX_VALUE - 1,
            lockedTimeZoneIdIn = "America/New_York",
        )
        val day = DateTime(2026, 6, 12, 0, 0, settings.timeZone)
        val calendarSource = eventSource(EventProviderType.CALENDAR)
        val event = CalendarEvent(
            settings = settings,
            context = context,
            isAllDay = true,
            eventSource = calendarSource,
            eventId = 42,
            startMillisIn = day.withZoneRetainFields(DateTimeZone.UTC).millis,
            isRecurring = true,
        )
        val nextOccurrence = event.copy(
            startMillisIn = day.plusWeeks(1).withZoneRetainFields(DateTimeZone.UTC).millis,
        )
        val entries = listOf(
            CalendarEntry.fromEvent(settings, event, event.startDate),
            CalendarEntry.fromEvent(settings, nextOccurrence, nextOccurrence.startDate),
            taskEntry(settings, EventProviderType.SAMSUNG_TASKS, event.eventId),
            taskEntry(settings, EventProviderType.DMFS_OPEN_TASKS, event.eventId),
            DayHeader(settings, WidgetEntryPosition.DAY_HEADER, day),
            CurrentTimeEntry(settings, day.plusHours(12)),
            LastEntry(settings, LastEntryType.END_OF_LIST, LastEntryAppearance.WITH_MESSAGE, false, day.plusDays(1)),
        )

        val outgoing = LinkedBlockingQueue<Intent>()
        val finished = LinkedBlockingQueue<Unit>()
        val lifecycleMonitor = ActivityLifecycleMonitorRegistry.getInstance()
        val lifecycleCallback = ActivityLifecycleCallback { activity, stage ->
            if (activity is WidgetClickActivity && stage == Stage.DESTROYED) {
                finished.add(Unit)
            }
        }
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_VIEW) return null
                outgoing.add(Intent(intent))
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        val previousSources = EventProviderType.availableSources.toList()
        EventProviderType.availableSources.addAll(sources)
        AllSettings.loadedInstances[settings.widgetId] = settings
        instrumentation.addMonitor(monitor)
        lifecycleMonitor.addLifecycleCallback(lifecycleCallback)
        try {
            val fakeCalendar = event.copy(eventSource = eventSource(EventProviderType.FAKE_CALENDAR))
            val debugEntries = listOf(
                CalendarEntry.fromEvent(settings, fakeCalendar, fakeCalendar.startDate),
                taskEntry(settings, EventProviderType.FAKE_TASKS, event.eventId),
            )
            val directClicks = entries.map { RemoteViewsFactory.getActionPendingIntent(settings, ACTION_VIEW_ENTRY, it) }
            val template = RemoteViewsFactory.getActionPendingIntent(settings, ACTION_VIEW_ENTRY)
            val fillIns = entries.map(WidgetEntry::newOnClickFillInIntent)

            val replacement = DayHeader(settings, WidgetEntryPosition.DAY_HEADER, day.plusDays(2))
            RemoteViewsFactory.getActionPendingIntent(settings, ACTION_VIEW_ENTRY, replacement)

            val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            } else {
                null
            }
            fun assertClick(entry: WidgetEntry, pendingIntent: PendingIntent, fillIn: Intent? = null, debug: Boolean = false) {
                pendingIntent.send(context, 0, fillIn, null, null, null, options)
                val target = checkNotNull(outgoing.poll(5, TimeUnit.SECONDS)) { "No click for $entry" }
                // Wait for the transparent activity to leave the task before sending the next click.
                checkNotNull(finished.poll(5, TimeUnit.SECONDS)) { "Click activity did not finish" }
                if (debug) {
                    assertEquals(EventDebugActivity::class.java.name, target.component?.className)
                    assertEquals(intentToWidgetEntry(entry.newOnClickFillInIntent()), intentToWidgetEntry(target))
                } else {
                    assertTarget(entry, target)
                }
            }
            entries.forEachIndexed { index, entry ->
                assertClick(entry, directClicks[index])
                assertClick(entry, template, fillIns[index])
            }
            debugEntries.forEach { entry ->
                assertClick(entry, RemoteViewsFactory.getActionPendingIntent(settings, ACTION_VIEW_ENTRY, entry), debug = true)
                assertClick(entry, template, entry.newOnClickFillInIntent(), debug = true)
            }
            // The very same saved clicks must follow changes in availability.
            EventProviderType.availableSources.clear()
            assertClick(entries[0], directClicks[0], debug = true)
            assertClick(entries[2], template, fillIns[2], debug = true)
            EventProviderType.availableSources.addAll(sources)
            AllSettings.loadedInstances[settings.widgetId] = settings.copy(
                activeEventSourcesIn = sources.map {
                    val type = it.source.providerType
                    OrderedEventSource(EventSource(type, it.source.id, type.name, null, 0, false), it.order)
                },
            )
            assertClick(entries[1], template, fillIns[1], debug = true)
            assertClick(entries[3], directClicks[3], debug = true)
        } finally {
            instrumentation.waitForIdleSync()
            lifecycleMonitor.removeLifecycleCallback(lifecycleCallback)
            instrumentation.removeMonitor(monitor)
            AllSettings.loadedInstances.remove(settings.widgetId)
            EventProviderType.availableSources.clear()
            EventProviderType.availableSources.addAll(previousSources)
            InstanceState.clear(settings.widgetId)
        }
    }

    private fun assertTarget(entry: WidgetEntry, intent: Intent) {
        assertEquals(Intent.ACTION_VIEW, intent.action)
        when (entry) {
            is CalendarEntry -> {
                val event = entry.event
                assertEquals(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId), intent.data)
                assertEquals(event.startMillis, intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1))
                assertEquals(event.endMillis, intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1))
            }

            is TaskEntry -> {
                val eventId = entry.event.eventId
                if (entry.source.source.providerType == EventProviderType.SAMSUNG_TASKS) {
                    assertEquals(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), intent.data)
                    assertTrue(intent.getBooleanExtra(SamsungTasksContract.INTENT_EXTRA_TASK, false))
                    assertEquals(eventId, intent.getLongExtra(SamsungTasksContract.INTENT_EXTRA_SELECTED, -1))
                } else {
                    assertEquals("content://org.dmfs.tasks/tasks/$eventId".toUri(), intent.data)
                }
            }

            else -> assertEquals("content://com.android.calendar/time/${entry.entryDate.millis}".toUri(), intent.data)
        }
    }

    private fun taskEntry(settings: InstanceSettings, type: EventProviderType, eventId: Long): TaskEntry {
        val task = TaskEvent(eventSource(type), eventId)
        return TaskEntry.fromEvent(settings, task)
    }

    private fun eventSource(type: EventProviderType): OrderedEventSource =
        OrderedEventSource(EventSource(type, 1, type.name, null, 0, true), 1)
}
