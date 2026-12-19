package org.andstatus.todoagenda

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Parcel
import android.os.TransactionTooLargeException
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
import org.andstatus.todoagenda.util.InstanceId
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
import org.andstatus.todoagenda.widget.WidgetEntryClick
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

    internal data class CollectionWindow(val start: Int, val endExclusive: Int, val total: Int) {
        val size: Int get() = endExclusive - start
        val truncatedAtStart: Boolean get() = start > 0
        val truncatedAtEnd: Boolean get() = endExclusive < total
    }

    @Volatile
    var widgetEntries: List<WidgetEntry> = emptyList()

    @Volatile
    internal var truncatedAtStart = false
        private set

    @Volatile
    internal var truncatedAtEnd = false
        private set

    @Volatile
    private var visualizers: MutableList<WidgetEntryVisualizer> = ArrayList()

    init {
        visualizers.add(LastEntryVisualizer(context, widgetId))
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
        val entries = widgetEntries
        val entry = entries.getOrNull(position)
        if (entry == null) {
            logEvent("no view at:$position, size:${entries.size}")
            return null
        }
        val views = getRemoteViews(entry, position, entries.lastIndex) ?: return null
        views.setOnClickFillInIntent(R.id.event_entry, entry.newOnClickFillInIntent())
        if (position == entries.lastIndex) {
            InstanceState.listRedrawn(widgetId)
        }
        return views
    }

    private fun getRemoteViews(entry: WidgetEntry, position: Int, lastPosition: Int): RemoteViews? {
        val visualizer = visualizers.firstOrNull { it.isFor(entry) }
        if (visualizer == null) {
            logEvent("no visualizer at:$position for $entry")
            return null
        }
        return visualizer.getRemoteViews(entry, position).also { views ->
            RemoteViewsUtil.setEntryPadding(entry.settings, views, isFirst = position == 0, isLast = position == lastPosition)
        }
    }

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

    val todaysOrPastPosition: Int
        get() {
            if (widgetEntries.isEmpty()) return -1

            var pastPosition = 0
            for (ind in 0 until widgetEntries.size - 1) {
                when (widgetEntries[ind].timeSection) {
                    TimeSection.PAST -> pastPosition = ind
                    else -> return ind
                }
            }
            return pastPosition
        }

    val tomorrowsOrLastPosition: Int
        get() {
            for (ind in 0 until widgetEntries.size - 1) {
                if (widgetEntries[ind].timeSection == TimeSection.FUTURE) return ind
            }
            return widgetEntries.size - 1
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
        // The system forwards the update to the launcher in a one-way Binder transaction.
        // Leave room within the smaller shared buffer for asynchronous transactions.
        internal const val COLLECTION_BYTE_BUDGET = 400 * 1024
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
            val usesDirectCollection =
                settings.isScrollableLayout && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val publish: (RemoteViews) -> Unit = { appWidgetManager.updateAppWidget(widgetId, it) }
            return try {
                sendWidgetUpdate(settings, settings.widgetHeaderLayout, publish)
                true
            } catch (e: Exception) {
                Log.w(TAG, "$widgetId Exception in updateWidget, context:$context", e)
                if (settings.widgetHeaderLayout == WidgetHeaderLayout.HIDDEN ||
                    (usesDirectCollection && e.isTransactionTooLarge())
                ) {
                    false
                } else {
                    // A broken optional header must not prevent the rest of the widget from
                    // updating. Retry once with the header hidden; the next regular update will
                    // try the configured header again.
                    try {
                        sendWidgetUpdate(settings, WidgetHeaderLayout.HIDDEN, publish)
                        Log.w(TAG, "$widgetId Widget updated without a header after header failure")
                        true
                    } catch (fallbackException: Exception) {
                        Log.w(TAG, "$widgetId Fallback update without a header failed", fallbackException)
                        false
                    }
                }
            }
        }

        internal fun sendWidgetUpdate(
            settings: InstanceSettings,
            headerLayout: WidgetHeaderLayout,
            publish: (RemoteViews) -> Unit,
        ) {
            val widgetId = settings.widgetId
            val views = buildWidgetRemoteViews(settings, headerLayout)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.isScrollableLayout) {
                sendWidgetEntriesCollection(settings, views, publish)
            } else {
                publish(views)
                factories[widgetId]?.let { factory ->
                    factory.truncatedAtStart = false
                    factory.truncatedAtEnd = false
                }
            }
        }

        private fun Throwable.isTransactionTooLarge(): Boolean =
            generateSequence(this) { it.cause }.any { it is TransactionTooLargeException }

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
            when {
                !settings.isScrollableLayout -> configureWidgetEntriesNonScrollable(settings, rv)
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> configureWidgetEntriesList(settings, rv)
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
            rv.setOnClickPendingIntent(
                viewId,
                getActionPendingIntent(settings, ACTION_OPEN_CALENDAR),
            )
            val formattedDate =
                settings
                    .widgetHeaderDateFormatter()
                    .formatDate(settings.clock.now())
                    .toString()
                    .uppercase(MyLocale.locale)
            RemoteViewsUtil.setText(
                settings,
                rv,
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
                rv.setOnClickPendingIntent(
                    R.id.add_event,
                    getActionPendingIntent(settings, ACTION_ADD_CALENDAR_EVENT),
                )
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
                rv.setOnClickPendingIntent(
                    R.id.add_task,
                    getActionPendingIntent(settings, ACTION_ADD_TASK),
                )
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
            rv.setOnClickPendingIntent(
                R.id.overflow_menu,
                getActionPendingIntent(settings, ACTION_CONFIGURE),
            )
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
        private fun sendWidgetEntriesCollection(
            settings: InstanceSettings,
            base: RemoteViews,
            publish: (RemoteViews) -> Unit,
        ) {
            val factory =
                factories.computeIfAbsent(settings.widgetId) { id ->
                    RemoteViewsFactory(settings.context, id, false)
                }
            factory.onDataSetChanged()
            val entries = factory.widgetEntries
            factory.widgetEntries = emptyList()
            val today = settings.clock.thisDay()
            val todayIndex = entries.indexOfFirst { entry ->
                entry.entryPosition != WidgetEntryPosition.PAST_AND_DUE && !entry.entryDay.isBefore(today)
            }.let { if (it < 0) entries.size else it }
            val viewTypeCount = factory.getViewTypeCount()
            val clickTemplate = getActionPendingIntent(settings, ACTION_VIEW_ENTRY)
            val rows = HashMap<Int, RemoteViews?>()

            fun renderRow(index: Int, position: Int, lastPosition: Int): RemoteViews? {
                val entry = entries[index]
                return factory.getRemoteViews(entry, position, lastPosition)?.also { views ->
                    views.setOnClickFillInIntent(R.id.event_entry, entry.newOnClickFillInIntent())
                }
            }

            fun send(byteBudget: Int): CollectionWindow {
                val (window, views) = fitCollectionToParcel(entries.size, todayIndex, byteBudget) { window ->
                    val items = RemoteCollectionItems.Builder().setViewTypeCount(viewTypeCount)
                    val lastPosition = window.size - 1
                    for (index in window.start until window.endExclusive) {
                        val position = index - window.start
                        val row = if (position == 0 || position == lastPosition) {
                            renderRow(index, position, lastPosition)
                        } else {
                            // Each candidate owns its rows. Android attaches them to its root caches.
                            rows.getOrPut(index) { renderRow(index, position, lastPosition) }?.let { RemoteViews(it) }
                        }
                        row?.let { items.addItem((index + 1).toLong(), it) }
                    }
                    RemoteViews(base).apply {
                        setRemoteAdapter(R.id.event_list, items.build())
                        setPendingIntentTemplate(R.id.event_list, clickTemplate)
                    }
                }
                publish(views)
                return window
            }

            val window = try {
                send(COLLECTION_BYTE_BUDGET)
            } catch (e: Exception) {
                if (!e.isTransactionTooLarge()) throw e
                Log.w(TAG, "${settings.widgetId} Retrying the collection with a smaller Binder payload", e)
                send(COLLECTION_BYTE_BUDGET / 2)
            }
            factory.truncatedAtStart = window.truncatedAtStart
            factory.truncatedAtEnd = window.truncatedAtEnd
            factory.widgetEntries = entries.subList(window.start, window.endExclusive).toList()
            InstanceState.listRedrawn(settings.widgetId)
            Log.d(TAG, "${settings.widgetId} displayed collection: $window")
        }

        internal fun fitCollectionToParcel(
            entryCount: Int,
            todayIndex: Int,
            byteBudget: Int,
            build: (CollectionWindow) -> RemoteViews,
        ): Pair<CollectionWindow, RemoteViews> {
            fun window(count: Int): CollectionWindow {
                // Keep Today in the middle when both sides have rows. Shift toward the
                // populated side when the other side runs out.
                val start = (todayIndex - count / 2).coerceIn(0, entryCount - count)
                return CollectionWindow(start, start + count, entryCount)
            }

            var fitting = 0
            var best: RemoteViews? = null
            var tooLarge = entryCount
            val parcel = Parcel.obtain()
            try {
                fun fits(views: RemoteViews): Boolean {
                    parcel.setDataSize(0)
                    parcel.setDataPosition(0)
                    views.writeToParcel(parcel, 0)
                    return parcel.dataSize() <= byteBudget
                }

                // Find an upper bound without rendering the entire list up front.
                var count = minOf(32, entryCount)
                while (count > fitting) {
                    val candidate = build(window(count))
                    if (!fits(candidate)) {
                        tooLarge = count
                        break
                    }
                    fitting = count
                    best = candidate
                    count += minOf(count, entryCount - count)
                }

                // Measure the whole update, including the header, row IDs and click payloads.
                while (tooLarge - fitting > 1) {
                    val middle = fitting + (tooLarge - fitting) / 2
                    val candidate = build(window(middle))
                    if (fits(candidate)) {
                        fitting = middle
                        best = candidate
                    } else {
                        tooLarge = middle
                    }
                }
                val window = window(fitting)
                return window to (best ?: build(window))
            } finally {
                parcel.recycle()
            }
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
                getActionPendingIntent(settings, ACTION_VIEW_ENTRY),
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
            val entries = factory.widgetEntries
            entries.forEachIndexed { position, entry ->
                factory.getRemoteViews(entry, position, entries.lastIndex)?.let { views ->
                    views.setOnClickPendingIntent(
                        R.id.event_entry,
                        getActionPendingIntent(settings, ACTION_VIEW_ENTRY, entry),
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

        internal fun getActionPendingIntent(
            settings: InstanceSettings,
            action: String,
            entry: WidgetEntry? = null,
        ): PendingIntent {
            // We need unique request codes for each widget
            val requestCode = action.hashCode() + settings.widgetId
            val widgetId = settings.widgetId
            val clickJson = entry?.let { WidgetEntryClick.fromEntry(it).toJson().toString() }
            // PendingIntent identity ignores extras, so direct row clicks also carry the target in the URI.
            val data = "intent:$action:$widgetId" + (clickJson?.let { ":${Uri.encode(it)}" } ?: "")
            val intent =
                Intent(settings.context, WidgetClickActivity::class.java)
                    .setAction(action)
                    .setData(data.toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            if (clickJson != null) {
                intent.putExtra(WidgetEntryClick.EXTRA, clickJson)
            }
            // Collection rows supply their click target through a fill-in intent.
            val mutability =
                if (action == ACTION_VIEW_ENTRY && entry == null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                } else {
                    PendingIntent.FLAG_IMMUTABLE
                }
            return PendingIntent.getActivity(
                settings.context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutability,
            )
        }
    }
}
