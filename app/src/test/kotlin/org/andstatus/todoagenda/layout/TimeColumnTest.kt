package org.andstatus.todoagenda.layout

import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.shouldBe

class TimeColumnTest : AnnotationSpec() {
    private fun column(lines: Int, vararg times: String) = TimeColumn(times.toSet(), lines) { text ->
        text.lines().maxOf { it.length }.toFloat()
    }

    @Test
    fun keepsMarkersWithTimesAndWrapsBothArrowDirections() {
        val times = arrayOf("1:00 AM - 2:00 AM", "11:30 PM →", "→ 12:30 AM", "8:00 PM", "")
        for (limit in listOf(2, 5)) {
            val result = column(limit, *times)
            result.width shouldBe 8f
            times.map(result::text) shouldBe listOf("1:00 AM\n2:00 AM", "11:30 PM\n→", "→\n12:30 AM", "8:00 PM", "")
        }
    }

    @Test
    fun usesOneLineWhenAnotherEntryAlreadyNeedsThatWidth() {
        val result = column(2, "9:05 →", "10:00 AM", "→ 11:30 AM")
        result.width shouldBe 8f
        result.text("9:05 →") shouldBe "9:05 →"
        result.text("→ 11:30 AM") shouldBe "→\n11:30 AM"
    }

    @Test
    fun oneLinePreservesTheFullRangeAndSeparator() {
        val range = "09:15 - 10:30"
        val result = column(1, range, "→ 10:30")
        result.width shouldBe range.length.toFloat()
        result.text(range) shouldBe range
        result.text("→ 10:30") shouldBe "→ 10:30"
    }
}
