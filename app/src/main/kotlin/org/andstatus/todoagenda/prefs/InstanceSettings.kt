package org.andstatus.todoagenda.prefs

import android.content.Context
import android.content.res.Configuration
import android.util.Log
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.layout.EventEntryLayout
import org.andstatus.todoagenda.layout.WidgetHeaderLayout
import org.andstatus.todoagenda.prefs.colors.ColorSettingsSource
import org.andstatus.todoagenda.prefs.colors.ColorTheme
import org.andstatus.todoagenda.prefs.colors.ColorThemes
import org.andstatus.todoagenda.prefs.colors.DarkLightTheme
import org.andstatus.todoagenda.prefs.dateformat.DateFormatType
import org.andstatus.todoagenda.prefs.dateformat.DateFormatValue
import org.andstatus.todoagenda.prefs.dateformat.DateFormatter
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.provider.FakeCalendarSource
import org.andstatus.todoagenda.provider.FakeTasksSource
import org.andstatus.todoagenda.provider.QueryResultsStorage
import org.andstatus.todoagenda.provider.hasResults
import org.andstatus.todoagenda.util.DateUtil
import org.andstatus.todoagenda.util.InstanceId
import org.andstatus.todoagenda.util.MyClock
import org.andstatus.todoagenda.util.getBoolean
import org.andstatus.todoagenda.util.getInt
import org.andstatus.todoagenda.util.getJsonArray
import org.andstatus.todoagenda.util.getJsonObject
import org.andstatus.todoagenda.util.getString
import org.andstatus.todoagenda.util.has
import org.andstatus.todoagenda.util.optInt
import org.andstatus.todoagenda.util.optString
import org.andstatus.todoagenda.widget.Alignment
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.stream.Collectors
import kotlin.math.abs

/**
 * Loaded settings of one Widget
 *
 * @author yvolk@yurivolkov.com
 */
data class InstanceSettings(
    private val contextIn: Context?,
    val widgetId: Int,
    val logEvents: Boolean = false,
    //
    // ----------------------------------------------------------------------------------
    // Layout
    val isCompactLayout: Boolean = false,
    val entrySpacing: EntrySpacing = EntrySpacing.NORMAL,
    val isScrollableLayout: Boolean = true,
    private val widgetCornersRadiusIn: Int = PREF_WIDGET_CORNERS_RADIUS_DEFAULT,
    val widgetHeaderLayout: WidgetHeaderLayout = WidgetHeaderLayout.defaultValue,
    val widgetHeaderDateFormat: DateFormatValue = PREF_WIDGET_HEADER_DATE_FORMAT_DEFAULT,
    val showDayHeaders: Boolean = true,
    val dayHeaderDateFormat: DateFormatValue = PREF_DAY_HEADER_DATE_FORMAT_DEFAULT,
    val showPastEventsUnderOneHeader: Boolean = false,
    val dayHeaderAlignment: String = PREF_DAY_HEADER_ALIGNMENT_DEFAULT,
    val horizontalLineBelowDayHeader: Boolean = false,
    val showDaysWithoutEvents: Boolean = false,
    val eventEntryLayout: EventEntryLayout = EventEntryLayout.TIME_BELOW_TITLE,
    val autoSizeColumns: Boolean = true,
    val showEventIcon: Boolean = true,
    val entryDateFormat: DateFormatValue = PREF_ENTRY_DATE_FORMAT_DEFAULT,
    val isMultilineTitle: Boolean = PREF_MULTILINE_TITLE_DEFAULT,
    val maxLinesTitle: Int = PREF_MAXLINES_TITLE_DEFAULT,
    val isMultilineDetails: Boolean = PREF_MULTILINE_DETAILS_DEFAULT,
    val maxLinesDetails: Int = PREF_MAXLINES_DETAILS_DEFAULT,
    val showCurrentTimeLine: Boolean = true,
    val showTimeUntilTag: Boolean = true,
    val lastEntryAppearance: LastEntryAppearance = LastEntryAppearance.defaultValue,
    //
    // ----------------------------------------------------------------------------------
    // Font
    val fontFamily: String = "",
    val textSizeScale: TextSizeScale = TextSizeScale.MEDIUM,
    //
    // ----------------------------------------------------------------------------------
    // Colors
    val colorSettingsSource: ColorSettingsSource = PREF_COLOR_SETTINGS_SOURCE_DEFAULT,
    val darkLightTheme: DarkLightTheme = PREF_DARK_LIGHT_THEME_DEFAULT,
    private val colorThemes: ColorThemes = ColorThemes(),
    //
    // ----------------------------------------------------------------------------------
    // Event details
    val showDayXY: Boolean = true,
    val showEndTime: Boolean = PREF_SHOW_END_TIME_DEFAULT,
    val showLocation: Boolean = PREF_SHOW_LOCATION_DEFAULT,
    val showDescription: Boolean = PREF_SHOW_DESCRIPTION_DEFAULT,
    val fillAllDayEvents: Boolean = PREF_FILL_ALL_DAY_DEFAULT,
    val indicateAlerts: Boolean = true,
    val indicateRecurring: Boolean = false,
    //
    // ----------------------------------------------------------------------------------
    // Event filters
    val eventsEnded: EndedSomeTimeAgo = EndedSomeTimeAgo.defaultValue,
    val showPastEventsWithDefaultColor: Boolean = false,
    val eventRange: Int = PREF_EVENT_RANGE_DEFAULT.toInt(),
    val hideBasedOnKeywords: String? = "",
    val showBasedOnKeywords: String? = "",
    val showOnlyClosestInstanceOfRecurringEvent: Boolean = false,
    val hideDuplicates: Boolean = false,
    val maxNumberOfEventsIn: Int = -1,
    val allDayEventsPlacement: AllDayEventsPlacement = AllDayEventsPlacement.defaultValue,
    val taskScheduling: TaskScheduling = TaskScheduling.defaultValue,
    val taskWithoutDates: TasksWithoutDates = TasksWithoutDates.defaultValue,
    private val filterModeIn: FilterMode = FilterMode.defaultValue,
    //
    // ----------------------------------------------------------------------------------
    // Calendars and task lists
    private val activeEventSourcesIn: List<OrderedEventSource> = emptyList(),
    //
    // ----------------------------------------------------------------------------------
    // Other
    private val proposedInstanceName: String? = null,
    val widgetHeaderButtonsScale: TextSizeScale = TextSizeScale.MEDIUM,
    val timeFormat: String = PREF_TIME_FORMAT_DEFAULT,
    private val lockedTimeZoneIdIn: String = "",
    private val startHourOfDayIn: Int = 0,
    private val snapshotModeIn: SnapshotMode = SnapshotMode.defaultValue,
    val resultsStorage: QueryResultsStorage? = null,
    private val refreshPeriodMinutesIn: Int = PREF_REFRESH_PERIOD_MINUTES_DEFAULT,
) {
    private val instanceId: Long = InstanceId.next()
    val context: Context get() = contextIn ?: throw IllegalStateException("Context is null")
    val widgetInstanceName: String =
        if (contextIn == null) {
            "(empty)"
        } else {
            AllSettings.uniqueInstanceName(
                contextIn,
                widgetId,
                proposedInstanceName,
            )
        }
    val widgetCornersRadius: Int = widgetCornersRadiusIn.coerceIn(-1, PREF_WIDGET_CORNERS_RADIUS_MAX)
    val lockedTimeZoneId: String = DateUtil.validatedTimeZoneId(lockedTimeZoneIdIn)
    val startHourOfDay: Int = startHourOfDayIn.takeIf { abs(it) < 13 } ?: 0
    val hasResults: Boolean get() = resultsStorage.hasResults()
    val snapshotMode: SnapshotMode =
        if (snapshotModeIn.isSnapshotMode && !hasResults) {
            SnapshotMode.LIVE_DATA
        } else {
            snapshotModeIn
        }
    val snapshotDate: DateTime? =
        if (snapshotMode.isSnapshotMode) resultsStorage?.executedAt?.get() else null
    val timeZone: DateTimeZone
        get() = clock.timeZone
    val maxNumberOfEvents: Int = if (maxNumberOfEventsIn < 1) -1 else maxNumberOfEventsIn
    val filterMode: FilterMode =
        if (filterModeIn == FilterMode.NORMAL_FILTER &&
            snapshotMode.isSnapshotMode
        ) {
            FilterMode.DEBUG_FILTER
        } else {
            filterModeIn
        }

    // Saved sources are normally resolved against global discovery, which excludes test providers.
    private val selectedSources = if (isForTestsReplaying && activeEventSourcesIn.isNotEmpty()) {
        val available = availableEventSources
        activeEventSourcesIn.map { saved ->
            val type = saved.source.providerType
            if (type == EventProviderType.FAKE_TASKS || type == EventProviderType.FAKE_CALENDAR) {
                val current = available.firstOrNull { it.source == saved.source }
                if (current == null) saved else OrderedEventSource(current.source, saved.order)
            } else {
                saved
            }
        }
    } else {
        activeEventSourcesIn
    }

    val snapshotActiveEventSources: MutableList<OrderedEventSource> = CopyOnWriteArrayList()
    val activeEventSources: List<OrderedEventSource>
        get() = selectedSources.ifEmpty { availableEventSources } + snapshotActiveEventSources

    internal val hasUnavailableSources: Boolean
        get() = isLiveMode && activeEventSources.any { !it.source.isAvailable }

    internal val availableEventSources: List<OrderedEventSource>
        get() {
            val sources = EventProviderType.availableSources
            return if (isForTestsReplaying) {
                sources + listOf(
                    OrderedEventSource(FakeCalendarSource.source(context), sources.size + 1),
                    OrderedEventSource(FakeTasksSource.source(context), sources.size + 2),
                )
            } else {
                sources
            }
        }

    val refreshPeriodMinutes: Int = refreshPeriodMinutesIn.takeIf { it > 0 } ?: 10

    val clock =
        MyClock(
            snapshotMode = snapshotMode,
            snapshotDate = snapshotDate,
            fixedTimeZone = when {
                snapshotMode == SnapshotMode.SNAPSHOT_TIME && snapshotDate != null -> snapshotDate.zone
                lockedTimeZoneId.isNotEmpty() -> DateTimeZone.forID(lockedTimeZoneId)
                else -> null
            },
            startHourOfDay = startHourOfDay,
        )

    val isEmpty: Boolean
        get() = widgetId == 0

    /**
     * @return true if success
     */
    fun save(
        tag: String?,
        method: String,
    ): Boolean {
        val msgLog = "save from $method"
        if (widgetId == 0) {
            logMe(tag, "Skipped $msgLog", widgetId)
            return false
        }
        logMe(tag, msgLog, widgetId)
        try {
            SettingsStorage.saveJson(context, getStorageKey(widgetId), toJson())
            return true
        } catch (e: IOException) {
            Log.e(tag, "$msgLog $this", e)
        }
        return false
    }

    fun toShortJson(): JsonObject = toJson(true)

    fun toJson(skipQueryResults: Boolean = false): JsonObject =
        buildJsonObject {
            put(PREF_WIDGET_ID, widgetId)
            //
            // ----------------------------------------------------------------------------------
            // Layout
            put(PREF_COMPACT_LAYOUT, isCompactLayout)
            put(PREF_ENTRY_SPACING, entrySpacing.preferenceValue)
            put(PREF_SCROLLABLE_LAYOUT, isScrollableLayout)
            put(PREF_WIDGET_CORNERS_RADIUS, widgetCornersRadius)
            put(PREF_WIDGET_HEADER_LAYOUT, widgetHeaderLayout.value)
            put(PREF_WIDGET_HEADER_DATE_FORMAT, widgetHeaderDateFormat.save())
            put(PREF_SHOW_DAY_HEADERS, showDayHeaders)
            put(PREF_DAY_HEADER_DATE_FORMAT, dayHeaderDateFormat.save())
            put(PREF_SHOW_PAST_EVENTS_UNDER_ONE_HEADER, showPastEventsUnderOneHeader)
            put(PREF_DAY_HEADER_ALIGNMENT, dayHeaderAlignment)
            put(PREF_HORIZONTAL_LINE_BELOW_DAY_HEADER, horizontalLineBelowDayHeader)
            put(PREF_SHOW_DAYS_WITHOUT_EVENTS, showDaysWithoutEvents)
            put(PREF_EVENT_ENTRY_LAYOUT, eventEntryLayout.value)
            if (autoSizeColumns != EMPTY.autoSizeColumns) put(PREF_AUTO_SIZE_COLUMNS, autoSizeColumns)
            put(PREF_SHOW_EVENT_ICON, showEventIcon)
            put(PREF_ENTRY_DATE_FORMAT, entryDateFormat.save())
            put(PREF_MULTILINE_TITLE, isMultilineTitle)
            put(PREF_MAXLINES_TITLE, maxLinesTitle)
            put(PREF_MULTILINE_DETAILS, isMultilineDetails)
            put(PREF_MAXLINES_DETAILS, maxLinesDetails)
            put(PREF_SHOW_CURRENT_TIME_LINE, showCurrentTimeLine)
            put(PREF_SHOW_TIME_UNTIL_TAG, showTimeUntilTag)
            put(PREF_LAST_ENTRY_APPEARANCE, lastEntryAppearance.value)
            //
            // ----------------------------------------------------------------------------------
            // Font
            put(PREF_FONT_FAMILY, fontFamily)
            put(PREF_TEXT_SIZE_SCALE, textSizeScale.preferenceValue)
            //
            // ----------------------------------------------------------------------------------
            // Colors
            put(PREF_COLOR_SETTINGS_SOURCE, colorSettingsSource.value)
            put(PREF_DARK_LIGHT_THEME, darkLightTheme.value)
            colorThemes.writeJson(this)
            //
            // ----------------------------------------------------------------------------------
            // Event details
            put(PREF_SHOW_DAY_XY, showDayXY)
            put(PREF_SHOW_END_TIME, showEndTime)
            put(PREF_SHOW_LOCATION, showLocation)
            put(PREF_SHOW_DESCRIPTION, showDescription)
            put(PREF_FILL_ALL_DAY, fillAllDayEvents)
            put(PREF_INDICATE_ALERTS, indicateAlerts)
            put(PREF_INDICATE_RECURRING, indicateRecurring)
            //
            // ----------------------------------------------------------------------------------
            // Event filters
            put(PREF_EVENTS_ENDED, eventsEnded.save())
            put(PREF_SHOW_PAST_EVENTS_WITH_DEFAULT_COLOR, showPastEventsWithDefaultColor)
            put(PREF_EVENT_RANGE, eventRange)
            put(PREF_HIDE_BASED_ON_KEYWORDS, hideBasedOnKeywords)
            put(PREF_SHOW_BASED_ON_KEYWORDS, showBasedOnKeywords)
            put(
                PREF_SHOW_ONLY_CLOSEST_INSTANCE_OF_RECURRING_EVENT,
                showOnlyClosestInstanceOfRecurringEvent,
            )
            put(PREF_HIDE_DUPLICATES, hideDuplicates)
            put(PREF_MAX_NUMBER_OF_EVENTS, maxNumberOfEvents)
            put(PREF_ALL_DAY_EVENTS_PLACEMENT, allDayEventsPlacement.value)
            put(PREF_TASK_SCHEDULING, taskScheduling.value)
            put(PREF_TASK_WITHOUT_DATES, taskWithoutDates.value)
            put(PREF_FILTER_MODE, filterMode.value)
            //
            // ----------------------------------------------------------------------------------
            // Calendars and task lists
            put(PREF_ACTIVE_SOURCES, OrderedEventSource.toJsonArray(activeEventSources))
            //
            // ----------------------------------------------------------------------------------
            // Other
            put(PREF_WIDGET_INSTANCE_NAME, widgetInstanceName)
            put(PREF_WIDGET_HEADER_BUTTONS_SCALE, widgetHeaderButtonsScale.preferenceValue)
            put(PREF_TIME_FORMAT, timeFormat)
            put(PREF_LOCKED_TIME_ZONE_ID, lockedTimeZoneId)
            put(PREF_START_HOUR_OF_DAY, startHourOfDay)
            put(PREF_SNAPSHOT_MODE, snapshotMode.value)
            put(PREF_REFRESH_PERIOD_MINUTES, refreshPeriodMinutes)
            if (resultsStorage.hasResults()) {
                if (skipQueryResults) {
                    put(PREF_RESULTS_STORAGE_HASH, resultsStorage!!.hashCode())
                } else {
                    put(PREF_RESULTS_STORAGE, resultsStorage!!.toJson(context, widgetId, false))
                }
            }
        }

    val isForTestsReplaying: Boolean
        get() = widgetInstanceName.endsWith(TEST_REPLAY_SUFFIX)

    fun getActiveEventSources(type: EventProviderType): List<OrderedEventSource> {
        val sources: MutableList<OrderedEventSource> = ArrayList()
        for (orderedSource in activeEventSources) {
            if (orderedSource.source.providerType === type) sources.add(orderedSource)
        }
        return sources
    }

    val endOfTimeRange: DateTime
        get() =
            (
                if (eventRange > 0) {
                    clock.now().plusDays(eventRange)
                } else {
                    clock.startOfToday().plusDays(1 - eventRange)
                }
            ).minusMillis(1)

    val startOfTimeRange: DateTime?
        get() = eventsEnded.endedAt(clock)

    fun colors(): ColorTheme = colorThemes.theme(contextIn, colorSettingsSource, darkLightTheme)

    fun widgetHeaderDateFormatter(): DateFormatter = DateFormatter(context, widgetHeaderDateFormat, clock.now())

    fun dayHeaderDateFormatter(): DateFormatter = DateFormatter(context, dayHeaderDateFormat, clock.now())

    fun entryDateFormatter(): DateFormatter = DateFormatter(context, entryDateFormat, clock.now())

    val isSnapshotMode: Boolean
        get() = snapshotMode.isSnapshotMode
    val isLiveMode: Boolean
        get() = snapshotMode.isLiveMode

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false
        val settings = other as InstanceSettings
        return toShortJson().toString() == settings.toShortJson().toString()
    }

    override fun hashCode(): Int = toShortJson().toString().hashCode()

    fun logMe(
        tag: String?,
        message: String,
        widgetId: Int,
    ) {
        Log.v(tag, "$message, widgetId:$widgetId instance:$instanceId\n${toShortJson()}")
    }

    fun noPastEvents(): Boolean =
        filterMode != FilterMode.NO_FILTERING &&
            !showPastEventsWithDefaultColor &&
            eventsEnded == EndedSomeTimeAgo.NONE &&
            noTaskSources()

    fun noTaskSources(): Boolean {
        for (orderedSource in activeEventSources) {
            if (!orderedSource.source.providerType.isCalendar) return false
        }
        return true
    }

    val typesOfActiveEventProviders: List<EventProviderType>
        get() =
            activeEventSources
                .stream()
                .map { s: OrderedEventSource? -> s!!.source.providerType }
                .distinct()
                .collect(
                    Collectors.toList(),
                )

    fun getActiveEventSource(
        type: EventProviderType,
        sourceId: Int,
    ): OrderedEventSource {
        for (orderedSource in activeEventSources) {
            if (orderedSource.source.providerType === type && orderedSource.source.id == sourceId) {
                return orderedSource
            }
        }
        if (isSnapshotMode) {
            // TODO: Map Calendars when moving between devices
            val eventSource =
                EventSource(
                    type,
                    sourceId,
                    "($type #$sourceId)",
                    "",
                    0,
                    false,
                )
            val orderedSource = OrderedEventSource(eventSource, activeEventSources.size + 1)
            snapshotActiveEventSources.add(orderedSource)
            return orderedSource
        }
        return OrderedEventSource.EMPTY
    }

    fun getFirstSource(isCalendar: Boolean): OrderedEventSource {
        for (orderedSource in activeEventSources) {
            if (orderedSource.source.providerType.isCalendar == isCalendar) {
                return orderedSource
            }
        }
        return OrderedEventSource.EMPTY
    }

    companion object {
        private val TAG = InstanceSettings::class.java.simpleName
        val EMPTY: InstanceSettings by lazy {
            InstanceSettings(contextIn = null, widgetId = 0)
        }
        const val PREF_WIDGET_ID = "widgetId"

        //
        // ----------------------------------------------------------------------------------
        // Layout
        const val PREF_COMPACT_LAYOUT = "compactLayout"
        const val PREF_ENTRY_SPACING = "entrySpacing"
        const val PREF_SCROLLABLE_LAYOUT = "scrollableLayout"

        /** Corner radius in dp. Use 0 for square corners or -1 to leave rounding to the launcher. */
        const val PREF_WIDGET_CORNERS_RADIUS = "widgetCornersRadius"
        const val PREF_WIDGET_CORNERS_RADIUS_DEFAULT = -1
        const val PREF_WIDGET_CORNERS_RADIUS_MAX = 28
        const val PREF_WIDGET_HEADER_LAYOUT = "widgetHeaderLayout"
        private const val PREF_SHOW_DATE_ON_WIDGET_HEADER = "showDateOnWidgetHeader" // till v 4.0
        const val PREF_WIDGET_HEADER_DATE_FORMAT = "widgetHeaderDateFormat"
        val PREF_WIDGET_HEADER_DATE_FORMAT_DEFAULT = DateFormatType.DEFAULT_WEEKDAY.defaultValue
        const val PREF_SHOW_DAY_HEADERS = "showDayHeaders"
        const val PREF_DAY_HEADER_DATE_FORMAT = "dayHeaderDateFormat"
        val PREF_DAY_HEADER_DATE_FORMAT_DEFAULT = DateFormatType.DEFAULT_WEEKDAY.defaultValue
        const val PREF_SHOW_PAST_EVENTS_UNDER_ONE_HEADER = "showPastEventsUnderOneHeader"
        const val PREF_DAY_HEADER_ALIGNMENT = "dayHeaderAlignment"
        private val PREF_DAY_HEADER_ALIGNMENT_DEFAULT = Alignment.RIGHT.name
        const val PREF_HORIZONTAL_LINE_BELOW_DAY_HEADER = "horizontalLineBelowDayHeader"
        const val PREF_SHOW_DAYS_WITHOUT_EVENTS = "showDaysWithoutEvents"
        const val PREF_EVENT_ENTRY_LAYOUT = "eventEntryLayout"
        const val PREF_AUTO_SIZE_COLUMNS = "autoSizeColumns"
        const val PREF_SHOW_EVENT_ICON = "showEventIcon"
        const val PREF_ENTRY_DATE_FORMAT = "entryDateFormat"
        val PREF_ENTRY_DATE_FORMAT_DEFAULT: DateFormatValue = DateFormatType.HIDDEN.defaultValue

        const val PREF_MULTILINE_TITLE = "multiline_title"
        const val PREF_MULTILINE_TITLE_DEFAULT = false
        const val PREF_MAXLINES_TITLE = "maxLinesTitle"
        const val PREF_MAXLINES_TITLE_DEFAULT = 5
        const val PREF_MULTILINE_DETAILS = "multiline_details"
        const val PREF_MULTILINE_DETAILS_DEFAULT = false
        const val PREF_MAXLINES_DETAILS = "maxLinesDetails"
        const val PREF_MAXLINES_DETAILS_DEFAULT = 5
        const val PREF_SHOW_CURRENT_TIME_LINE = "showCurrentTimeLine"
        const val PREF_SHOW_TIME_UNTIL_TAG = "showTimeUntilTag"
        const val PREF_LAST_ENTRY_APPEARANCE = "lastEntryAppearance"

        //
        // ----------------------------------------------------------------------------------
        // Font
        const val PREF_FONT_FAMILY = "fontFamily"
        const val PREF_TEXT_SIZE_SCALE = "textSizeScale"

        //
        // ----------------------------------------------------------------------------------
        // Color
        const val PREF_COLOR_SETTINGS_SOURCE = "colorSettingsSource"
        val PREF_COLOR_SETTINGS_SOURCE_DEFAULT = ColorSettingsSource.SINGLE_MANUAL
        const val PREF_DARK_LIGHT_THEME = "darkLightTheme"
        val PREF_DARK_LIGHT_THEME_DEFAULT = DarkLightTheme.DEFAULT

        @Deprecated("since v.4.15")
        const val PREF_DARK_THEME = "darkTheme"

        //
        // ----------------------------------------------------------------------------------
        // Event details
        const val PREF_SHOW_DAY_XY = "showDayXY"
        const val PREF_SHOW_END_TIME = "showEndTime"
        const val PREF_SHOW_END_TIME_DEFAULT = true
        const val PREF_SHOW_LOCATION = "showLocation"
        const val PREF_SHOW_LOCATION_DEFAULT = true
        const val PREF_SHOW_DESCRIPTION = "showDescription"
        const val PREF_SHOW_DESCRIPTION_DEFAULT = false
        const val PREF_FILL_ALL_DAY = "fillAllDay"
        const val PREF_FILL_ALL_DAY_DEFAULT = true
        const val PREF_INDICATE_ALERTS = "indicateAlerts"
        const val PREF_INDICATE_RECURRING = "indicateRecurring"

        //
        // ----------------------------------------------------------------------------------
        // Event filters
        const val PREF_EVENTS_ENDED = "eventsEnded"
        const val PREF_SHOW_PAST_EVENTS_WITH_DEFAULT_COLOR = "showPastEventsWithDefaultColor"
        const val PREF_EVENT_RANGE = "eventRange"
        const val PREF_EVENT_RANGE_DEFAULT = "30"
        const val EVENT_RANGE_TODAY = 0
        const val EVENT_RANGE_TODAY_AND_TOMORROW = -1
        const val PREF_HIDE_BASED_ON_KEYWORDS = "hideBasedOnKeywords"
        const val PREF_SHOW_BASED_ON_KEYWORDS = "showBasedOnKeywords"
        const val PREF_SHOW_ONLY_CLOSEST_INSTANCE_OF_RECURRING_EVENT =
            "showOnlyClosestInstanceOfRecurringEvent"
        const val PREF_MAX_NUMBER_OF_EVENTS = "maxNumberOfEvents"
        const val PREF_HIDE_DUPLICATES = "hideDuplicates"
        const val PREF_ALL_DAY_EVENTS_PLACEMENT = "allDayEventsPlacement"
        const val PREF_TASK_SCHEDULING = "taskScheduling"
        const val PREF_TASK_WITHOUT_DATES = "taskWithoutDates"
        const val PREF_FILTER_MODE = "filterMode"

        //
        // ----------------------------------------------------------------------------------
        // Calendars and task lists
        const val PREF_ACTIVE_SOURCES = "activeSources"

        //
        // ----------------------------------------------------------------------------------
        // Other
        const val PREF_WIDGET_INSTANCE_NAME = "widgetInstanceName"
        const val TEST_REPLAY_SUFFIX = "Test replay"
        const val PREF_WIDGET_HEADER_BUTTONS_SCALE = "widgetHeaderButtonsScale"
        const val PREF_TIME_FORMAT = "dateFormat" // Legacy value...
        const val PREF_TIME_FORMAT_DEFAULT = "auto"
        const val PREF_LOCK_TIME_ZONE = "lockTimeZone"
        const val PREF_LOCKED_TIME_ZONE_ID = "lockedTimeZoneId"
        const val PREF_START_HOUR_OF_DAY = "startHourOfDay"
        const val PREF_SNAPSHOT_MODE = "snapshotMode"
        const val PREF_RESULTS_STORAGE = "resultsStorage"
        const val PREF_RESULTS_STORAGE_HASH = "resultsStorageHash"
        const val PREF_REFRESH_PERIOD_MINUTES = "refreshPeriodMinutes"
        const val PREF_REFRESH_PERIOD_MINUTES_DEFAULT = 10

        fun fromJson(
            context: Context?,
            storedSettings: InstanceSettings?,
            targetWidgetId: Int,
            json: JsonObject,
        ): InstanceSettings {
            val widgetId = json.optInt(PREF_WIDGET_ID)
                .takeIf { it > 0 } ?: targetWidgetId
            return if (widgetId == 0 || context == null || json.isEmpty()) {
                EMPTY
            } else {
                fromJsonInner(context, storedSettings, json, widgetId)
            }
        }

        private fun fromJsonInner(
            context: Context,
            storedSettings: InstanceSettings?,
            json: JsonObject,
            widgetId: Int,
        ): InstanceSettings =
            try {
                val proposedInstanceName =
                    json.optString(PREF_WIDGET_INSTANCE_NAME).let { prevName ->
                        if (storedSettings != null &&
                            storedSettings.isForTestsReplaying &&
                            !prevName.endsWith(TEST_REPLAY_SUFFIX)
                        ) {
                            (if (prevName.isEmpty()) "" else "$prevName - ") + TEST_REPLAY_SUFFIX
                        } else {
                            prevName
                        }
                    }
                val isCompactLayout =
                    if (json.has(PREF_COMPACT_LAYOUT)) {
                        json.getBoolean(PREF_COMPACT_LAYOUT)
                    } else {
                        EMPTY.isCompactLayout
                    }
                val eventEntryLayout =
                    if (json.has(PREF_EVENT_ENTRY_LAYOUT)) {
                        EventEntryLayout.fromValue(json.getString(PREF_EVENT_ENTRY_LAYOUT))
                    } else {
                        EventEntryLayout.TIME_BELOW_TITLE
                    }

                val resultsStorage =
                    if (json.has(PREF_RESULTS_STORAGE)) {
                        QueryResultsStorage.fromJson(
                            widgetId,
                            json.getJsonObject(PREF_RESULTS_STORAGE),
                        )
                    } else {
                        EMPTY.resultsStorage
                    }

                InstanceSettings(
                    contextIn = context,
                    widgetId = widgetId,
                    proposedInstanceName = proposedInstanceName,
                    //
                    // ----------------------------------------------------------------------------------
                    // Layout
                    isCompactLayout = isCompactLayout,
                    entrySpacing = EntrySpacing.fromPreferenceValue(json.optString(PREF_ENTRY_SPACING), isCompactLayout),
                    isScrollableLayout =
                        if (json.has(PREF_SCROLLABLE_LAYOUT)) {
                            json.getBoolean(PREF_SCROLLABLE_LAYOUT)
                        } else {
                            EMPTY.isScrollableLayout
                        },
                    widgetCornersRadiusIn =
                        json.optString(PREF_WIDGET_CORNERS_RADIUS).toIntOrNull()
                            ?: PREF_WIDGET_CORNERS_RADIUS_DEFAULT,
                    widgetHeaderLayout =
                        if (json.has(PREF_WIDGET_HEADER_LAYOUT)) {
                            WidgetHeaderLayout.fromValue(json.getString(PREF_WIDGET_HEADER_LAYOUT))
                        } else {
                            EMPTY.widgetHeaderLayout
                        },
                    widgetHeaderDateFormat =
                        if (json.has(PREF_WIDGET_HEADER_DATE_FORMAT)) {
                            DateFormatValue.load(
                                json.getString(PREF_WIDGET_HEADER_DATE_FORMAT),
                                PREF_WIDGET_HEADER_DATE_FORMAT_DEFAULT,
                            )
                        } else if (json.has(PREF_SHOW_DATE_ON_WIDGET_HEADER)) {
                            if (json.getBoolean(PREF_SHOW_DATE_ON_WIDGET_HEADER)) {
                                PREF_WIDGET_HEADER_DATE_FORMAT_DEFAULT
                            } else {
                                DateFormatType.HIDDEN.defaultValue
                            }
                        } else {
                            PREF_WIDGET_HEADER_DATE_FORMAT_DEFAULT
                        },
                    showDayHeaders =
                        if (json.has(PREF_SHOW_DAY_HEADERS)) {
                            json.getBoolean(PREF_SHOW_DAY_HEADERS)
                        } else {
                            EMPTY.showDayHeaders
                        },
                    dayHeaderDateFormat =
                        if (json.has(PREF_DAY_HEADER_DATE_FORMAT)) {
                            DateFormatValue.load(
                                json.getString(PREF_DAY_HEADER_DATE_FORMAT),
                                PREF_DAY_HEADER_DATE_FORMAT_DEFAULT,
                            )
                        } else {
                            EMPTY.dayHeaderDateFormat
                        },
                    showPastEventsUnderOneHeader =
                        if (json.has(PREF_SHOW_PAST_EVENTS_UNDER_ONE_HEADER)) {
                            json.getBoolean(PREF_SHOW_PAST_EVENTS_UNDER_ONE_HEADER)
                        } else {
                            EMPTY.showPastEventsUnderOneHeader
                        },
                    dayHeaderAlignment =
                        if (json.has(
                                PREF_DAY_HEADER_ALIGNMENT,
                            )
                        ) {
                            json.getString(PREF_DAY_HEADER_ALIGNMENT)
                        } else {
                            EMPTY.dayHeaderAlignment
                        },
                    horizontalLineBelowDayHeader =
                        if (json.has(PREF_HORIZONTAL_LINE_BELOW_DAY_HEADER)) {
                            json.getBoolean(PREF_HORIZONTAL_LINE_BELOW_DAY_HEADER)
                        } else {
                            EMPTY.horizontalLineBelowDayHeader
                        },
                    showDaysWithoutEvents =
                        if (json.has(PREF_SHOW_DAYS_WITHOUT_EVENTS)) {
                            json.getBoolean(PREF_SHOW_DAYS_WITHOUT_EVENTS)
                        } else {
                            EMPTY.showDaysWithoutEvents
                        },
                    eventEntryLayout = eventEntryLayout,
                    autoSizeColumns = if (json.has(PREF_AUTO_SIZE_COLUMNS)) {
                        json.getBoolean(PREF_AUTO_SIZE_COLUMNS)
                    } else {
                        EMPTY.autoSizeColumns
                    },
                    showEventIcon =
                        if (json.has(PREF_SHOW_EVENT_ICON)) {
                            json.getBoolean(PREF_SHOW_EVENT_ICON)
                        } else {
                            EMPTY.showEventIcon
                        },
                    entryDateFormat =
                        if (json.has(PREF_ENTRY_DATE_FORMAT)) {
                            DateFormatValue.load(
                                json.getString(PREF_ENTRY_DATE_FORMAT),
                                PREF_ENTRY_DATE_FORMAT_DEFAULT,
                            )
                        } else {
                            EMPTY.entryDateFormat
                        },
                    isMultilineTitle =
                        if (json.has(PREF_MULTILINE_TITLE)) {
                            json.getBoolean(PREF_MULTILINE_TITLE)
                        } else {
                            EMPTY.isMultilineTitle
                        },
                    maxLinesTitle =
                        if (json.has(PREF_MAXLINES_TITLE)) {
                            json.getInt(PREF_MAXLINES_TITLE)
                        } else {
                            EMPTY.maxLinesTitle
                        },
                    isMultilineDetails =
                        if (json.has(PREF_MULTILINE_DETAILS)) {
                            json.getBoolean(PREF_MULTILINE_DETAILS)
                        } else {
                            EMPTY.isMultilineDetails
                        },
                    maxLinesDetails =
                        if (json.has(PREF_MAXLINES_DETAILS)) {
                            json.getInt(PREF_MAXLINES_DETAILS)
                        } else {
                            EMPTY.maxLinesDetails
                        },
                    showCurrentTimeLine =
                        if (json.has(PREF_SHOW_CURRENT_TIME_LINE)) {
                            json.getBoolean(PREF_SHOW_CURRENT_TIME_LINE)
                        } else {
                            EMPTY.showCurrentTimeLine
                        },
                    showTimeUntilTag =
                        if (json.has(PREF_SHOW_TIME_UNTIL_TAG)) {
                            json.getBoolean(PREF_SHOW_TIME_UNTIL_TAG)
                        } else {
                            EMPTY.showTimeUntilTag
                        },
                    lastEntryAppearance =
                        if (json.has(PREF_LAST_ENTRY_APPEARANCE)) {
                            LastEntryAppearance.fromValue(json.getString(PREF_LAST_ENTRY_APPEARANCE))
                        } else {
                            EMPTY.lastEntryAppearance
                        },
                    //
                    // ----------------------------------------------------------------------------------
                    // Font
                    fontFamily = json.optString(PREF_FONT_FAMILY, EMPTY.fontFamily),
                    textSizeScale =
                        if (json.has(PREF_TEXT_SIZE_SCALE)) {
                            TextSizeScale.fromPreferenceValue(json.getString(PREF_TEXT_SIZE_SCALE))
                        } else {
                            EMPTY.textSizeScale
                        },
                    //
                    // ----------------------------------------------------------------------------------
                    // Colors
                    colorSettingsSource =
                        if (json.has(PREF_COLOR_SETTINGS_SOURCE)) {
                            ColorSettingsSource
                                .fromValue(json.getString(PREF_COLOR_SETTINGS_SOURCE))
                                .toSupportedByDevice()
                        } else {
                            PREF_COLOR_SETTINGS_SOURCE_DEFAULT
                        },
                    darkLightTheme =
                        if (json.has(PREF_DARK_LIGHT_THEME)) {
                            DarkLightTheme.fromValue(json.getString(PREF_DARK_LIGHT_THEME))
                        } else {
                            PREF_DARK_LIGHT_THEME_DEFAULT
                        },
                    colorThemes = ColorThemes.fromJson(json),
                    //
                    // ----------------------------------------------------------------------------------
                    // Event details
                    showDayXY =
                        if (json.has(PREF_SHOW_DAY_XY)) {
                            json.getBoolean(PREF_SHOW_DAY_XY)
                        } else {
                            EMPTY.showDayXY
                        },
                    showEndTime =
                        if (json.has(PREF_SHOW_END_TIME)) {
                            json.getBoolean(PREF_SHOW_END_TIME)
                        } else {
                            EMPTY.showEndTime
                        },
                    showLocation =
                        if (json.has(PREF_SHOW_LOCATION)) {
                            json.getBoolean(PREF_SHOW_LOCATION)
                        } else {
                            EMPTY.showLocation
                        },
                    showDescription =
                        if (json.has(PREF_SHOW_DESCRIPTION)) {
                            json.getBoolean(PREF_SHOW_DESCRIPTION)
                        } else {
                            EMPTY.showDescription
                        },
                    fillAllDayEvents =
                        if (json.has(PREF_FILL_ALL_DAY)) {
                            json.getBoolean(PREF_FILL_ALL_DAY)
                        } else {
                            EMPTY.fillAllDayEvents
                        },
                    indicateAlerts =
                        if (json.has(PREF_INDICATE_ALERTS)) {
                            json.getBoolean(PREF_INDICATE_ALERTS)
                        } else {
                            EMPTY.indicateAlerts
                        },
                    indicateRecurring =
                        if (json.has(PREF_INDICATE_RECURRING)) {
                            json.getBoolean(PREF_INDICATE_RECURRING)
                        } else {
                            EMPTY.indicateRecurring
                        },
                    //
                    // ----------------------------------------------------------------------------------
                    // Event filters
                    eventsEnded =
                        if (json.has(PREF_EVENTS_ENDED)) {
                            EndedSomeTimeAgo.fromValue(json.getString(PREF_EVENTS_ENDED))
                        } else {
                            EMPTY.eventsEnded
                        },
                    showPastEventsWithDefaultColor =
                        if (json.has(PREF_SHOW_PAST_EVENTS_WITH_DEFAULT_COLOR)) {
                            json.getBoolean(PREF_SHOW_PAST_EVENTS_WITH_DEFAULT_COLOR)
                        } else {
                            EMPTY.showPastEventsWithDefaultColor
                        },
                    eventRange =
                        if (json.has(PREF_EVENT_RANGE)) {
                            json.getInt(PREF_EVENT_RANGE)
                        } else {
                            EMPTY.eventRange
                        },
                    hideBasedOnKeywords =
                        if (json.has(PREF_HIDE_BASED_ON_KEYWORDS)) {
                            json.getString(PREF_HIDE_BASED_ON_KEYWORDS)
                        } else {
                            EMPTY.hideBasedOnKeywords
                        },
                    showBasedOnKeywords =
                        if (json.has(PREF_SHOW_BASED_ON_KEYWORDS)) {
                            json.getString(PREF_SHOW_BASED_ON_KEYWORDS)
                        } else {
                            EMPTY.showBasedOnKeywords
                        },
                    showOnlyClosestInstanceOfRecurringEvent =
                        if (json.has(
                                PREF_SHOW_ONLY_CLOSEST_INSTANCE_OF_RECURRING_EVENT,
                            )
                        ) {
                            json.getBoolean(
                                PREF_SHOW_ONLY_CLOSEST_INSTANCE_OF_RECURRING_EVENT,
                            )
                        } else {
                            EMPTY.showOnlyClosestInstanceOfRecurringEvent
                        },
                    hideDuplicates =
                        if (json.has(PREF_HIDE_DUPLICATES)) {
                            json.getBoolean(PREF_HIDE_DUPLICATES)
                        } else {
                            EMPTY.hideDuplicates
                        },
                    maxNumberOfEventsIn =
                        if (json.has(PREF_MAX_NUMBER_OF_EVENTS)) {
                            json.getInt(PREF_MAX_NUMBER_OF_EVENTS)
                        } else {
                            EMPTY.maxNumberOfEvents
                        },
                    allDayEventsPlacement =
                        if (json.has(PREF_ALL_DAY_EVENTS_PLACEMENT)) {
                            AllDayEventsPlacement.fromValue(
                                json.getString(
                                    PREF_ALL_DAY_EVENTS_PLACEMENT,
                                ),
                            )
                        } else {
                            EMPTY.allDayEventsPlacement
                        },
                    taskScheduling =
                        if (json.has(PREF_TASK_SCHEDULING)) {
                            TaskScheduling.fromValue(json.getString(PREF_TASK_SCHEDULING))
                        } else {
                            EMPTY.taskScheduling
                        },
                    taskWithoutDates =
                        if (json.has(PREF_TASK_WITHOUT_DATES)) {
                            TasksWithoutDates.fromValue(json.getString(PREF_TASK_WITHOUT_DATES))
                        } else {
                            EMPTY.taskWithoutDates
                        },
                    filterModeIn =
                        if (json.has(PREF_FILTER_MODE)) {
                            FilterMode.fromValue(json.getString(PREF_FILTER_MODE))
                        } else {
                            EMPTY.filterMode
                        },
                    //
                    // ----------------------------------------------------------------------------------
                    // Calendars and task lists
                    activeEventSourcesIn =
                        if (json.has(PREF_ACTIVE_SOURCES)) {
                            val jsonArray = json.getJsonArray(PREF_ACTIVE_SOURCES)
                            OrderedEventSource.fromJsonArray(jsonArray)
                        } else {
                            EMPTY.activeEventSourcesIn
                        },
                    //
                    // ----------------------------------------------------------------------------------
                    // Other
                    widgetHeaderButtonsScale =
                        if (json.has(
                                PREF_WIDGET_HEADER_BUTTONS_SCALE,
                            )
                        ) {
                            TextSizeScale.fromPreferenceValue(
                                json.getString(
                                    PREF_WIDGET_HEADER_BUTTONS_SCALE,
                                ),
                            )
                        } else {
                            EMPTY.widgetHeaderButtonsScale
                        },
                    timeFormat =
                        if (json.has(PREF_TIME_FORMAT)) {
                            json.getString(PREF_TIME_FORMAT)
                        } else {
                            EMPTY.timeFormat
                        },
                    lockedTimeZoneIdIn =
                        if (json.has(PREF_LOCKED_TIME_ZONE_ID)) {
                            json.getString(PREF_LOCKED_TIME_ZONE_ID)
                        } else {
                            EMPTY.lockedTimeZoneId
                        },
                    startHourOfDayIn =
                        if (json.has(PREF_START_HOUR_OF_DAY)) {
                            json.getInt(PREF_START_HOUR_OF_DAY)
                        } else {
                            EMPTY.startHourOfDay
                        },
                    snapshotModeIn = SnapshotMode.fromValue(json.optString(PREF_SNAPSHOT_MODE)),
                    refreshPeriodMinutesIn =
                        if (json.has(PREF_REFRESH_PERIOD_MINUTES)) {
                            json.getInt(PREF_REFRESH_PERIOD_MINUTES)
                        } else {
                            EMPTY.refreshPeriodMinutes
                        },
                    resultsStorage = resultsStorage,
                )
            } catch (e: SerializationException) {
                Log.w(TAG, "setFromJson failed, widgetId:$widgetId\n$json, $e")
                EMPTY
            }

        fun fromApplicationPreferences(
            context: Context,
            widgetId: Int,
            settingsStored: InstanceSettings?,
        ): InstanceSettings {
            val resultsStorage =
                if (settingsStored != null && settingsStored.hasResults) {
                    settingsStored.resultsStorage
                } else {
                    null
                }

            return synchronized(ApplicationPreferences::class) {
                InstanceSettings(
                    contextIn = context,
                    widgetId = widgetId,
                    //
                    // ----------------------------------------------------------------------------------
                    // Layout
                    isCompactLayout = ApplicationPreferences.isCompactLayout(context),
                    entrySpacing = ApplicationPreferences.getEntrySpacing(context),
                    isScrollableLayout = ApplicationPreferences.isScrollableLayout(context),
                    widgetCornersRadiusIn =
                        ApplicationPreferences.getIntStoredAsString(
                            context,
                            PREF_WIDGET_CORNERS_RADIUS,
                            PREF_WIDGET_CORNERS_RADIUS_DEFAULT,
                        ),
                    widgetHeaderLayout = ApplicationPreferences.getWidgetHeaderLayout(context),
                    widgetHeaderDateFormat =
                        ApplicationPreferences.getWidgetHeaderDateFormat(
                            context,
                        ),
                    showDayHeaders = ApplicationPreferences.getShowDayHeaders(context),
                    dayHeaderDateFormat = ApplicationPreferences.getDayHeaderDateFormat(context),
                    showPastEventsUnderOneHeader =
                        ApplicationPreferences.getShowPastEventsUnderOneHeader(
                            context,
                        ),
                    dayHeaderAlignment =
                        ApplicationPreferences.getString(
                            context,
                            PREF_DAY_HEADER_ALIGNMENT,
                            PREF_DAY_HEADER_ALIGNMENT_DEFAULT,
                        ),
                    horizontalLineBelowDayHeader =
                        ApplicationPreferences.getHorizontalLineBelowDayHeader(
                            context,
                        ),
                    showDaysWithoutEvents = ApplicationPreferences.getShowDaysWithoutEvents(context),
                    eventEntryLayout = ApplicationPreferences.getEventEntryLayout(context),
                    autoSizeColumns = ApplicationPreferences.getBoolean(context, PREF_AUTO_SIZE_COLUMNS, EMPTY.autoSizeColumns),
                    showEventIcon = ApplicationPreferences.getShowEventIcon(context),
                    entryDateFormat = ApplicationPreferences.getEntryDateFormat(context),
                    isMultilineTitle = ApplicationPreferences.isMultilineTitle(context),
                    maxLinesTitle = ApplicationPreferences.getMaxLinesTitle(context),
                    isMultilineDetails = ApplicationPreferences.isMultilineDetails(context),
                    maxLinesDetails = ApplicationPreferences.getMaxLinesDetails(context),
                    showCurrentTimeLine =
                        ApplicationPreferences.getBoolean(
                            context,
                            PREF_SHOW_CURRENT_TIME_LINE,
                            EMPTY.showCurrentTimeLine,
                        ),
                    showTimeUntilTag =
                        ApplicationPreferences.getBoolean(
                            context,
                            PREF_SHOW_TIME_UNTIL_TAG,
                            EMPTY.showTimeUntilTag,
                        ),
                    lastEntryAppearance = ApplicationPreferences.getLastEntryAppearance(context),
                    //
                    // ----------------------------------------------------------------------------------
                    // Font
                    fontFamily = ApplicationPreferences.getFontFamily(context),
                    textSizeScale = ApplicationPreferences.getTextSizeScale(context),
                    //
                    // ----------------------------------------------------------------------------------
                    // Colors
                    colorSettingsSource =
                        ApplicationPreferences.getSupportedColorSettingsSource(context),
                    darkLightTheme = ApplicationPreferences.getDarkLightTheme(context),
                    colorThemes =
                        (settingsStored?.colorThemes ?: ColorThemes()) +
                            ApplicationPreferences
                                .getBeingEditedColorThemeType(context)
                                .takeIf { it.supportedByDevice }
                                ?.let { ColorTheme.fromApplicationPreferences(it, context) },
                    //
                    // ----------------------------------------------------------------------------------
                    // Event details
                    showDayXY = ApplicationPreferences.getBoolean(context, PREF_SHOW_DAY_XY, true),
                    showEndTime = ApplicationPreferences.getShowEndTime(context),
                    showLocation = ApplicationPreferences.getShowLocation(context),
                    showDescription = ApplicationPreferences.getShowDescription(context),
                    fillAllDayEvents = ApplicationPreferences.getFillAllDayEvents(context),
                    indicateAlerts =
                        ApplicationPreferences.getBoolean(context, PREF_INDICATE_ALERTS, true),
                    indicateRecurring =
                        ApplicationPreferences.getBoolean(context, PREF_INDICATE_RECURRING, false),
                    //
                    // ----------------------------------------------------------------------------------
                    // Event filters
                    eventsEnded = ApplicationPreferences.getEventsEnded(context),
                    showPastEventsWithDefaultColor =
                        ApplicationPreferences.getShowPastEventsWithDefaultColor(
                            context,
                        ),
                    eventRange = ApplicationPreferences.getEventRange(context),
                    hideBasedOnKeywords = ApplicationPreferences.getHideBasedOnKeywords(context),
                    showBasedOnKeywords = ApplicationPreferences.getShowBasedOnKeywords(context),
                    showOnlyClosestInstanceOfRecurringEvent =
                        ApplicationPreferences.getShowOnlyClosestInstanceOfRecurringEvent(
                            context,
                        ),
                    hideDuplicates = ApplicationPreferences.getHideDuplicates(context),
                    maxNumberOfEventsIn = ApplicationPreferences.getMaxNumberOfEvents(context),
                    allDayEventsPlacement = ApplicationPreferences.getAllDayEventsPlacement(context),
                    taskScheduling = ApplicationPreferences.getTaskScheduling(context),
                    taskWithoutDates = ApplicationPreferences.getTasksWithoutDates(context),
                    filterModeIn = ApplicationPreferences.getFilterMode(context),
                    //
                    // ----------------------------------------------------------------------------------
                    // Calendars and task lists
                    activeEventSourcesIn = ApplicationPreferences.getActiveEventSources(context),
                    //
                    // ----------------------------------------------------------------------------------
                    // Other
                    proposedInstanceName =
                        ApplicationPreferences.getString(
                            context,
                            PREF_WIDGET_INSTANCE_NAME,
                            ApplicationPreferences.getString(
                                context,
                                PREF_WIDGET_INSTANCE_NAME,
                                "",
                            ),
                        ),
                    widgetHeaderButtonsScale =
                        TextSizeScale.fromPreferenceValue(
                            ApplicationPreferences.getString(
                                context,
                                PREF_WIDGET_HEADER_BUTTONS_SCALE,
                                "",
                            ),
                        ),
                    timeFormat = ApplicationPreferences.getTimeFormat(context),
                    lockedTimeZoneIdIn = ApplicationPreferences.getLockedTimeZoneId(context),
                    startHourOfDayIn =
                        ApplicationPreferences.getIntStoredAsString(
                            context,
                            PREF_START_HOUR_OF_DAY,
                            0,
                        ),
                    snapshotModeIn = ApplicationPreferences.getSnapshotMode(context),
                    resultsStorage = resultsStorage,
                    refreshPeriodMinutesIn = ApplicationPreferences.getRefreshPeriodMinutes(context),
                )
            }
        }

        private fun getStorageKey(widgetId: Int): String = "instanceSettings$widgetId"

        fun isDarkThemeOn(context: Context): Boolean {
            val configuration = context.applicationContext.resources.configuration
            val currentNightMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return currentNightMode == Configuration.UI_MODE_NIGHT_YES
        }
    }
}
