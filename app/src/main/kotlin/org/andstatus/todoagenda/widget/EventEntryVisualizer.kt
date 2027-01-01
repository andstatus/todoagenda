package org.andstatus.todoagenda.widget

import android.widget.RemoteViews
import org.andstatus.todoagenda.layout.EventEntryLayoutApplier
import org.andstatus.todoagenda.provider.EventProvider

abstract class EventEntryVisualizer(
    eventProvider: EventProvider,
    private val layout: EventEntryLayoutApplier,
) : WidgetEntryVisualizer(eventProvider.type, eventProvider.settings) {

    override fun getRemoteViews(
        entry: WidgetEntry,
        position: Int,
    ): RemoteViews =
        RemoteViews(context.packageName, settings.eventEntryLayout.widgetLayout.shadowed(settings.colors().textShadow)).also {
            setIcon(entry, it)
            layout.apply(entry, it)
            setIndicators(entry, it)
        }

    abstract fun setIcon(
        entry: WidgetEntry,
        rv: RemoteViews,
    )

    abstract fun setIndicators(
        entry: WidgetEntry?,
        rv: RemoteViews,
    )
}
