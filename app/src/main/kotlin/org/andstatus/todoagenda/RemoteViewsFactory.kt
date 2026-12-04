package org.andstatus.todoagenda

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViews.RemoteCollectionItems
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import org.andstatus.todoagenda.layout.TextShadow
import org.andstatus.todoagenda.layout.TimeSection
import org.andstatus.todoagenda.layout.WidgetHeaderLayout
import org.andstatus.todoagenda.layout.WidgetRootLayout
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.MyLocale
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.prefs.colors.BackgroundColorPref
import org.andstatus.todoagenda.prefs.colors.Shading
import org.andstatus.todoagenda.prefs.colors.TextColorPref
import org.andstatus.todoagenda.util.CalendarIntentUtil
import org.andstatus.todoagenda.util.InstanceId
import org.andstatus.todoagenda.util.IntentUtil
import org.andstatus.todoagenda.util.MyClock
import org.andstatus.todoagenda.util.RemoteViewsUtil
import org.andstatus.todoagenda.util.StringUtil
import org.andstatus.todoagenda.widget.CurrentTimeEntry
import org.andstatus.todoagenda.widget.CurrentTimeVisualizer
import org.andstatus.todoagenda.widget.DayHeader
import org.andstatus.todoagenda.widget.DayHeaderVisualizer
import org.andstatus.todoagenda.widget.LastEntry
import org.andstatus.todoagenda.widget.LastEntryVisualizer
import org.andstatus.todoagenda.widget.WidgetEntry
import org.andstatus.todoagenda.widget.WidgetEntryPosition
import org.andstatus.todoagenda.widget.WidgetEntryVisualizer
import org.joda.time.DateTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.Volatile

class RemoteViewsFactory(
    val context: Context,
    private val widgetId: Int,
    createdByLauncher: Boolean,
) : android.widget.RemoteViewsService.RemoteViewsFactory {
    val instanceId = InstanceId.next()

    @Volatile
    var widgetEntries: List<WidgetEntry> = ArrayList()

    @Volatile
    private var visualizers: MutableList<WidgetEntryVisualizer> = ArrayList()

    init {
        visualizers.add(LastEntryVisualizer(context, widgetId))
        widgetEntries = emptyList()
        logEvent("Init" + if (createdByLauncher) " by Launcher" else "")
    }

    private fun logEvent(message: String) {
        Log.d(TAG, "$widgetId instance:$instanceId $message")
    }

    override fun onCreate() {
        logEvent("onCreate")
    }

    override fun onDestroy() {
        logEvent("onDestroy")
    }

    override fun getCount(): Int {
        logEvent("getCount:" + widgetEntries.size + " " + InstanceState[widgetId].listRedrawn)
        if (widgetEntries.isEmpty()) {
            InstanceState.listRedrawn(widgetId)
        }
        return widgetEntries.size
    }

    override fun getViewAt(position: Int): RemoteViews? {
        if (position < widgetEntries.size) {
            val views = getRemoteViewsAt(position) ?: return null
            val entry = widgetEntries[position]
            views.setOnClickFillInIntent(R.id.event_entry, newOnClickFillInIntent(entry))
            if (position == widgetEntries.size - 1) {
                InstanceState.listRedrawn(widgetId)
            }
            return views
        }
        logEvent("no view at:" + position + ", size:" + widgetEntries.size)
        return null
    }

    internal fun getRemoteViewsAt(position: Int): RemoteViews? {
        if (position < widgetEntries.size) {
            val entry = widgetEntries[position]
            val visualizer = visualizerFor(entry)
            return if (visualizer != null) {
                visualizer.getRemoteViews(entry, position)
            } else {
                logEvent("no visualizer at:$position for $entry")
                null
            }
        }
        logEvent("no view at:" + position + ", size:" + widgetEntries.size)
        return null
    }

    private fun visualizerFor(entry: WidgetEntry?): WidgetEntryVisualizer? {
        for (visualizer in visualizers) {
            if (visualizer.isFor(entry!!)) return visualizer
        }
        return null
    }

    private fun newOnClickFillInIntent(entry: WidgetEntry): Intent =
        entry.newOnClickFillInIntent(visualizerFor(entry)?.newViewEntryIntent(entry))

    private val settings: InstanceSettings
        get() = AllSettings.instanceFromId(context, widgetId)

    override fun onDataSetChanged() {
        logEvent("onDataSetChanged")
        reload()
    }

    private fun reload() {
        visualizers = getVisualizers()
        widgetEntries = queryWidgetEntries(settings)
        InstanceState.listReloaded(widgetId)
        logEvent("reload, visualizers:" + visualizers.size + ", entries:" + widgetEntries.size)
    }

    private fun getVisualizers(): MutableList<WidgetEntryVisualizer> {
        val visualizers: MutableList<WidgetEntryVisualizer> = ArrayList()
        visualizers.add(DayHeaderVisualizer(settings.context, widgetId))
        for (type in settings.typesOfActiveEventProviders) {
            visualizers.add(type.getVisualizer(settings.context, widgetId))
        }
        visualizers.add(CurrentTimeVisualizer(context, widgetId))
        visualizers.add(LastEntryVisualizer(context, widgetId))
        return visualizers
    }

    val todaysPosition: Int
        get() {
            for (ind in 0 until widgetEntries.size - 1) {
                if (widgetEntries[ind].timeSection != TimeSection.PAST) return ind
            }
            return widgetEntries.size - 1
        }
    val tomorrowsPosition: Int
        get() {
            for (ind in 0 until widgetEntries.size - 1) {
                if (widgetEntries[ind].timeSection == TimeSection.FUTURE) return ind
            }
            return if (widgetEntries.isNotEmpty()) 0 else -1
        }

    private fun queryWidgetEntries(settings: InstanceSettings): List<WidgetEntry> {
        val eventEntries: MutableList<WidgetEntry> = ArrayList()
        for (visualizer in visualizers) {
            visualizer.queryEventEntries().let {
                eventEntries.addAll(it)
                if (settings.logEvents) {
                    Log.i("visualizer_query", "$visualizer")
                    it.forEachIndexed { index, entry ->
                        Log.i("visualizer_query", "${index + 1}. $entry")
                    }
                }
            }
        }
        if (settings.logEvents) {
            eventEntries.forEachIndexed { index, entry ->
                Log.i("queryWidgetEntries", "${index + 1}. $entry")
            }
        }
        eventEntries.sort()
        val noHidden: List<WidgetEntry> = eventEntries.filter { it.notHidden() }
        val deduplicated = if (settings.hideDuplicates) filterOutDuplicates(noHidden) else noHidden
        val limited =
            if (settings.maxNumberOfEvents > 0) {
                deduplicated.take(settings.maxNumberOfEvents)
            } else {
                deduplicated
            }
        val now = settings.clock.now()
        for (it in limited) {
            if (it.entryDate >= now) {
                it.showTimeUntil = true
                break
            }
        }
        val withCurrentTime =
            if (settings.showCurrentTimeLine && limited.isNotEmpty()) {
                (limited + CurrentTimeEntry(settings)).sorted()
            } else {
                limited
            }
        val withDayHeaders =
            if (settings.showDayHeaders) addDayHeaders(withCurrentTime) else withCurrentTime
        val withLast =
            LastEntry.getLastEntry(settings, withDayHeaders)?.let {
                withDayHeaders + it
            } ?: withDayHeaders
        return withLast
    }

    private fun filterOutDuplicates(inputEntries: List<WidgetEntry>): MutableList<WidgetEntry> {
        val deduplicated: MutableList<WidgetEntry> = ArrayList()
        val hidden: MutableList<WidgetEntry> = ArrayList()
        for (ind1 in inputEntries.indices) {
            val inputEntry = inputEntries[ind1]
            if (!hidden.contains(inputEntry)) {
                deduplicated.add(inputEntry)
                for (ind2 in ind1 + 1 until inputEntries.size) {
                    val entry2 = inputEntries[ind2]
                    if (!hidden.contains(entry2) && inputEntry.duplicates(entry2)) {
                        hidden.add(entry2)
                    }
                }
            }
        }
        return deduplicated
    }

    private fun addDayHeaders(listIn: List<WidgetEntry>): MutableList<WidgetEntry> {
        val listOut: MutableList<WidgetEntry> = ArrayList()
        if (listIn.isNotEmpty()) {
            var curDayBucket =
                DayHeader(settings, WidgetEntryPosition.DAY_HEADER, MyClock.DATETIME_MIN)
            var pastEventsHeaderAdded = false
            var endOfListHeaderAdded = false
            for (entry in listIn) {
                val nextEntryDay = entry.entryDay
                when (entry.entryPosition) {
                    WidgetEntryPosition.PAST_AND_DUE -> {
                        if (!pastEventsHeaderAdded) {
                            curDayBucket =
                                DayHeader(
                                    settings,
                                    WidgetEntryPosition.PAST_AND_DUE_HEADER,
                                    MyClock.DATETIME_MIN,
                                )
                            listOut.add(curDayBucket)
                            pastEventsHeaderAdded = true
                        }
                    }

                    WidgetEntryPosition.END_OF_LIST -> {
                        if (!endOfListHeaderAdded) {
                            endOfListHeaderAdded = true
                            curDayBucket =
                                DayHeader(
                                    settings,
                                    WidgetEntryPosition.END_OF_LIST_HEADER,
                                    MyClock.DATETIME_MAX,
                                )
                            listOut.add(curDayBucket)
                        }
                    }

                    else -> {
                        if (!nextEntryDay.isEqual(curDayBucket.entryDay)) {
                            if (settings.showDaysWithoutEvents) {
                                addEmptyDayHeadersBetweenTwoDays(
                                    listOut,
                                    curDayBucket.entryDay,
                                    nextEntryDay,
                                )
                            }
                            curDayBucket =
                                DayHeader(settings, WidgetEntryPosition.DAY_HEADER, nextEntryDay)
                            listOut.add(curDayBucket)
                        }
                    }
                }
                listOut.add(entry)
            }
        }
        return listOut
    }

    fun logWidgetEntries(tag: String?) {
        Log.v(tag, "Widget entries: " + widgetEntries.size)
        for (ind in widgetEntries.indices) {
            val widgetEntry = widgetEntries[ind]
            Log.v(tag, String.format("%02d ", ind) + widgetEntry.toString())
        }
    }

    private fun addEmptyDayHeadersBetweenTwoDays(
        entries: MutableList<WidgetEntry>,
        fromDayExclusive: DateTime?,
        toDayExclusive: DateTime?,
    ) {
        var emptyDay = fromDayExclusive!!.plusDays(1)
        val today = settings.clock.now().withTimeAtStartOfDay()
        if (emptyDay.isBefore(today)) {
            emptyDay = today
        }
        while (emptyDay.isBefore(toDayExclusive)) {
            entries.add(DayHeader(settings, WidgetEntryPosition.DAY_HEADER, emptyDay))
            emptyDay = emptyDay.plusDays(1)
        }
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int {
        val result = 14 // Actually this is maximum number of different layoutIDs
        logEvent("getViewTypeCount:$result")
        return result
    }

    override fun getItemId(position: Int): Long {
        logEvent("getItemId: $position")
        return if (position < widgetEntries.size) {
            (position + 1).toLong()
        } else {
            0
        }
    }

    override fun hasStableIds(): Boolean = false

    companion object {
        private val TAG = RemoteViewsFactory::class.java.simpleName
        private val HEADER_DATE_VIEW_IDS =
            intArrayOf(
                R.id.calendar_current_date,
                R.id.calendar_current_date_shadow_dark,
                R.id.calendar_current_date_shadow_light,
            )
        val factories = ConcurrentHashMap<Int, RemoteViewsFactory>()
        private const val MAX_NUMBER_OF_WIDGETS = 100
        private const val REQUEST_CODE_ADD_EVENT = 2
        const val REQUEST_CODE_MIDNIGHT_ALARM = REQUEST_CODE_ADD_EVENT + MAX_NUMBER_OF_WIDGETS
        const val REQUEST_CODE_PERIODIC_ALARM = REQUEST_CODE_MIDNIGHT_ALARM + MAX_NUMBER_OF_WIDGETS
        const val PACKAGE = "org.andstatus.todoagenda"
        const val ACTION_OPEN_CALENDAR = "$PACKAGE.action.OPEN_CALENDAR"
        const val ACTION_GOTO_TODAY = "$PACKAGE.action.GOTO_TODAY"
        const val ACTION_ADD_CALENDAR_EVENT = "$PACKAGE.action.ADD_CALENDAR_EVENT"
        const val ACTION_ADD_TASK = "$PACKAGE.action.ADD_TASK"
        const val ACTION_VIEW_ENTRY = "$PACKAGE.action.VIEW_ENTRY"
        const val ACTION_REFRESH = "$PACKAGE.action.REFRESH"
        const val ACTION_CONFIGURE = "$PACKAGE.action.CONFIGURE"
        const val ACTION_MIDNIGHT_ALARM = "$PACKAGE.action.MIDNIGHT_ALARM"
        const val ACTION_PERIODIC_ALARM = "$PACKAGE.action.PERIODIC_ALARM"

        fun getOnClickIntent(
            widgetId: Int,
            entryId: Long,
        ): Intent? {
            if (widgetId == 0 || entryId == 0L) return null
            val factory = factories[widgetId] ?: return null
            val entry =
                factory.widgetEntries
                    .stream()
                    .filter { we: WidgetEntry? -> we!!.entryId == entryId }
                    .findFirst()
                    .orElse(null)
            factory.logEvent("Clicked entryId:$entryId, entry: $entry")
            if (entry == null) return null
            val visualizer = factory.visualizerFor(entry)
            return visualizer?.newViewEntryIntent(entry)
        }

        fun updateWidget(
            context: Context,
            widgetId: Int,
        ): Boolean {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            if (appWidgetManager == null) {
                Log.d(TAG, "$widgetId updateWidget, appWidgetManager is null, context:$context")
                return false
            }
            val settings =
                try {
                    AllSettings.instanceFromId(context, widgetId)
                } catch (e: Exception) {
                    Log.w(TAG, "$widgetId Unable to load settings in updateWidget", e)
                    return false
                }
            return try {
                val rv = buildWidgetRemoteViews(settings, settings.widgetHeaderLayout)
                appWidgetManager.updateAppWidget(widgetId, rv)
                true
            } catch (e: Exception) {
                Log.w(TAG, "$widgetId Exception in updateWidget, context:$context", e)
                if (settings.widgetHeaderLayout == WidgetHeaderLayout.HIDDEN) {
                    false
                } else {
                    // A broken optional header must not prevent the rest of the widget from
                    // updating. Retry once with the header hidden; the next regular update will
                    // try the configured header again.
                    try {
                        val fallback = buildWidgetRemoteViews(settings, WidgetHeaderLayout.HIDDEN)
                        appWidgetManager.updateAppWidget(widgetId, fallback)
                        Log.w(TAG, "$widgetId Widget updated without a header after header failure")
                        true
                    } catch (fallbackException: Exception) {
                        Log.w(TAG, "$widgetId Fallback update without a header failed", fallbackException)
                        false
                    }
                }
            }
        }

        private fun buildWidgetRemoteViews(
            settings: InstanceSettings,
            headerLayout: WidgetHeaderLayout,
        ): RemoteViews {
            val layout =
                WidgetRootLayout.forWidget(
                    settings.isScrollableLayout,
                    headerLayout,
                )
            val rv = RemoteViews(settings.context.packageName, layout.layoutId)
            Log.d(TAG, "${settings.widgetId} updateWidget, root layout:${layout.name}")
            RemoteViewsUtil.setBackgroundColor(
                rv,
                R.id.widget_parent,
                settings.colors().widgetBackgroundColor,
            )
            configureWidgetHeader(settings, rv, headerLayout)
            if (settings.isScrollableLayout) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    configureWidgetEntriesCollection(settings, rv)
                } else {
                    configureWidgetEntriesList(settings, rv)
                }
            } else {
                configureWidgetEntriesNonScrollable(settings, rv)
            }
            return rv
        }

        private fun configureWidgetHeader(
            settings: InstanceSettings,
            rv: RemoteViews,
            headerLayout: WidgetHeaderLayout,
        ) {
            Log.d(
                TAG,
                settings.widgetId.toString() + " configureWidgetHeader, layout:" + headerLayout,
            )
            if (headerLayout == WidgetHeaderLayout.HIDDEN) return

            RemoteViewsUtil.setBackgroundColor(
                rv,
                R.id.action_bar,
                settings.colors().getBackgroundColor(BackgroundColorPref.WIDGET_HEADER),
            )
            configureCurrentDate(settings, rv)
            setActionIcons(settings, rv)
            configureGotoToday(settings, rv)
            configureAddCalendarEvent(settings, rv)
            configureAddTask(settings, rv)
            configureRefresh(settings, rv)
            configureOverflowMenu(settings, rv)
        }

        private fun configureCurrentDate(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            val viewId =
                when (settings.colors().textShadow) {
                    TextShadow.NO_SHADOW -> R.id.calendar_current_date
                    TextShadow.DARK_SHADOW -> R.id.calendar_current_date_shadow_dark
                    TextShadow.LIGHT_SHADOW -> R.id.calendar_current_date_shadow_light
                }
            for (id in HEADER_DATE_VIEW_IDS) {
                rv.setViewVisibility(id, if (id == viewId) View.VISIBLE else View.GONE)
            }
            getActivityPendingIntent(
                settings,
                ACTION_OPEN_CALENDAR,
                CalendarIntentUtil.newOpenCalendarAtDayIntent(DateTime(settings.timeZone)),
            )?.let { rv.setOnClickPendingIntent(viewId, it) }
            val formattedDate =
                settings
                    .widgetHeaderDateFormatter()
                    .formatDate(settings.clock.now())
                    .toString()
                    .uppercase(MyLocale.locale)
            rv.setTextViewText(
                viewId,
                if (StringUtil.isEmpty(formattedDate)) "                    " else formattedDate,
            )
            RemoteViewsUtil.setTextSize(settings, rv, viewId, R.dimen.widget_header_title)
            RemoteViewsUtil.setTextColor(
                settings,
                TextColorPref.WIDGET_HEADER,
                rv,
                viewId,
                R.attr.header,
            )
        }

        private fun setActionIcons(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            val themeContext =
                settings.colors().getThemeContext(settings.context, TextColorPref.WIDGET_HEADER)
            RemoteViewsUtil.setImageFromAttr(
                themeContext,
                rv,
                R.id.go_to_today,
                R.attr.header_action_go_to_today,
            )
            RemoteViewsUtil.setImageFromAttr(
                themeContext,
                rv,
                R.id.add_event,
                R.attr.header_action_add_event,
            )
            RemoteViewsUtil.setImageFromAttr(
                themeContext,
                rv,
                R.id.add_task,
                R.attr.header_action_add_task,
            )
            RemoteViewsUtil.setImageFromAttr(
                themeContext,
                rv,
                R.id.refresh,
                R.attr.header_action_refresh,
            )
            RemoteViewsUtil.setImageFromAttr(
                themeContext,
                rv,
                R.id.overflow_menu,
                R.attr.header_action_overflow,
            )
            val shading = settings.colors().getShading(TextColorPref.WIDGET_HEADER)
            var alpha = 255
            if (shading == Shading.DARK || shading == Shading.LIGHT) {
                alpha = 154
            }
            RemoteViewsUtil.setAlpha(rv, R.id.go_to_today, alpha)
            RemoteViewsUtil.setAlpha(rv, R.id.add_event, alpha)
            RemoteViewsUtil.setAlpha(rv, R.id.add_task, alpha)
            RemoteViewsUtil.setAlpha(rv, R.id.refresh, alpha)
            RemoteViewsUtil.setAlpha(rv, R.id.overflow_menu, alpha)
        }

        private fun configureAddCalendarEvent(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            if (settings.getFirstSource(true) === OrderedEventSource.EMPTY) {
                rv.setViewVisibility(R.id.add_event, View.GONE)
            } else {
                rv.setViewVisibility(R.id.add_event, View.VISIBLE)
                val addEventIntent =
                    settings
                        .getFirstSource(true)
                        .source.providerType
                        .getEventProvider(settings.context, settings.widgetId)
                        .addEventIntent
                getActivityPendingIntent(settings, ACTION_ADD_CALENDAR_EVENT, addEventIntent)
                    ?.let { rv.setOnClickPendingIntent(R.id.add_event, it) }
                RemoteViewsUtil.setHeaderButtonSize(settings, rv, R.id.add_event)
            }
        }

        private fun configureAddTask(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            if (settings.getFirstSource(false) === OrderedEventSource.EMPTY) {
                rv.setViewVisibility(R.id.add_task, View.GONE)
            } else {
                rv.setViewVisibility(R.id.add_task, View.VISIBLE)
                val addTaskIntent =
                    settings
                        .getFirstSource(false)
                        .source.providerType
                        .getEventProvider(settings.context, settings.widgetId)
                        .addEventIntent
                getActivityPendingIntent(settings, ACTION_ADD_TASK, addTaskIntent)
                    ?.let { rv.setOnClickPendingIntent(R.id.add_task, it) }
                RemoteViewsUtil.setHeaderButtonSize(settings, rv, R.id.add_task)
            }
        }

        private fun configureRefresh(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            rv.setOnClickPendingIntent(
                R.id.refresh,
                getActionPendingIntent(settings, ACTION_REFRESH),
            )
            RemoteViewsUtil.setHeaderButtonSize(settings, rv, R.id.refresh)
        }

        private fun configureOverflowMenu(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            getActivityPendingIntent(
                settings,
                ACTION_CONFIGURE,
                MainActivity.intentToConfigure(settings.context, settings.widgetId),
            )?.let { rv.setOnClickPendingIntent(R.id.overflow_menu, it) }
            RemoteViewsUtil.setHeaderButtonSize(settings, rv, R.id.overflow_menu)
        }

        /**
         * Builds collection items directly instead of using a legacy ListView adapter.
         *
         * Starting with Android 15, AppWidgetManager asynchronously converts legacy list adapters
         * to RemoteCollectionItems before sending an update. That conversion can be delayed while
         * the provider process is cached, so static widget content (the header) is not updated
         * together with the list. Direct items keep the whole widget update synchronous.
         */
        @RequiresApi(Build.VERSION_CODES.S)
        private fun configureWidgetEntriesCollection(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            val factory =
                factories.computeIfAbsent(settings.widgetId) { id ->
                    RemoteViewsFactory(settings.context, id, false)
                }
            factory.onDataSetChanged()
            val items =
                RemoteCollectionItems
                    .Builder()
                    .setHasStableIds(false)
                    .setViewTypeCount(factory.getViewTypeCount())
            factory.widgetEntries.forEachIndexed { position, entry ->
                factory.getRemoteViewsAt(position)?.let { views ->
                    // Collection children cannot have their own PendingIntent; the click is
                    // resolved by the pending intent template on the ListView below.
                    views.setOnClickFillInIntent(R.id.event_entry, factory.newOnClickFillInIntent(entry))
                    items.addItem(factory.getItemId(position), views)
                }
            }
            rv.setRemoteAdapter(R.id.event_list, items.build())
            rv.setPendingIntentTemplate(
                R.id.event_list,
                getEntryTemplatePendingIntent(settings),
            )
            InstanceState.listRedrawn(settings.widgetId)
            Log.d(TAG, "${settings.widgetId} configureWidgetEntriesCollection, items:${factory.widgetEntries.size}")
        }

        private fun configureWidgetEntriesList(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            val intent = Intent(settings.context, RemoteViewsService::class.java)
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, settings.widgetId)
            intent.setData(Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME)))
            rv.setRemoteAdapter(R.id.event_list, intent)
            rv.setPendingIntentTemplate(
                R.id.event_list,
                getEntryTemplatePendingIntent(settings),
            )
        }

        private fun configureWidgetEntriesNonScrollable(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            val factory =
                factories.computeIfAbsent(settings.widgetId) { id ->
                    RemoteViewsFactory(settings.context, id, false)
                }
            factory.onDataSetChanged()
            rv.removeAllViews(R.id.event_list)
            factory.widgetEntries.forEachIndexed { position, entry ->
                factory.getRemoteViewsAt(position)?.let { views ->
                    views.setOnClickPendingIntent(
                        R.id.event_entry,
                        getEntryPendingIntent(settings, position, factory.newOnClickFillInIntent(entry)),
                    )
                    rv.addView(R.id.event_list, views)
                }
            }
            InstanceState.listRedrawn(settings.widgetId)
        }

        private fun configureGotoToday(
            settings: InstanceSettings,
            rv: RemoteViews,
        ) {
            rv.setViewVisibility(
                R.id.go_to_today,
                if (settings.isScrollableLayout) View.VISIBLE else View.GONE,
            )
            rv.setOnClickPendingIntent(
                R.id.go_to_today,
                getActionPendingIntent(settings, ACTION_GOTO_TODAY),
            )
            RemoteViewsUtil.setHeaderButtonSize(settings, rv, R.id.go_to_today)
        }

        /**
         * A row of a non-scrollable layout gets its own pending intent, so the destination may be
         * passed untouched. An activity pending intent is used, because since Android 17
         * a background process isn't allowed to start an activity (see issue #210).
         */
        private fun getEntryPendingIntent(
            settings: InstanceSettings,
            position: Int,
            fillInIntent: Intent,
        ): PendingIntent {
            val requestCode = ACTION_VIEW_ENTRY.hashCode() + settings.widgetId * MAX_NUMBER_OF_WIDGETS + position
            val intent =
                Intent(settings.context.applicationContext, WidgetClickActivity::class.java)
                    .setAction(ACTION_VIEW_ENTRY)
                    .setData(("intent:" + ACTION_VIEW_ENTRY.lowercase(MyLocale.locale) + settings.widgetId).toUri())
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, settings.widgetId)
                    .putExtras(fillInIntent)
            return PendingIntent.getActivity(
                settings.context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        /**
         * A click on a row of a scrollable layout is resolved by the widget host: it merges this
         * template with the row's fill-in intent, which carries the destination of the row.
         */
        private fun getEntryTemplatePendingIntent(settings: InstanceSettings): PendingIntent {
            val requestCode = ACTION_VIEW_ENTRY.hashCode() + settings.widgetId
            val intent =
                Intent(settings.context.applicationContext, WidgetClickActivity::class.java)
                    .setAction(ACTION_VIEW_ENTRY)
                    .setData(("intent:" + ACTION_VIEW_ENTRY.lowercase(MyLocale.locale) + settings.widgetId).toUri())
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, settings.widgetId)
            // A mutable pending intent is required, because the widget host adds the row's data
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags += PendingIntent.FLAG_MUTABLE
            }
            return PendingIntent.getActivity(settings.context, requestCode, intent, flags)
        }

        /**
         * Actions, which only update the widget. They don't open any screen, so no activity
         * restrictions apply and a broadcast is enough.
         */
        fun getActionPendingIntent(
            settings: InstanceSettings,
            action: String,
        ): PendingIntent {
            // We need unique request codes for each widget
            val requestCode = action.hashCode() + settings.widgetId
            val intent =
                Intent(settings.context.applicationContext, EnvironmentChangedReceiver::class.java)
                    .setAction(action)
                    .setData(("intent:" + action.lowercase(MyLocale.locale) + settings.widgetId).toUri())
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, settings.widgetId)
            return PendingIntent.getBroadcast(
                settings.context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        /**
         * An action, which opens a screen. Such a click must be dispatched by an activity pending
         * intent: since Android 17 a background process (a broadcast receiver in particular)
         * isn't allowed to start an activity (see issue #210).
         */
        private fun getActivityPendingIntent(
            settings: InstanceSettings,
            action: String,
            activityIntent: Intent?,
        ): PendingIntent? {
            if (activityIntent == null) return null
            val requestCode = action.hashCode() + settings.widgetId
            val toStart =
                if (activityIntent.component != null) {
                    activityIntent
                } else {
                    IntentUtil.firstResolvable(
                        settings.context,
                        activityIntent,
                        CalendarIntentUtil.newOpenCalendarAtDayIntent(DateTime(settings.timeZone)),
                    )
                } ?: return null
            return PendingIntent.getActivity(
                settings.context,
                requestCode,
                toStart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
