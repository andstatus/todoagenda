package org.andstatus.todoagenda.prefs

import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.shouldBe

class FontSettingsTest : AnnotationSpec() {
    @Test
    fun entrySpacingIsParsedAndHasAFallback() {
        EntrySpacing.fromPreferenceValue("compact") shouldBe EntrySpacing.COMPACT
        EntrySpacing.fromPreferenceValue("relaxed") shouldBe EntrySpacing.RELAXED
        EntrySpacing.fromPreferenceValue("unknown") shouldBe EntrySpacing.NORMAL
        EntrySpacing.COMPACT.isCompact shouldBe true
        EntrySpacing.NORMAL.isCompact shouldBe false
    }

    @Test
    fun legacyCompactLayoutIsMigrated() {
        EntrySpacing.fromLegacyCompactLayout(true) shouldBe EntrySpacing.COMPACT
        EntrySpacing.fromLegacyCompactLayout(false) shouldBe EntrySpacing.NORMAL
    }

    @Test
    fun spacingGrowsWithEachOption() {
        EntrySpacing.entries
            .sortedBy { it.verticalPaddingDp }
            .map { it.preferenceValue } shouldBe listOf("compact", "normal", "relaxed", "loose")
        EntrySpacing.NORMAL.verticalPaddingDp shouldBe 2
        EntrySpacing.LOOSE.verticalPaddingDp shouldBe 10
    }

    @Test
    fun fontFamilyDisplayNameIsReadable() {
        WidgetFonts.displayName("sans-serif-condensed") shouldBe "Sans serif condensed"
        WidgetFonts.displayName("serif") shouldBe "Serif"
    }
}
