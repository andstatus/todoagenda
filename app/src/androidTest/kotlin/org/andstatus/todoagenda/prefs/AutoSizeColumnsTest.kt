package org.andstatus.todoagenda.prefs

import android.content.Intent
import androidx.preference.CheckBoxPreference
import androidx.preference.ListPreference
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.WidgetConfigurationActivity
import org.andstatus.todoagenda.layout.EventEntryLayout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSizeColumnsTest {
    @Test
    fun disabledAutoSizingSurvivesSaving() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fixed = InstanceSettings(
            contextIn = context,
            widgetId = 1,
            eventEntryLayout = EventEntryLayout.ONE_LINE,
            autoSizeColumns = false,
        )
        assertFalse(InstanceSettings.fromJson(context, null, fixed.widgetId, fixed.toShortJson()).autoSizeColumns)
    }

    @Test
    fun layoutControlsVisibilityAndPreservesChoice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val widgetId = generateSequence(893521) { it + 1 }.first { it !in AllSettings.getInstances(context) }
        val originalId = ApplicationPreferences.getWidgetId(context)
        val settings = InstanceSettings(contextIn = context, widgetId = widgetId)
        AllSettings.addOrReplace("AutoSizeColumnsTest", context, settings)
        try {
            val intent = WidgetConfigurationActivity.intentToStartMe(context, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ActivityScenario.launch<WidgetConfigurationActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    val fragment = LayoutPreferencesFragment()
                    activity.supportFragmentManager.beginTransaction()
                        .replace(R.id.settings_container, fragment).commitNow()
                    val layout = requireNotNull(fragment.findPreference<ListPreference>(InstanceSettings.PREF_EVENT_ENTRY_LAYOUT))
                    val option = requireNotNull(fragment.findPreference<CheckBoxPreference>(InstanceSettings.PREF_AUTO_SIZE_COLUMNS))
                    assertFalse(option.isVisible)
                    layout.value = EventEntryLayout.ONE_LINE.value
                    assertTrue(option.isVisible)
                    assertTrue(option.isChecked)
                    option.performClick()
                    layout.value = EventEntryLayout.TIME_BELOW_TITLE.value
                    assertFalse(option.isVisible)
                    layout.value = EventEntryLayout.ONE_LINE.value
                    assertTrue(option.isVisible)
                    assertFalse(option.isChecked)
                }
            }
            assertFalse(AllSettings.instanceFromId(context, widgetId).autoSizeColumns)
            ApplicationPreferences.fromInstanceSettings(context, widgetId)
            assertFalse(ApplicationPreferences.getBoolean(context, InstanceSettings.PREF_AUTO_SIZE_COLUMNS, true))
        } finally {
            AllSettings.delete(context, widgetId)
            if (originalId in AllSettings.loadedInstances.keys) {
                ApplicationPreferences.fromInstanceSettings(context, originalId)
            }
        }
    }
}
