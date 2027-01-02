package org.andstatus.todoagenda.calendar

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events.DELETED
import android.provider.CalendarContract.Instances.ALL_DAY
import android.provider.CalendarContract.Instances.BEGIN
import android.provider.CalendarContract.Instances.CALENDAR_COLOR
import android.provider.CalendarContract.Instances.CALENDAR_ID
import android.provider.CalendarContract.Instances.CONTENT_URI
import android.provider.CalendarContract.Instances.DESCRIPTION
import android.provider.CalendarContract.Instances.DISPLAY_COLOR
import android.provider.CalendarContract.Instances.END
import android.provider.CalendarContract.Instances.EVENT_ID
import android.provider.CalendarContract.Instances.EVENT_LOCATION
import android.provider.CalendarContract.Instances.HAS_ALARM
import android.provider.CalendarContract.Instances.RRULE
import android.provider.CalendarContract.Instances.SELF_ATTENDEE_STATUS
import android.provider.CalendarContract.Instances.START_DAY
import android.provider.CalendarContract.Instances.STATUS
import android.provider.CalendarContract.Instances.TITLE
import android.util.Log
import androidx.core.database.getStringOrNull
import io.vavr.control.Try
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.layout.EventEntryLayoutApplier
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProvider
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.util.CalendarIntentUtil
import org.andstatus.todoagenda.util.MyClock
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.EventStatus
import org.joda.time.DateTime
import kotlin.math.abs

class CalendarEventProvider(
    type: EventProviderType,
    settings: InstanceSettings,
) : EventProvider(type, settings) {
    override val addEventIntent: Intent
        get() = CalendarIntentUtil.newAddCalendarEventIntent(settings.timeZone)

    override fun getVisualizer(layout: EventEntryLayoutApplier) = CalendarEventVisualizer(this, layout)

    override fun queryEventEntries(): List<CalendarEntry> {
        val entryList = mutableListOf<CalendarEntry>()
        val query = EventQuery()
        query.fetchEvents().forEach { event ->
            val firstDayEntry = query.getFirstDayEntry(event)
            if (firstDayEntry.entryDay.isBefore(settings.clock.thisDay()) || settings.fillAllDayEvents) {
                val oneEventEntries = query.allEventEntries(firstDayEntry)
                if (settings.fillAllDayEvents || oneEventEntries.size < 2) {
                    entryList.addAll(oneEventEntries)
                } else {
                    // Decide, which one entry to add
                    val best: CalendarEntry =
                        oneEventEntries
                            .drop(1)
                            .fold(oneEventEntries.first()) { acc, entry ->
                                if (abs(settings.clock.minutesTo(entry.entryClosestTime)) <
                                    abs(settings.clock.minutesTo(acc.entryClosestTime))
                                ) {
                                    entry
                                } else {
                                    acc
                                }
                            }
                    entryList.add(best)
                }
            } else {
                entryList.add(firstDayEntry)
                if (settings.logEvents) {
                    Log.i(
                        "toCalendarEntryList",
                        "Only one entry for event: $event\nentry: $firstDayEntry"
                    )
                }
            }
        }
        if (settings.logEvents) {
            entryList.forEachIndexed<CalendarEntry> { index, entry ->
                Log.i("toCalendarEntryLAll", "${index + 1}. $entry")
            }
        }
        return entryList
    }

    fun queryEvents(): List<CalendarEvent> = EventQuery().fetchEvents()

    private fun EventQuery.getFirstDayEntry(event: CalendarEvent): CalendarEntry {
        var firstDate = event.startDate
        val today = settings.clock.startOfToday()
        if (event.isOngoing && firstDate.isBefore(today)) {
            firstDate = today
        } else {
            val timeRangeStartDay = settings.clock.dayOf(startOfTimeRange)
            if (firstDate.isBefore(timeRangeStartDay) && event.endDate.isAfter(timeRangeStartDay)) {
                firstDate = timeRangeStartDay
            }
        }
        return CalendarEntry.fromEvent(settings, event, firstDate)
    }

    private fun EventQuery.allEventEntries(firstDayEntry: CalendarEntry): List<CalendarEntry> {
        val entries = mutableListOf(firstDayEntry)
        val endDay =
            if (firstDayEntry.event.endDate.isAfter(endOfTimeRange)) {
                endOfTimeRange
            } else {
                firstDayEntry.event.endDate
            }.let {
                firstDayEntry.calcEntryDay(it.minusSeconds(1))
            }
        var nextDay = firstDayEntry.entryDay.plusDays(1)
        var i = 1
        if (settings.logEvents) {
            Log.i(
                "addEntriesToFillAllEventDays",
                "$i. endDay: $endDay, thisDay: $nextDay, $firstDayEntry"
            )
        }
        while (!nextDay.isAfter(endDay)) {
            val nextEntry: CalendarEntry =
                CalendarEntry.fromEvent(
                    settings,
                    firstDayEntry.event,
                    entryDate = settings.clock.withTimeAtStartHourOfDay(nextDay),
                )
            if (settings.logEvents) {
                i++
                Log.i("addEntriesToFillAllEventDays", "$i. thisDay: $nextDay, $nextEntry")
            }
            entries.add(nextEntry)
            nextDay = nextDay.plusDays(1)
        }
        return entries
    }

    private fun EventQuery.fetchEvents(): List<CalendarEvent> {
        if (!canQuery) return emptyList()
        val eventList = queryTimeRange()
        if (settings.showPastEventsWithDefaultColor) addPastEventsWithDefaultColor(eventList)
        if (filterMode != FilterMode.NO_FILTERING && settings.showOnlyClosestInstanceOfRecurringEvent) {
            filterShowOnlyClosestInstanceOfRecurringEvent(eventList)
        }
        return eventList
    }

    private fun EventQuery.addPastEventsWithDefaultColor(eventList: MutableList<CalendarEvent>) {
        for (event in queryPastEventsWithColor()) {
            eventList.remove(event)
            eventList.add(event)
        }
    }

    private fun filterShowOnlyClosestInstanceOfRecurringEvent(eventList: MutableList<CalendarEvent>) {
        val eventIds: MutableMap<Long, CalendarEvent> = HashMap()
        val toRemove = mutableListOf<CalendarEvent>()
        eventList.forEach { event ->
            val otherEvent = eventIds[event.eventId]
            if (otherEvent == null) {
                eventIds[event.eventId] = event
                return@forEach
            }
            if (abs(settings.clock.minutesTo(event.closestTime)) <
                abs(settings.clock.minutesTo(otherEvent.closestTime))
            ) {
                toRemove.add(otherEvent)
                eventIds[event.eventId] = event
            } else {
                toRemove.add(event)
            }
        }
        eventList.removeAll(toRemove)
    }

    private fun EventQuery.queryTimeRange(): MutableList<CalendarEvent> {
        val builder = CONTENT_URI.buildUpon()
        val startDateForQuery =
            if (filterMode == FilterMode.NORMAL_FILTER) {
                correctStartOfTimeRangeForQuery(startOfTimeRange)
            } else {
                MyClock.DATETIME_MIN
            }
        ContentUris.appendId(builder, startDateForQuery.millis)
        val endDateForQuery =
            if (filterMode == FilterMode.NORMAL_FILTER) endOfTimeRange else MyClock.DATETIME_MAX
        ContentUris.appendId(builder, endDateForQuery.millis)
        val eventList = queryList(builder.build(), calendarSelection)
        if (settings.isForTestsReplaying) {
            val tag = "eventsQuerying"
            Log.d(
                tag,
                "widget " + widgetId + ", start: " + startDateForQuery +
                    ", (before correction: " + startOfTimeRange + ")" +
                    ", end: " + endDateForQuery +
                    ", got " + eventList.size + " events",
            )
            val factory: RemoteViewsFactory? = RemoteViewsFactory.factories[widgetId]
            if (factory != null && settings.logEvents) {
                factory.logWidgetEntries(tag)
            }
        }
        // The wider query window includes all-day events outside the requested range.
        if (filterMode != FilterMode.NO_FILTERING) {
            eventList.removeAll { !it.endDate.isAfter(startOfTimeRange) || !endOfTimeRange.isAfter(it.startDate) }
        }
        return eventList
    }

    private fun EventQuery.queryPastEventsWithColor(): List<CalendarEvent> {
        val builder = CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, 0)
        ContentUris.appendId(builder, settings.clock.now().millis)
        val selection = "$calendarSelection AND ( $DEFAULT_COLOR_CONDITION )"
        return queryList(builder.build(), selection)
            .filter { filterMode != FilterMode.DEBUG_FILTER || it.hasDefaultCalendarColor }
    }

    private val EventQuery.calendarSelection: String
        get() = sourceIds.joinToString(" OR ", "$EVENT_SELECTION AND ( ", " )") { "$CALENDAR_ID = $it" }

    private fun EventQuery.queryList(
        uri: Uri,
        selection: String,
    ): MutableList<CalendarEvent> =
        resolver.foldEvents(
            uri = uri,
            projection = projection,
            selection = selection,
            selectionArgs = null,
            sortOrder = EVENT_SORT_ORDER,
            identity = mutableListOf<CalendarEvent>(),
        ) { events, cursor ->
            val event = newCalendarEvent(cursor)
            if (event !in events && matchesKeywords(event.title)) events.add(event)
            events
        }

    @SuppressLint("Range")
    private fun newCalendarEvent(cursor: Cursor): CalendarEvent {
        val source = settings.getActiveEventSource(type, cursor.getInt(cursor.getColumnIndex(CALENDAR_ID)))
        val allDay = cursor.getInt(cursor.getColumnIndex(ALL_DAY)) > 0
        val calendarColor = cursor.columnIndexOrNull(CALENDAR_COLOR)?.let { getAsOpaque(cursor.getInt(it)) }
        return CalendarEvent(
            settings = settings,
            context = context,
            isAllDay = allDay,
            eventSource = source,
            eventId = cursor.getInt(cursor.getColumnIndex(EVENT_ID)).toLong(),
            title = cursor.getStringOrNull(cursor.getColumnIndex(TITLE)) ?: "",
            startMillisIn = cursor.getLong(cursor.getColumnIndex(BEGIN)),
            endMillisIn = cursor.getLong(cursor.getColumnIndex(END)),
            color = getAsOpaque(cursor.getInt(cursor.getColumnIndex(DISPLAY_COLOR))),
            calendarColorIn = calendarColor,
            location = cursor.getStringOrNull(cursor.getColumnIndex(EVENT_LOCATION)),
            description = cursor.getStringOrNull(cursor.getColumnIndex(DESCRIPTION)),
            isAlarmActive = cursor.getInt(cursor.getColumnIndex(HAS_ALARM)) > 0,
            isRecurring = cursor.getStringOrNull(cursor.getColumnIndex(RRULE)) != null,
            status = EventStatus.fromCalendarStatus(cursor.getInt(cursor.getColumnIndex(STATUS))),
        )
    }

    @SuppressLint("Range")
    override fun fetchAvailableSources(): Try<List<EventSource>> =
        fetchSources(CalendarContract.Calendars.CONTENT_URI, EVENT_SOURCES_PROJECTION) { cursor ->
            EventSource(
                providerType = type,
                id = cursor.getInt(cursor.getColumnIndex(CalendarContract.Calendars._ID)),
                title = cursor.getStringOrNull(cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)),
                summary = cursor.getStringOrNull(cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)),
                color = cursor.getInt(cursor.getColumnIndex(CALENDAR_COLOR)),
                isAvailable = true,
            )
        }

    companion object {
        private val EVENT_SOURCES_PROJECTION =
            arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CALENDAR_COLOR,
                CalendarContract.Calendars.ACCOUNT_NAME,
            )

        internal const val DEFAULT_COLOR_CONDITION = "$DISPLAY_COLOR = $CALENDAR_COLOR"
        internal const val EVENT_SORT_ORDER = "$START_DAY ASC, $ALL_DAY DESC, $BEGIN ASC "

        // Instances can still include events marked for deletion until the next sync.
        internal const val EVENT_SELECTION =
            "($SELF_ATTENDEE_STATUS != ${Attendees.ATTENDEE_STATUS_DECLINED} OR $SELF_ATTENDEE_STATUS IS NULL) AND " +
                "($DELETED = 0 OR $DELETED IS NULL)"

        internal val projection: Array<String>
            get() = arrayOf(
                CALENDAR_ID, EVENT_ID, STATUS, TITLE, BEGIN, END, ALL_DAY,
                EVENT_LOCATION, DESCRIPTION, HAS_ALARM, RRULE, DISPLAY_COLOR, CALENDAR_COLOR,
            )

        private fun correctStartOfTimeRangeForQuery(startDateIn: DateTime): DateTime =
            if (startDateIn.isAfter(MyClock.DATETIME_MIN)) {
                startDateIn.minusDays(2)
            } else {
                startDateIn
            }
    }
}
