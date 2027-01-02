package org.andstatus.todoagenda.layout

import android.view.View
import android.widget.TextView
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.calendar.CalendarEntry
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.TaskEntry
import org.andstatus.todoagenda.testsupport.WidgetTestBase

class TimeBelowTitleLayoutTest : WidgetTestBase() {
    @Test
    fun eventDetailsShowLocationBelowTitle() {
        val types = setOf(EventProviderType.FAKE_CALENDAR, EventProviderType.FAKE_TASKS)
        testRig.settings = settings.copy(
            activeEventSourcesIn = settings.availableEventSources.filter { it.source.providerType in types },
            eventEntryLayout = EventEntryLayout.TIME_BELOW_TITLE,
            showLocation = true,
            eventRange = 7,
        )
        initialFactory.reload()
        val entries = initialFactory.widgetEntries
        entries.any { it is TaskEntry } shouldBe true
        val location = "Secret cafe, Rhodyho, 4220 Bardejov, Slovakia"
        val event = entries.filterIsInstance<CalendarEntry>().single { it.location == location }
        entries.forEachIndexed { index, entry ->
            if (entry is CalendarEntry || entry is TaskEntry) {
                val row = checkNotNull(initialFactory.collectionRow(index)).apply(testRig.context, null)
                val details = checkNotNull(row.findViewById<TextView>(R.id.event_entry_details))
                if (entry === event) {
                    details.visibility shouldBe View.VISIBLE
                    details.text.toString() shouldContain location
                }
            }
        }
    }
}
