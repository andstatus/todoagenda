package org.andstatus.todoagenda

import android.util.Log
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.runner.junit4.KotestTestRunner
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.FakeCalendarContentProvider
import org.andstatus.todoagenda.widget.LastEntry
import org.andstatus.todoagenda.widget.LastEntryType
import org.andstatus.todoagenda.widget.WidgetEntryPosition
import org.joda.time.DateTime
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * @author yvolk@yurivolkov.com
 */
@RunWith(KotestTestRunner::class)
abstract class BaseWidgetTest : AnnotationSpec() {
    protected lateinit var provider: FakeCalendarContentProvider

    protected lateinit var factory1: RemoteViewsFactory
    val factory: RemoteViewsFactory
        get() {
            val existingFactory = RemoteViewsFactory.factories[provider.widgetId]
            return existingFactory ?: factory1
        }

    @Before
    @Throws(Exception::class)
    open fun setUp() {
        provider = FakeCalendarContentProvider.contentProvider
        factory1 = RemoteViewsFactory(provider.context, provider.widgetId, false)
    }

    @After
    @Throws(Exception::class)
    open fun tearDown() {
        FakeCalendarContentProvider.tearDown()
    }

    @JvmOverloads
    fun dateTime(
        year: Int,
        monthOfYear: Int,
        dayOfMonth: Int,
        hourOfDay: Int = 0,
        minuteOfHour: Int = 0,
    ): DateTime = DateTime(year, monthOfYear, dayOfMonth, hourOfDay, minuteOfHour, 0, 0, provider.settings.timeZone)

    protected fun playResults(tag: String) {
        Log.d(tag, provider.widgetId.toString() + " playResults started")
        provider.updateAppSettings(tag)
        if (provider.usesActualWidget) {
            InstanceState.clear(provider.widgetId)
            updateWidget(provider.context, provider.widgetId)
            if (!RemoteViewsFactory.factories.containsKey(provider.widgetId)) {
                waitForRemoteViewsFactoryCreation()
            }
            waitTillWidgetIsUpdated(tag)
            waitTillWidgetIsReloaded(tag)
            waitTillWidgetIsRedrawn(tag)
            mySleep(1000)
            if (InstanceState[provider.widgetId].listReloaded == 0L) {
                Log.d(tag, provider.widgetId.toString() + " was not reloaded by a Launcher")
                factory.onDataSetChanged()
            }
        } else {
            factory.onDataSetChanged()
        }
        factory.logWidgetEntries(tag)
        Log.d(tag, provider.widgetId.toString() + " playResults ended")
    }

    private fun waitForRemoteViewsFactoryCreation() {
        val start = System.currentTimeMillis()
        while (RemoteViewsFactory.factories[settings.widgetId] == null &&
            abs(System.currentTimeMillis() - start) < MAX_MILLIS_TO_WAIT_FOR_FACTORY_CREATION
        ) {
            mySleep(20)
        }
    }

    private fun waitTillWidgetIsUpdated(tag: String?) {
        val start = System.currentTimeMillis()
        while (abs(System.currentTimeMillis() - start) < MAX_MILLIS_TO_WAIT_FOR_LAUNCHER) {
            if (InstanceState[provider.widgetId].updated > 0) {
                Log.d(tag, provider.widgetId.toString() + " updated")
                break
            }
            mySleep(20)
        }
    }

    private fun waitTillWidgetIsReloaded(tag: String?) {
        val start = System.currentTimeMillis()
        while (abs(System.currentTimeMillis() - start) < MAX_MILLIS_TO_WAIT_FOR_LAUNCHER) {
            if (InstanceState[provider.widgetId].listReloaded > 0) {
                Log.d(tag, provider.widgetId.toString() + " reloaded")
                break
            }
            mySleep(20)
        }
    }

    private fun waitTillWidgetIsRedrawn(tag: String?) {
        val start = System.currentTimeMillis()
        while (abs(System.currentTimeMillis() - start) < MAX_MILLIS_TO_WAIT_FOR_LAUNCHER) {
            if (InstanceState[provider.widgetId].listRedrawn > 0) {
                Log.d(tag, provider.widgetId.toString() + " redrawn")
                break
            }
            mySleep(20)
        }
    }

    protected val settings: InstanceSettings
        get() = provider.settings

    protected fun ensureNonEmptyResults() {
        provider.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.birthday)
        provider.settings =
            settings.copy(
                filterModeIn = FilterMode.NO_FILTERING,
            )
    }

    protected fun assertLastEntry(
        ind: Int,
        lastEntryType: LastEntryType,
    ) {
        val widgetEntries = factory.widgetEntries
        withClue(
            "Expecting $lastEntryType at ${ind + 1}th entry, but found only " +
                "${widgetEntries.size} entries",
        ) {
            widgetEntries.size shouldBeGreaterThan ind
        }
        val lastEntry = widgetEntries[ind] as? LastEntry
        withClue("Expected LastEntry but was: ${widgetEntries[ind]}") {
            lastEntry.shouldNotBeNull()
        }
        withClue(widgetEntries[ind].toString()) {
            lastEntry!!.type shouldBe lastEntryType
        }
    }

    protected fun assertPosition(
        ind: Int,
        position: WidgetEntryPosition,
    ) {
        val widgetEntries = factory.widgetEntries
        withClue(
            "Expecting $position at ${ind + 1}th entry, but found only " +
                "${widgetEntries.size} entries",
        ) {
            widgetEntries.size shouldBeGreaterThan ind
        }
        withClue(widgetEntries[ind].toString()) {
            widgetEntries[ind].entryPosition shouldBe position
        }
    }

    companion object {
        val TAG: String = BaseWidgetTest::class.java.simpleName
        private const val MAX_MILLIS_TO_WAIT_FOR_LAUNCHER = 2000
        private const val MAX_MILLIS_TO_WAIT_FOR_FACTORY_CREATION = 40000

        fun mySleep(millis: Int) {
            try {
                Thread.sleep(millis.toLong())
            } catch (_: InterruptedException) {
                // Ignored
            }
        }
    }
}
