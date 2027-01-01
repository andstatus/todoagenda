package org.andstatus.todoagenda.widget

import android.content.Context
import android.widget.RemoteViews
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType

abstract class WidgetEntryVisualizer(
    private val type: EventProviderType,
    val settings: InstanceSettings,
) {
    abstract fun getRemoteViews(
        entry: WidgetEntry,
        position: Int,
    ): RemoteViews

    val context: Context
        get() = settings.context

    fun isFor(entry: WidgetEntry): Boolean = entry.source.source.providerType === type
}
