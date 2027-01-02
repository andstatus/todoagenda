package org.andstatus.todoagenda.calendar

import android.content.ContentUris
import android.content.Intent
import android.provider.CalendarContract
import org.andstatus.todoagenda.util.IntentUtil
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

object CalendarIntentUtil {
    private const val TIME = "time"

    /**
     * https://developer.android.com/guide/topics/providers/calendar-provider.html#intents
     */
    fun newOpenCalendarAtDayIntent(timeMillis: Long): Intent {
        val intent = IntentUtil.newViewIntent()
        val builder = CalendarContract.CONTENT_URI.buildUpon()
        builder.appendPath(TIME)
        ContentUris.appendId(builder, timeMillis)
        intent.setData(builder.build())
        return intent
    }

    fun newViewEventIntent(eventId: Long, startMillis: Long, endMillis: Long): Intent =
        IntentUtil.newViewIntent()
            .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)

    fun newAddCalendarEventIntent(timeZone: DateTimeZone?): Intent {
        val beginTime = DateTime(timeZone).plusHours(1).withMinuteOfHour(0).withSecondOfMinute(0)
            .withMillisOfSecond(0)
        val endTime = beginTime.plusHours(1)
        return IntentUtil.newIntent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginTime.millis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endTime.millis)
    }
}
