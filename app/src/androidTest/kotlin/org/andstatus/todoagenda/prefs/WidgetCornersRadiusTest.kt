package org.andstatus.todoagenda.prefs

import androidx.preference.PreferenceManager
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCornersRadiusTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val key = InstanceSettings.PREF_WIDGET_CORNERS_RADIUS
    private val max = InstanceSettings.PREF_WIDGET_CORNERS_RADIUS_MAX

    @Test
    fun jsonPreservesRadiusAndClampsOutOfRangeValues() {
        val legacy = buildJsonObject { put(InstanceSettings.PREF_SCROLLABLE_LAYOUT, true) }
        assertEquals(-1, InstanceSettings.fromJson(context, null, 1, legacy).widgetCornersRadius)
        for ((input, expected) in listOf(-2 to -1, -1 to -1, 0 to 0, 16 to 16, max to max, max + 1 to max)) {
            val json = buildJsonObject { put(key, input) }
            val settings = InstanceSettings.fromJson(context, null, 1, json)
            assertEquals(expected, settings.widgetCornersRadius)
            assertEquals(JsonPrimitive(expected), settings.toShortJson()[key])
        }
    }

    @Test
    fun applicationPreferencesUseLauncherDefaultAndClampRadius() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val previous = prefs.getString(key, null)
        try {
            for ((input, expected) in listOf(null to -1, "bad" to -1, "-2" to -1, "0" to 0, "16" to 16, "${max + 1}" to max)) {
                prefs.edit().putString(key, input).apply()
                val settings = InstanceSettings.fromApplicationPreferences(context, 1, null)
                assertEquals(expected, settings.widgetCornersRadius)
            }
        } finally {
            prefs.edit().putString(key, previous).apply()
        }
    }
}
