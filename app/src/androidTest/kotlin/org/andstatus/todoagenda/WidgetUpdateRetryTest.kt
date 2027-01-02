package org.andstatus.todoagenda

import android.appwidget.AppWidgetManager
import android.os.TransactionTooLargeException
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.provider.QueryResultsStorage
import org.andstatus.todoagenda.testsupport.WidgetTestBase
import org.andstatus.todoagenda.testsupport.configureLongCalendar
import org.andstatus.todoagenda.testsupport.parcelSize

class WidgetUpdateRetryTest : WidgetTestBase() {
    @Test
    fun retriesWithASmallerCollectionAfterTransactionTooLarge() {
        testRig.configureLongCalendar()
        initialFactory.reload()
        val widgetSettings = settings
        val widgetId = widgetSettings.widgetId
        val manager = AppWidgetManager.getInstance(testRig.context)
        val parcelSizes = mutableListOf<Int>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val previousEntries = factory.widgetEntries
            val reloadsBefore = InstanceState[widgetId].listReloaded
            RemoteViewsFactory.sendWidgetUpdate(widgetSettings, widgetSettings.widgetHeaderLayout) { views ->
                parcelSizes.add(parcelSize(views))
                (factory.widgetEntries === previousEntries) shouldBe true
                (InstanceState[widgetId].listReloaded - reloadsBefore) shouldBe 1L
                if (parcelSizes.size == 1) throw TransactionTooLargeException("Simulated first widget update failure")
                if (testRig.usesActualWidget) manager.updateAppWidget(widgetId, views)
            }
            (InstanceState[widgetId].listReloaded - reloadsBefore) shouldBe 1L
            parcelSizes.size shouldBe 2
            (parcelSizes[0] in (200 * 1024 + 1)..(400 * 1024)) shouldBe true
            (parcelSizes[1] in 1..(200 * 1024)) shouldBe true
            factory.truncatedAtStart shouldBe true
            factory.truncatedAtEnd shouldBe true
            val displayed = factory.widgetEntries
            displayed.indexOfFirst { !it.entryDay.isBefore(settings.clock.thisDay()) } shouldBe displayed.size / 2
            requireNotNull(QueryResultsStorage.getNewResults(testRig.context, widgetId))
            (factory.widgetEntries === displayed) shouldBe true
        }
    }
}
