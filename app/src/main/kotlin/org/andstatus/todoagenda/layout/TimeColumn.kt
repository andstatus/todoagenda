package org.andstatus.todoagenda.layout

import org.andstatus.todoagenda.calendar.CalendarEntry.Companion.ARROW
import org.andstatus.todoagenda.calendar.CalendarEntry.Companion.SPACE_DASH_SPACE

/** Choose a shared width first, then use the fewest lines that fit it for each distinct time. */
internal class TimeColumn(
    times: Set<String>,
    maxLines: Int,
    measure: (String) -> Float,
) {
    private val textByTime = mutableMapOf<String, String>()
    val width: Float

    init {
        var requiredWidth = 0f
        val singleLineWidths = mutableMapOf<String, Float>()
        for (time in times) {
            val singleWidth = measure(time)
            // A time and its AM/PM marker are indivisible. Only break between endpoints.
            val wrapped = if (maxLines > 1) {
                time.replace(SPACE_DASH_SPACE, "\n")
                    .replace("$ARROW ", "$ARROW\n")
                    .replace(" $ARROW", "\n$ARROW")
            } else {
                time
            }
            val wrappedWidth = if (wrapped == time) singleWidth else measure(wrapped)
            requiredWidth = maxOf(requiredWidth, minOf(singleWidth, wrappedWidth))
            if (wrappedWidth < singleWidth) {
                singleLineWidths[time] = singleWidth
                textByTime[time] = wrapped
            }
        }
        width = requiredWidth
        // Another row may already have reserved enough space for the full range.
        for ((time, singleWidth) in singleLineWidths) {
            if (singleWidth <= width) textByTime.remove(time)
        }
    }

    fun text(time: String): String = textByTime[time] ?: time
}
