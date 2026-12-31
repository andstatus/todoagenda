package org.andstatus.todoagenda.prefs

import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.provider.QueryResult
import org.andstatus.todoagenda.provider.QueryResultsStorage
import org.andstatus.todoagenda.util.MyClock
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import org.junit.Test

class TimeZoneChangeTest {
    @Test
    fun cachedSettingsAndClockFollowDeviceUnlessLocked() {
        val tokyo = DateTimeZone.forID("Asia/Tokyo")
        val berlin = DateTimeZone.forID("Europe/Berlin")
        val previous = MyClock.myDefaultTimeZone
        try {
            MyClock.myDefaultTimeZone = tokyo
            val unlocked = InstanceSettings(contextIn = null, widgetId = 1)
            val locked = unlocked.copy(lockedTimeZoneIdIn = tokyo.id)
            val clock = unlocked.clock
            val recordedZone = DateTimeZone.forID("America/New_York")
            val results = QueryResultsStorage().apply {
                addResult(QueryResult(EventProviderType.EMPTY, 1, DateTime.now(recordedZone)))
            }
            val snapshot = locked.copy(snapshotModeIn = SnapshotMode.SNAPSHOT_TIME, resultsStorage = results)

            for (zone in listOf(tokyo, berlin, tokyo)) {
                MyClock.myDefaultTimeZone = zone
                unlocked.timeZone shouldBe zone
                clock.now().zone shouldBe zone
                clock.startOfToday().zone shouldBe zone
                locked.timeZone shouldBe tokyo
                locked.clock.now().zone shouldBe tokyo
                snapshot.timeZone shouldBe recordedZone
                snapshot.clock.now().zone shouldBe recordedZone
            }
        } finally {
            MyClock.myDefaultTimeZone = previous
        }
    }
}
