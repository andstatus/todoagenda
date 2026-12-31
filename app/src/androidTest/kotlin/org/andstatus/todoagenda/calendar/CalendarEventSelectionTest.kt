package org.andstatus.todoagenda.calendar

import android.database.sqlite.SQLiteDatabase
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarEventSelectionTest {
    @Test
    fun excludesDeletedAndDeclinedEventsButKeepsMissingFlags() {
        SQLiteDatabase.create(null).use { db ->
            val sql = """
                WITH events(id, ${Events.DELETED}, ${Instances.SELF_ATTENDEE_STATUS}) AS (
                    VALUES (1, 0, ${Attendees.ATTENDEE_STATUS_ACCEPTED}),
                           (2, NULL, NULL),
                           (3, 1, ${Attendees.ATTENDEE_STATUS_ACCEPTED}),
                           (4, 1, NULL),
                           (5, 0, ${Attendees.ATTENDEE_STATUS_DECLINED}),
                           (6, NULL, ${Attendees.ATTENDEE_STATUS_DECLINED})
                )
                SELECT id FROM events WHERE ${CalendarEventProvider.EVENT_SELECTION} ORDER BY id
            """.trimIndent()
            db.rawQuery(sql, null).use { cursor ->
                val ids = buildList {
                    while (cursor.moveToNext()) add(cursor.getInt(0))
                }
                assertEquals(listOf(1, 2), ids)
            }
        }
    }
}
