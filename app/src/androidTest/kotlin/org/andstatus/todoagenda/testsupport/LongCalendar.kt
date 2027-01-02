package org.andstatus.todoagenda.testsupport

import org.andstatus.todoagenda.calendar.FakeCalendar
import org.andstatus.todoagenda.prefs.AllDayEventsPlacement
import org.andstatus.todoagenda.prefs.EndedSomeTimeAgo
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.prefs.SnapshotMode
import org.andstatus.todoagenda.provider.EventProviderType
import org.joda.time.DateTimeZone
import org.joda.time.Days

internal fun WidgetTestRig.configureLongCalendar(): OrderedEventSource {
    val today = FakeCalendar.current().today
    val type = EventProviderType.FAKE_CALENDAR
    val source = settings.availableEventSources.single { it.source.providerType == type }
    settings = settings.copy(
        lockedTimeZoneIdIn = DateTimeZone.UTC.id,
        isScrollableLayout = true,
        filterModeIn = FilterMode.NORMAL_FILTER,
        eventsEnded = EndedSomeTimeAgo.SIX_MONTHS,
        eventRange = -Days.daysBetween(today, today.plusMonths(6)).days,
        maxNumberOfEventsIn = -1,
        allDayEventsPlacement = AllDayEventsPlacement.TOP_DAY,
        showEndTime = true,
        showDescription = true,
        showLocation = true,
        indicateAlerts = true,
        indicateRecurring = true,
        activeEventSourcesIn = listOf(source),
        snapshotModeIn = SnapshotMode.LIVE_DATA,
    )
    return source
}
