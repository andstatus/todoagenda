package org.andstatus.todoagenda

import io.kotest.assertions.assertSoftly
import io.kotest.common.KotestInternal
import io.kotest.core.names.TestNameBuilder
import io.kotest.core.spec.TestDefinition
import io.kotest.core.spec.TestDefinitionBuilder
import io.kotest.core.test.TestType
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.prefs.AllDayEventsPlacement
import org.andstatus.todoagenda.prefs.EndedSomeTimeAgo
import org.andstatus.todoagenda.prefs.LastEntryAppearance
import org.andstatus.todoagenda.prefs.WidgetFonts
import org.andstatus.todoagenda.prefs.dateformat.DateFormatType
import org.andstatus.todoagenda.prefs.dateformat.DateFormatValue
import org.andstatus.todoagenda.testsupport.BaseWidgetTest
import org.andstatus.todoagenda.widget.LastEntryType
import org.andstatus.todoagenda.widget.LastEntryType.END_OF_LIST
import org.andstatus.todoagenda.widget.LastEntryType.NO_EVENTS
import org.andstatus.todoagenda.widget.LastEntryType.NO_UPCOMING
import org.joda.time.LocalDateTime

/**
 * @author yvolk@yurivolkov.com
 */
class BirthdayTest : BaseWidgetTest() {
    private data class Case(
        val now: LocalDateTime,
        val eventsEnded: EndedSomeTimeAgo = EndedSomeTimeAgo.NONE,
        val showPastEventsWithDefaultColor: Boolean = false,
        val lastEntryAppearance: LastEntryAppearance = LastEntryAppearance.WITH_MESSAGE,
        val fontFamily: String = "",
        val entriesWithoutLastExpected: Int,
        val lastEntryTypeExpected: LastEntryType? = null,
    )

    private val fontFamilies = listOf("") + WidgetFonts.availableFamilies

    @OptIn(KotestInternal::class)
    override fun tests(): List<TestDefinition> =
        listOf(
            Case(
                now = LocalDateTime(2015, 8, 1, 17, 0),
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_UPCOMING,
            ),
            Case(
                now = LocalDateTime(2015, 8, 9, 23, 59),
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_UPCOMING,
            ),
            Case(
                // The range ends at now + 30 days - 1 ms and must extend past the event's start.
                now = LocalDateTime(2015, 8, 10, 0, 0).plusMillis(2),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 8, 10, 0, 1),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 8, 17, 0),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 8, 23, 30),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 9, 0, 30),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 9, 11, 0),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 9, 17, 0),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 9, 23, 30),
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 9, 23, 30),
                lastEntryAppearance = LastEntryAppearance.HIDDEN,
                entriesWithoutLastExpected = 2,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 0, 30),
                lastEntryAppearance = LastEntryAppearance.HIDDEN,
                entriesWithoutLastExpected = 0,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 0, 30),
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_UPCOMING,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 11, 0),
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_UPCOMING,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 0, 30),
                eventsEnded = EndedSomeTimeAgo.ONE_HOUR,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 1, 30),
                eventsEnded = EndedSomeTimeAgo.ONE_HOUR,
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_EVENTS,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 1, 30),
                eventsEnded = EndedSomeTimeAgo.TODAY,
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_EVENTS,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 1, 30),
                eventsEnded = EndedSomeTimeAgo.FOUR_HOURS,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 3, 59),
                eventsEnded = EndedSomeTimeAgo.FOUR_HOURS,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 4, 0),
                eventsEnded = EndedSomeTimeAgo.FOUR_HOURS,
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_EVENTS,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 4, 0),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 11, 0),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 17, 0),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 10, 23, 30),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                entriesWithoutLastExpected = 2,
                lastEntryTypeExpected = END_OF_LIST,
            ),
            Case(
                now = LocalDateTime(2015, 9, 11, 0, 0),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_EVENTS,
            ),
            Case(
                now = LocalDateTime(2015, 9, 11, 0, 30),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_EVENTS,
            ),
            Case(
                now = LocalDateTime(2015, 9, 11, 0, 30),
                eventsEnded = EndedSomeTimeAgo.YESTERDAY,
                showPastEventsWithDefaultColor = true,
                entriesWithoutLastExpected = 0,
                lastEntryTypeExpected = NO_EVENTS,
            ),
        ).mapIndexed { index, baseCase ->
            val case = baseCase.copy(fontFamily = fontFamilies[index % fontFamilies.size])
            val name =
                "${case.now}" +
                    (if (case.eventsEnded == EndedSomeTimeAgo.NONE) "" else ", ${case.eventsEnded}") +
                    (if (case.showPastEventsWithDefaultColor) ", pastColor" else "") +
                    ", ${case.fontFamily.ifEmpty { "default" }}" +
                    ", ${case.entriesWithoutLastExpected}" +
                    ", ${case.lastEntryTypeExpected ?: "hidden"}"
            val testName = TestNameBuilder.builder(name).build()
            TestDefinitionBuilder
                .builder(testName, TestType.Test)
                .build { checkBirthdayVisibility(case) }
        }

    private fun checkBirthdayVisibility(case: Case) {
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.birthday)
        testRig.settings =
            settings.copy(
                fontFamily = case.fontFamily,
                widgetHeaderDateFormat = DateFormatValue.of(DateFormatType.CUSTOM, "YYYY-MM-dd"),
                allDayEventsPlacement = AllDayEventsPlacement.TOP_DAY,
                lastEntryAppearance = case.lastEntryAppearance,
                eventsEnded = case.eventsEnded,
                showPastEventsWithDefaultColor = case.showPastEventsWithDefaultColor,
                eventRange = 30,
                showCurrentTimeLine = false,
            )
        testRig.setExecutedAt(case.now.toDateTime(settings.timeZone))
        playResults(TAG)
        assertSoftly {
            factory.widgetEntries.size shouldBe
                (case.entriesWithoutLastExpected + (if (case.lastEntryTypeExpected == null) 0 else 1))
            if (case.entriesWithoutLastExpected > 0) {
                val birthday = factory.widgetEntries[1] as CalendarEntry
                birthday.entryDate.dayOfMonth().get() shouldBe 9
                birthday.entryDate.hourOfDay().get() shouldBe 0
                birthday.entryDate.minuteOfHour().get() shouldBe 0
                birthday.entryDate.millisOfDay().get() shouldBe 0
                birthday.allDay shouldBe true
                birthday.settings.fontFamily shouldBe case.fontFamily
            }
            case.lastEntryTypeExpected?.let { assertLastEntry(case.entriesWithoutLastExpected, it) }
        }
    }
}
