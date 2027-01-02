package org.andstatus.todoagenda.prefs

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntrySpacingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun legacyCompactLayoutMigratesAndExplicitSpacingSurvivesSaving() {
        val legacy = buildJsonObject { put(InstanceSettings.PREF_COMPACT_LAYOUT, true) }
        val migrated = InstanceSettings.fromJson(context, null, 1, legacy)
        assertTrue(migrated.isCompactLayout)
        assertEquals(EntrySpacing.COMPACT, migrated.entrySpacing)

        val edited = migrated.copy(entrySpacing = EntrySpacing.NORMAL, fontFamily = "serif")
        val restored = InstanceSettings.fromJson(context, null, 1, edited.toShortJson())
        assertTrue(restored.isCompactLayout)
        assertEquals(EntrySpacing.NORMAL, restored.entrySpacing)
        assertEquals("serif", restored.fontFamily)
    }
}
