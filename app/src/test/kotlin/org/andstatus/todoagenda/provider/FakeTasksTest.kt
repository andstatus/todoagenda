package org.andstatus.todoagenda.provider

import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.shouldBe
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

class FakeTasksTest : AnnotationSpec() {
    private val zone = DateTimeZone.forID("America/New_York")
    private val beforeDst = DateTime(2026, 3, 7, 23, 45, zone)

    @Test
    fun keepsLocalTimesAcrossDaylightSavingChange() {
        val tasks = FakeTasks.tasksFor(beforeDst).associateBy { it.id }
        val task = tasks.getValue(12)
        task.start shouldBe DateTime(2026, 3, 7, 7, 0, zone)
        task.due shouldBe DateTime(2026, 3, 8, 10, 0, zone)
        tasks.getValue(6).start shouldBe null
        tasks.getValue(8).due shouldBe null
        FakeTasks.tasksFor(beforeDst.plusMinutes(30)).single { it.id == 12L }.start shouldBe
            DateTime(2026, 3, 8, 7, 0, zone)
    }

    @Test
    fun prioritiesStayFixedForEachTaskAcrossDatesAndZones() {
        fun priorities(now: DateTime) = FakeTasks.tasksFor(now).associate { it.id to it.priority.value }
        val expected = mapOf(
            3L to 5, 4L to 1, 5L to 9, 6L to 5, 7L to 1, 8L to 9, 9L to 5, 10L to 9,
            11L to 1, 12L to 0, 13L to 1, 14L to 9, 15L to 5, 16L to 9, 17L to 1, 18L to 5,
        )
        priorities(beforeDst) shouldBe expected
        priorities(beforeDst.plusYears(1).withZone(DateTimeZone.UTC)) shouldBe expected
    }
}
