package org.andstatus.todoagenda.calendar

import android.provider.CalendarContract
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.testsupport.configureLongCalendar
import org.joda.time.DateTimeZone

class FakeCalendarSourceTest : BaseWidgetTest() {
    @Test
    fun onlyTestWidgetsExposeTheFakeCalendar() {
        EventProviderType.FAKE_CALENDAR.hasEventSources() shouldBe false
        val type = EventProviderType.FAKE_CALENDAR
        val source = settings.availableEventSources.single { it.source.providerType == type }
        settings.getActiveEventSources(type) shouldBe listOf(source)

        val ordinaryWidget = settings.copy(proposedInstanceName = "Ordinary widget")
        ordinaryWidget.availableEventSources.none { it.source.providerType == type } shouldBe true
        ordinaryWidget.getActiveEventSources(type).isEmpty() shouldBe true
        (source.source.id < 0) shouldBe true
    }

    @Test
    fun queriesSharedEventsAndLocalOccurrencesAcrossTimeZones() {
        testRig.configureLongCalendar()
        val calendar = FakeCalendar.current()
        val expected = calendar.events.map { it.start.millis }
        for (zone in listOf("Pacific/Kiritimati", "Pacific/Honolulu")) {
            val widget = settings.copy(lockedTimeZoneIdIn = zone)
            val date = widget.clock.now().toLocalDate()
            val midnight = date.toDateTimeAtStartOfDay(widget.timeZone)
            val recorded = listOf(
                midnight, midnight.plusHours(4), midnight.plusHours(8).plusMinutes(5),
                midnight.plusHours(21).plusMinutes(5), date.plusDays(2).toDateTimeAtStartOfDay(DateTimeZone.UTC),
            )
            queryStarts(widget) shouldBe (expected + recorded.map { it.millis }).sorted()
        }
    }

    @Test
    fun selectsOnlyEventsWithTheDefaultCalendarColor() {
        testRig.configureLongCalendar()
        val calendar = FakeCalendar.current()
        val defaultColorSelection =
            "${CalendarContract.Instances.DISPLAY_COLOR} = ${CalendarContract.Instances.CALENDAR_COLOR}"
        val expectedDefaultColors = calendar.events.filter { it.color == FakeCalendar.CALENDAR_COLOR }
        queryStarts(settings, defaultColorSelection) shouldBe expectedDefaultColors.map { it.start.millis }
    }

    private fun queryStarts(widget: InstanceSettings, selection: String? = null): List<Long> {
        val calendar = FakeCalendar.current()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(calendar.events.first().start.millis.toString())
            .appendPath(calendar.events.last().end.millis.toString())
            .build()
        val projection = arrayOf(CalendarContract.Instances.BEGIN)
        return FakeCalendarSource.query(widget, uri, projection, selection).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getLong(0))
            }
        }
    }
}
