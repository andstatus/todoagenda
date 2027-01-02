package org.andstatus.todoagenda.provider

import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.prefs.SnapshotMode
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.testsupport.configureLongCalendar

class SnapshotReplayTest : BaseWidgetTest() {
    @Test
    fun replaysTheSameCalendarEntriesAsTheLiveQuery() {
        val source = testRig.configureLongCalendar()
        initialFactory.reload()
        val liveEntries = initialFactory.widgetEntries.filterIsInstance<CalendarEntry>()
            .filter { it.source == source }
        liveEntries.isNotEmpty() shouldBe true
        val context = testRig.context
        val widgetId = testRig.widgetId
        val liveSettings = settings
        val captured = requireNotNull(QueryResultsStorage.getNewResults(context, widgetId))
        val json = captured.toJson(context, widgetId, withSettings = true)
        val snapshot = WidgetData.fromJson(json).getSettingsForWidget(context, liveSettings, widgetId)
            .copy(snapshotModeIn = SnapshotMode.SNAPSHOT_TIME)
        snapshot.hasResults shouldBe true
        snapshot.isSnapshotMode shouldBe true
        snapshot.getActiveEventSources(EventProviderType.FAKE_CALENDAR).single().source.id shouldBe source.source.id
        try {
            testRig.settings = snapshot
            initialFactory.reload()
            val replayed = initialFactory.widgetEntries.filterIsInstance<CalendarEntry>()
                .filter { it.source.source.providerType == EventProviderType.FAKE_CALENDAR }
            replayed.map { it.event } shouldBe liveEntries.map { it.event }
            replayed.map { it.title to it.event.color } shouldBe liveEntries.map { it.title to it.event.color }
        } finally {
            testRig.settings = liveSettings
        }
    }
}
