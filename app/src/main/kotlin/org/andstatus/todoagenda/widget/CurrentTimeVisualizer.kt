package org.andstatus.todoagenda.widget

import android.widget.RemoteViews
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.layout.WidgetLayout
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.colors.BackgroundColorPref
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.util.RemoteViewsUtil

/**
 * @author yvolk@yurivolkov.com
 */
class CurrentTimeVisualizer(
    settings: InstanceSettings,
) : WidgetEntryVisualizer(EventProviderType.CURRENT_TIME, settings) {
    override fun getRemoteViews(
        eventEntry: WidgetEntry,
        position: Int,
    ): RemoteViews {
        val entry = eventEntry as CurrentTimeEntry
        val rv = RemoteViews(context.packageName, WidgetLayout.CURRENT_TIME_LINE.shadowed(settings.colors().textShadow))
        listOf(R.id.current_time_line, R.id.current_time_line_dot).forEach { id ->
            RemoteViewsUtil.setBackgroundColor(
                rv,
                id,
                settings.colors().getBackgroundColor(BackgroundColorPref.CURRENT_TIME),
            )
        }
        RemoteViewsUtil.setBackgroundColor(rv, R.id.event_entry, settings.colors().getEntryBackgroundColor(entry))
        return rv
    }
}
