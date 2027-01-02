package org.andstatus.todoagenda.provider

import android.net.Uri
import android.provider.CalendarContract
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldNotBeSameInstanceAs
import org.andstatus.todoagenda.calendar.CalendarEventProvider
import org.andstatus.todoagenda.testsupport.WidgetTestBase

/**
 * @author yvolk@yurivolkov.com
 */
class QueryResultsStorageTest : WidgetTestBase() {
    private val projection = CalendarEventProvider.projection
    private val sortOrder = CalendarEventProvider.EVENT_SORT_ORDER
    private var eventId: Long = 0

    @After
    @Throws(Exception::class)
    override fun tearDown() {
        QueryResultsStorage.setNeedToStoreResults(false, 0)
        super.tearDown()
    }

    @Test
    fun consecutiveQueriesStoreResultsInOrder() {
        val results = QueryResultsStorage()
        val input1 = newResult("")
        results.addResult(input1)
        val input2 = newResult("SOMETHING=1")
        results.addResult(input2)
        testRig.addResults(results)
        testRig.updateAppSettings(TAG)
        QueryResultsStorage.setNeedToStoreResults(true, testRig.widgetId)
        val resolver = MyContentResolver(EventProviderType.CALENDAR, settings)
        val result1 = queryList(resolver, input1.uri, input1.selection)
        val stored1 = QueryResultsStorage.storage.shouldNotBeNull()
            .getResults(EventProviderType.CALENDAR, testRig.widgetId)
        result1 shouldBe input1
        withClue("Results 1 size\n$stored1") {
            stored1.size shouldBe 1
        }
        stored1[0] shouldBe input1
        val result2 = queryList(resolver, input2.uri, input2.selection)
        val stored2 = QueryResultsStorage.storage.shouldNotBeNull()
            .getResults(EventProviderType.CALENDAR, testRig.widgetId)
        result2 shouldBe input2
        withClue("Results 2 size\n$stored2") {
            stored2.size shouldBe 2
        }
        stored2[1] shouldBe input2
        result2 shouldNotBeSameInstanceAs result1
        result1.rows[1].setTitle("Changed title")
        result1 shouldNotBeSameInstanceAs input1
        input1.rows[1].getArray(arrayOf(CalendarContract.Instances.TITLE)).single() shouldBe "Event with all known attributes"
    }

    private fun newResult(selection: String): QueryResult {
        val input = QueryResult(
            EventProviderType.CALENDAR, settings,
            CalendarContract.Instances.CONTENT_URI, projection, selection, null, sortOrder
        )
        val today = settings.clock.now().withTimeAtStartOfDay()
        input.addRow(
            QueryRow().setEventId(++eventId)
                .setTitle("First Event today").setBegin(today.plusHours(8).millis)
        )
        input.addRow(
            QueryRow()
                .setEventId(++eventId)
                .setTitle("Event with all known attributes")
                .setBegin(today.plusHours(12).millis)
                .setEnd(today.plusHours(13).millis)
                .setDisplayColor(0xFF00FF)
                .setAllDay(false)
                .setEventLocation("somewhere")
                .setHasAlarm(true)
                .setRRule("what's this?")
        )
        input.uri shouldBe CalendarContract.Instances.CONTENT_URI
        input.selection shouldBe selection
        return input
    }

    private fun queryList(resolver: MyContentResolver, uri: Uri, selection: String): QueryResult {
        var result = QueryResult(
            EventProviderType.CALENDAR, settings,
            uri, projection, selection, null, sortOrder
        )
        result = resolver.foldEvents(uri, projection, selection, null, sortOrder, result) { rows, cursor ->
            rows.addRow(cursor)
            rows
        }
        result.dropNullColumns()
        return result
    }

    @Test
    fun queryResultsSurviveJsonRoundTrip() {
        val inputs1 = testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.birthday)
        val jsonOutput = inputs1.toJson(testRig.context, testRig.widgetId, true)
        val inputs2 = QueryResultsStorage.fromJson(testRig.widgetId, jsonOutput)
        inputs2 shouldBe inputs1
    }

    companion object {
        private val TAG = QueryResultsStorageTest::class.java.simpleName
    }
}
