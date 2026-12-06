package org.andstatus.todoagenda.widget

import android.content.Context
import android.widget.RemoteViews
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProvider

abstract class WidgetEntryVisualizer(
    protected val eventProvider: EventProvider,
) {
    abstract fun getRemoteViews(
        entry: WidgetEntry,
        position: Int,
    ): RemoteViews

    val settings: InstanceSettings
        get() = eventProvider.settings
    val context: Context
        get() = eventProvider.context

    open fun queryEventEntries(): List<WidgetEntry> = emptyList()

    fun isFor(entry: WidgetEntry): Boolean = entry.source.source.providerType === eventProvider.type
}
