package org.andstatus.todoagenda.task

import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.task.Priority.Companion.priority

class PriorityTest : AnnotationSpec() {
    @Test
    fun missingAndNegativeValuesHaveNoPriority() {
        listOf(null, Int.MIN_VALUE, -1, 0).forEach {
            priority(it).value shouldBe 0
            priority(it) shouldBe Priority.NONE
        }
    }

    @Test
    fun positiveValuesSortBeforeUnspecifiedPriority() {
        val values = listOf(0, 9, 2, Int.MAX_VALUE, 5, 1, 2)
        values.map { priority(it) }.sorted().map { it.value } shouldBe listOf(1, 2, 2, 5, 9, Int.MAX_VALUE, 0)
    }

    @Test
    fun equalPrioritiesCompareByValue() {
        priority(5).compareTo(priority(5)) shouldBe 0
        setOf(priority(5), priority(5)).size shouldBe 1
    }
}
