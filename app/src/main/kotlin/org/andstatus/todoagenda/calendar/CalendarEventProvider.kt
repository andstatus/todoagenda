package org.andstatus.todoagenda.calendar

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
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
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.provider.EventProvider
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.util.CalendarIntentUtil
import org.andstatus.todoagenda.util.MyClock
import org.andstatus.todoagenda.widget.CalendarEntry
import org.andstatus.todoagenda.widget.EventStatus
import org.joda.time.DateTime
import java.util.function.Function
import kotlin.math.abs

class CalendarEventProvider(
    type: EventProviderType,
    context: Context,
    widgetId: Int,
) : EventProvider(type, context, widgetId) {
    override fun getVisualizer(layout: EventEntryLayoutApplier) = CalendarEventVisualizer(this, layout)

    override fun queryEventEntries(): List<CalendarEntry> {
        val entryList = mutableListOf<CalendarEntry>()
        queryEvents().forEach { event ->
            val firstDayEntry = getFirstDayEntry(event)
            if (firstDayEntry.entryDay.isBefore(settings.clock.thisDay()) || settings.fillAllDayEvents) {
                val oneEventEntries = allEventEntries(firstDayEntry)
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

    private fun getFirstDayEntry(event: CalendarEvent): CalendarEntry {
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

    private fun allEventEntries(firstDayEntry: CalendarEntry): List<CalendarEntry> {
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

    fun queryEvents(): List<CalendarEvent> {
        initialiseParameters()
        myContentResolver.onQueryEvents()
        if (myContentResolver.isPermissionNeeded(type) ||
            settings.getActiveEventSources(type).isEmpty()
        ) {
            return emptyList()
        }
        val eventList = timeFilteredEventList
        if (settings.showPastEventsWithDefaultColor) {
            addPastEventsWithDefaultColor(eventList)
        }
        if (settings.filterMode != FilterMode.NO_FILTERING) {
            if (settings.showOnlyClosestInstanceOfRecurringEvent) {
                filterShowOnlyClosestInstanceOfRecurringEvent(eventList)
            }
        }
        return eventList
    }

    private fun addPastEventsWithDefaultColor(eventList: MutableList<CalendarEvent>) {
        for (event in pastEventsWithColorList) {
            if (eventList.contains(event)) {
                eventList.remove(event)
            }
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

    val endOfTimeRange: DateTime
        get() = mEndOfTimeRange
    val startOfTimeRange: DateTime
        get() = mStartOfTimeRange!!
    private val timeFilteredEventList: MutableList<CalendarEvent>
        get() {
            val filterMode = settings.filterMode
            val builder = CONTENT_URI.buildUpon()
            val startDateForQuery =
                if (filterMode == FilterMode.NORMAL_FILTER) {
                    correctStartOfTimeRangeForQuery(
                        mStartOfTimeRange!!,
                    )
                } else {
                    MyClock.DATETIME_MIN
                }
            ContentUris.appendId(builder, startDateForQuery.millis)
            val endDateForQuery =
                if (filterMode == FilterMode.NORMAL_FILTER) mEndOfTimeRange else MyClock.DATETIME_MAX
            ContentUris.appendId(builder, endDateForQuery.millis)
            val eventList = queryList(builder.build(), calendarSelection)
            if (settings.isForTestsReplaying) {
                val tag = "eventsQuerying"
                Log.d(
                    tag,
                    "widget " + widgetId + ", start: " + startDateForQuery +
                        ", (before correction: " + mStartOfTimeRange + ")" +
                        ", end: " + endDateForQuery +
                        ", got " + eventList.size + " events",
                )
                val factory: RemoteViewsFactory? = RemoteViewsFactory.factories[widgetId]
                if (factory != null && settings.logEvents) {
                    factory.logWidgetEntries(tag)
                }
            }
            when (filterMode) {
                FilterMode.NO_FILTERING -> {}
                else -> // Filters in a query are not exactly correct for AllDay events:
                    // for them, we are selecting events some days/time before what is defined in settings.
                    // This is why we need to do additional filtering after querying a Content Provider:
                    {
                        val it = eventList.iterator()
                        while (it.hasNext()) {
                            val event = it.next()
                            if (!event.endDate.isAfter(mStartOfTimeRange) ||
                                !mEndOfTimeRange.isAfter(event.startDate)
                            ) {
                                // We remove using Iterator to avoid ConcurrentModificationException
                                it.remove()
                            }
                        }
                    }
            }
            return eventList
        }
    private val calendarSelection: String
        get() {
            val activeSources = settings.getActiveEventSources(type)
            val stringBuilder = StringBuilder()
            stringBuilder.append(EVENT_SELECTION)
            if (!activeSources.isEmpty()) {
                stringBuilder.append(AND)
                stringBuilder.append(OPEN_BRACKET)
                val iterator: Iterator<OrderedEventSource> = activeSources.iterator()
                while (iterator.hasNext()) {
                    val source = iterator.next().source
                    stringBuilder.append(CALENDAR_ID)
                    stringBuilder.append(EQUALS)
                    stringBuilder.append(source.id)
                    if (iterator.hasNext()) {
                        stringBuilder.append(OR)
                    }
                }
                stringBuilder.append(CLOSING_BRACKET)
            }
            return stringBuilder.toString()
        }

    private fun queryList(
        uri: Uri,
        selection: String,
    ): MutableList<CalendarEvent> =
        myContentResolver.foldEvents(
            uri,
            projection,
            selection,
            null,
            EVENT_SORT_ORDER,
            ArrayList(),
        ) { eventList: ArrayList<CalendarEvent> ->
            Function { cursor: Cursor ->
                val event = newCalendarEvent(cursor)
                if (!eventList.contains(event) &&
                    !hideBasedOnKeywordsFilter!!.matched(event.title) &&
                    showBasedOnKeywordsFilter!!.matched(event.title)
                ) {
                    eventList.add(event)
                }
                eventList
            }
        }

    private val pastEventsWithColorList: List<CalendarEvent>
        get() {
            val builder = CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, 0)
            ContentUris.appendId(builder, settings.clock.now().millis)
            return queryList(builder.build(), pastEventsWithColorSelection)
                .filter { ev: CalendarEvent -> settings.filterMode != FilterMode.DEBUG_FILTER || ev.hasDefaultCalendarColor }
        }
    private val pastEventsWithColorSelection: String
        get() =
            calendarSelection + AND +
                OPEN_BRACKET +
                DISPLAY_COLOR + EQUALS + CALENDAR_COLOR +
                CLOSING_BRACKET

    @SuppressLint("Range")
    private fun newCalendarEvent(cursor: Cursor): CalendarEvent {
        val source =
            settings
                .getActiveEventSource(type, cursor.getInt(cursor.getColumnIndex(CALENDAR_ID)))
        val allDay = cursor.getInt(cursor.getColumnIndex(ALL_DAY)) > 0
        var calendarColor: Int? = null
        getColumnIndex(cursor, CALENDAR_COLOR)
            .map { ind: Int -> getAsOpaque(cursor.getInt(ind)) }
            .ifPresent { color: Int -> calendarColor = color }
        val event =
            CalendarEvent(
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
        return event
    }

    override fun fetchAvailableSources(): Try<MutableList<EventSource>> =
        myContentResolver.foldAvailableSources(
            CalendarContract.Calendars.CONTENT_URI
                .buildUpon()
                .build(),
            EVENT_SOURCES_PROJECTION,
            ArrayList(),
        ) { eventSources: MutableList<EventSource> ->
            { cursor: Cursor ->
                val indId = cursor.getColumnIndex(CalendarContract.Calendars._ID)
                val indTitle = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val indSummary = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val indColor = cursor.getColumnIndex(CALENDAR_COLOR)
                val source =
                    EventSource(
                        type,
                        cursor.getInt(indId),
                        cursor.getStringOrNull(indTitle),
                        cursor.getStringOrNull(indSummary),
                        cursor.getInt(indColor),
                        true,
                    )
                eventSources.add(source)
                eventSources
            }
        }

    override val addEventIntent: Intent
        get() = CalendarIntentUtil.newAddCalendarEventIntent(settings.timeZone)

    companion object {
        private val EVENT_SOURCES_PROJECTION =
            arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CALENDAR_COLOR,
                CalendarContract.Calendars.ACCOUNT_NAME,
            )
        const val EVENT_SORT_ORDER = "$START_DAY ASC, $ALL_DAY DESC, $BEGIN ASC "
        // Instances can still include events marked for deletion until the next sync.
        internal const val EVENT_SELECTION =
            "($SELF_ATTENDEE_STATUS != ${Attendees.ATTENDEE_STATUS_DECLINED} OR $SELF_ATTENDEE_STATUS IS NULL) AND " +
                "($DELETED = 0 OR $DELETED IS NULL)"

        fun correctStartOfTimeRangeForQuery(startDateIn: DateTime): DateTime =
            if (startDateIn.isAfter(MyClock.DATETIME_MIN)) {
                startDateIn.minusDays(2)
            } else {
                startDateIn
            }

        val projection: Array<String> =
            run {
                val columnNames: MutableList<String> = ArrayList()
                columnNames.add(CALENDAR_ID)
                columnNames.add(EVENT_ID)
                columnNames.add(STATUS)
                columnNames.add(TITLE)
                columnNames.add(BEGIN)
                columnNames.add(END)
                columnNames.add(ALL_DAY)
                columnNames.add(EVENT_LOCATION)
                columnNames.add(DESCRIPTION)
                columnNames.add(HAS_ALARM)
                columnNames.add(RRULE)
                columnNames.add(DISPLAY_COLOR)
                columnNames.add(CALENDAR_COLOR)
                columnNames.toTypedArray<String>()
            }
    }
}
