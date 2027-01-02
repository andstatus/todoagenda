package org.andstatus.todoagenda.testsupport

import android.util.Log
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.runner.junit4.KotestTestRunner
import org.andstatus.todoagenda.InstanceState
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.prefs.FilterMode
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.updateWidget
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
abstract class WidgetTestBase : AnnotationSpec() {
    protected lateinit var testRig: WidgetTestRig

    /**
     * Factory created in [setUp] for this test.
     * Use it directly to reload and inspect entries independently
     * of widget updates.
     */
    protected lateinit var initialFactory: RemoteViewsFactory

    /**
     * Factory currently registered for the test widget, or [initialFactory]
     * if none is registered.
     *
     * A widget update may replace the registered factory, so this property
     * resolves it on every access.
     */
    protected val factory: RemoteViewsFactory
        get() = RemoteViewsFactory.factories[testRig.widgetId] ?: initialFactory

    @Before
    @Throws(Exception::class)
    open fun setUp() {
        testRig = WidgetTestRig.create()
        initialFactory = RemoteViewsFactory(testRig.context, testRig.widgetId)
    }

    @After
    @Throws(Exception::class)
    open fun tearDown() {
        WidgetTestRig.tearDown()
    }

    @JvmOverloads
    fun dateTime(
        year: Int,
        monthOfYear: Int,
        dayOfMonth: Int,
        hourOfDay: Int = 0,
        minuteOfHour: Int = 0,
    ): DateTime = DateTime(year, monthOfYear, dayOfMonth, hourOfDay, minuteOfHour, 0, 0, testRig.settings.timeZone)

    protected fun playResults(tag: String) {
        Log.d(tag, testRig.widgetId.toString() + " playResults started")
        testRig.updateAppSettings(tag)
        if (testRig.usesActualWidget) {
            InstanceState.clear(testRig.widgetId)
            updateWidget(testRig.context, testRig.widgetId)
            if (!RemoteViewsFactory.factories.containsKey(testRig.widgetId)) {
                waitForRemoteViewsFactoryCreation()
            }
            waitTillWidgetIsUpdated(tag)
            waitTillWidgetIsReloaded(tag)
            waitTillWidgetIsRedrawn(tag)
            mySleep(1000)
            if (InstanceState[testRig.widgetId].listReloaded == 0L) {
                Log.d(tag, testRig.widgetId.toString() + " was not reloaded")
                factory.reload()
            }
        } else {
            factory.reload()
        }
        factory.logWidgetEntries(tag)
        Log.d(tag, testRig.widgetId.toString() + " playResults ended")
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
            if (InstanceState[testRig.widgetId].updated > 0) {
                Log.d(tag, testRig.widgetId.toString() + " updated")
                break
            }
            mySleep(20)
        }
    }

    private fun waitTillWidgetIsReloaded(tag: String?) {
        val start = System.currentTimeMillis()
        while (abs(System.currentTimeMillis() - start) < MAX_MILLIS_TO_WAIT_FOR_LAUNCHER) {
            if (InstanceState[testRig.widgetId].listReloaded > 0) {
                Log.d(tag, testRig.widgetId.toString() + " reloaded")
                break
            }
            mySleep(20)
        }
    }

    private fun waitTillWidgetIsRedrawn(tag: String?) {
        val start = System.currentTimeMillis()
        while (abs(System.currentTimeMillis() - start) < MAX_MILLIS_TO_WAIT_FOR_LAUNCHER) {
            if (InstanceState[testRig.widgetId].listRedrawn > 0) {
                Log.d(tag, testRig.widgetId.toString() + " redrawn")
                break
            }
            mySleep(20)
        }
    }

    protected val settings: InstanceSettings
        get() = testRig.settings

    protected fun ensureNonEmptyResults() {
        testRig.loadResultsAndSettings(org.andstatus.todoagenda.test.R.raw.birthday)
        testRig.settings =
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
        val entry = widgetEntries[ind]
        withClue(entry.toString()) {
            entry.shouldBeInstanceOf<LastEntry>().type shouldBe lastEntryType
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
        val TAG: String = WidgetTestBase::class.java.simpleName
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
