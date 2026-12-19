package org.andstatus.todoagenda.calendar

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SharedCalendarsTest {
    private fun row(id: Long, owner: String?, account: String?, access: Int = 500) =
        CalendarCopy(id, owner, account, access)

    @Test
    fun ownerCopyWins() {
        val rows = listOf(row(1, "me@x.com", "other@y.com", 700), row(2, "me@x.com", "me@x.com", 200))
        SharedCalendars.idsToKeep(rows, enabled = true) shouldBe setOf(2L)
    }

    @Test
    fun ownerMatchIsCaseInsensitive() {
        val rows = listOf(row(1, "Me@X.com", "other@y.com"), row(2, "Me@X.com", "me@x.COM"))
        SharedCalendars.idsToKeep(rows, true) shouldBe setOf(2L)
    }

    @Test
    fun withoutAnOwnerCopyTheHighestAccessLevelWins() {
        val rows = listOf(row(1, "me@x.com", "a@y.com", 200), row(2, "me@x.com", "b@y.com", 700))
        SharedCalendars.idsToKeep(rows, true) shouldBe setOf(2L)
    }

    @Test
    fun equalAccessLevelsFallBackToTheLowestId() {
        val rows = listOf(row(9, "me@x.com", "a@y.com", 500), row(4, "me@x.com", "b@y.com", 500))
        SharedCalendars.idsToKeep(rows, true) shouldBe setOf(4L)
    }

    @Test
    fun nullOrBlankOwnerIsLeftAlone() {
        val rows = listOf(row(1, null, "a"), row(2, null, "b"), row(3, " ", "c"), row(4, "", "d"))
        SharedCalendars.idsToKeep(rows, true) shouldBe setOf(1L, 2L, 3L, 4L)
    }

    @Test
    fun aSingleCopyIsUntouched() {
        SharedCalendars.idsToKeep(listOf(row(1, "me@x.com", "other@y.com", 100)), true) shouldBe setOf(1L)
    }

    @Test
    fun differentOwnersAreDifferentCalendars() {
        val rows = listOf(row(1, "a@x.com", "a@x.com"), row(2, "b@x.com", "b@x.com"))
        SharedCalendars.idsToKeep(rows, true) shouldBe setOf(1L, 2L)
    }

    @Test
    fun settingOffKeepsEverything() {
        val rows = listOf(row(1, "me@x.com", "other@y.com"), row(2, "me@x.com", "me@x.com"))
        SharedCalendars.idsToKeep(rows, enabled = false) shouldBe setOf(1L, 2L)
    }

    @Test
    fun aNonOwnerCopyIsKeptWhenTheOwnerCopyIsNotInTheInput() {
        // The caller passes only the calendars the user has active, so a lone selected copy survives
        SharedCalendars.idsToKeep(listOf(row(1, "me@x.com", "other@y.com")), true) shouldBe setOf(1L)
    }
}
