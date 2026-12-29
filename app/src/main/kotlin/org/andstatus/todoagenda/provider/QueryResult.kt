package org.andstatus.todoagenda.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.text.TextUtils
import android.util.Log
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.util.DateUtil
import org.andstatus.todoagenda.util.asStoredString
import org.andstatus.todoagenda.util.getInt
import org.andstatus.todoagenda.util.getJsonArray
import org.andstatus.todoagenda.util.getLong
import org.andstatus.todoagenda.util.getString
import org.andstatus.todoagenda.util.optString
import org.andstatus.todoagenda.util.toPrettyJson
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import java.util.Arrays
import kotlin.math.min

/**
 * Useful for logging and mocking ContentProviders
 *
 * @author yvolk@yurivolkov.com
 */
class QueryResult internal constructor(
    val providerType: EventProviderType,
    val widgetId: Int,
    val executedAt: DateTime?
) {
    var uri = Uri.EMPTY
        private set
    private var projection: Array<String> = arrayOf()
    var selection: String = ""
        private set
    private var selectionArgs: Array<String>? = arrayOf()
    private var sortOrder: String? = ""
    val rows: MutableList<QueryRow> = ArrayList()

    constructor(
        providerType: EventProviderType, settings: InstanceSettings, uri: Uri?, projection: Array<String>?,
        selection: String, selectionArgs: Array<String>?, sortOrder: String?
    ) : this(providerType, settings.widgetId, settings.clock.now()) {
        this.uri = uri
        projection?.let { this.projection = it }
        this.selection = selection
        this.selectionArgs = selectionArgs
        this.sortOrder = sortOrder
    }

    fun query(projectionIn: Array<String>?): Cursor {
        val currentProjection = projectionIn ?: projection
        val cursor = MatrixCursor(currentProjection)
        for (row in rows) {
            cursor.addRow(row.getArray(currentProjection))
        }
        return cursor
    }

    fun querySource(projection: Array<String>?): Cursor? {
        Log.i(TAG, "query for source: $providerType")
        val cursor = MatrixCursor(projection)
        when (providerType) {
            EventProviderType.CALENDAR -> {
                cursor.addRow(arrayOf<Any>(1L, TAG, 0x00FF00, "my.test@example.com"))
                return cursor
            }

            EventProviderType.DMFS_OPEN_TASKS -> {
                cursor.addRow(
                    arrayOf<Any>(
                        2L, TAG + ".open.task" + 2L, 0x0FF0000,
                        "my.task@example.com"
                    )
                )
                return cursor
            }

            EventProviderType.SAMSUNG_TASKS -> {
                cursor.addRow(arrayOf<Any>(3L, TAG + "samsung.task" + 3L, 0x0FF0000))
                return cursor
            }

            else -> {
                return null
            }
        }
    }

    fun addRow(cursor: Cursor?) {
        addRow(QueryRow.fromCursor(cursor))
    }

    fun addRow(row: QueryRow) {
        if (projection.isEmpty()) {
            projection = row.columnNames
        }
        rows.add(row)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false
        val that = other as QueryResult
        if (uri != that.uri) return false
        if (!Arrays.equals(projection, that.projection)) return false
        if (selection != that.selection) return false
        if (!Arrays.equals(selectionArgs, that.selectionArgs)) return false
        if (sortOrder != that.sortOrder) return false
        if (rows.size != that.rows.size) return false
        for (ind in rows.indices) {
            if (rows[ind] != that.rows[ind]) {
                return false
            }
        }
        return true
    }

    override fun hashCode(): Int {
        var result = uri.hashCode()
        result = 31 * result + Arrays.hashCode(projection)
        result = 31 * result + selection.hashCode()
        result = 31 * result + if (selectionArgs != null) Arrays.hashCode(selectionArgs) else 0
        result = 31 * result + sortOrder.hashCode()
        for (ind in rows.indices) {
            result = 31 * result + rows[ind].hashCode()
        }
        return result
    }

    override fun toString(): String {
        return try {
            toJson().toPrettyJson()
        } catch (e: SerializationException) {
            (
                TAG + " Error converting to Json " +
                    e.message + "; " + rows.toString()
            )
        }
    }

    fun toJson(): JsonObject = buildJsonObject {
        put(KEY_PROVIDER_TYPE, providerType.id)
        put(KEY_EXECUTED_AT, executedAt!!.millis)
        val zone = executedAt.zone
        put(KEY_TIME_ZONE_ID, zone.id)
        put(KEY_MILLIS_OFFSET_FROM_UTC_TO_LOCAL, zone.getOffset(executedAt))
        put(KEY_STANDARD_MILLIS_OFFSET_FROM_UTC_TO_LOCAL, zone.getStandardOffset(executedAt.millis))
        put(KEY_URI, uri?.toString().orEmpty())
        put(KEY_PROJECTION, JsonArray(projection.map(::JsonPrimitive)))
        put(KEY_SELECTION, selection)
        put(KEY_SELECTION_ARGS, JsonArray(selectionArgs.orEmpty().map(::JsonPrimitive)))
        put(KEY_SORT_ORDER, sortOrder.orEmpty())
        putJsonArray(KEY_ROWS) {
            rows.take(rowsToTake("toJson", rows.size)).forEach { add(it.toJson()) }
        }
    }

    fun dropNullColumns(): QueryResult {
        for (row in rows) {
            row.dropNullColumns()
        }
        return this
    }

    companion object {
        private val TAG = QueryResult::class.java.simpleName
        const val MAX_ROWS_TO_STORE = 2000
        private const val KEY_ROWS = "rows"
        private const val KEY_PROVIDER_TYPE = "providerType"
        private const val KEY_EXECUTED_AT = "executedAt"
        private const val KEY_TIME_ZONE_ID = "timeZoneId"
        private const val KEY_MILLIS_OFFSET_FROM_UTC_TO_LOCAL = "millisOffsetUtcToLocal"
        private const val KEY_STANDARD_MILLIS_OFFSET_FROM_UTC_TO_LOCAL = "standardMillisOffsetUtcToLocal"
        private const val KEY_URI = "uri"
        private const val KEY_PROJECTION = "projection"
        private const val KEY_SELECTION = "selection"
        private const val KEY_SELECTION_ARGS = "selectionArgs"
        private const val KEY_SORT_ORDER = "sortOrder"

        fun rowsToTake(message: String, rowsCount: Int): Int {
            val rowsTotake = min(MAX_ROWS_TO_STORE, rowsCount)
            if (rowsTotake < rowsCount) {
                Log.i(TAG, "$message, Too many rows: $rowsCount. taking: $rowsTotake")
            }
            return rowsTotake
        }

        fun fromJson(json: JsonObject, widgetId: Int): QueryResult {
            val result = QueryResult(
                EventProviderType.fromId(json.getInt(KEY_PROVIDER_TYPE)),
                widgetId,
                DateTime(json.getLong(KEY_EXECUTED_AT), dateTimeZoneFromJson(json))
            )
            result.uri = Uri.parse(json.getString(KEY_URI))
            result.projection = json.getJsonArray(KEY_PROJECTION).map { it.asStoredString() }.toTypedArray()
            result.selection = json.getString(KEY_SELECTION)
            result.selectionArgs = json.getJsonArray(KEY_SELECTION_ARGS).map { it.asStoredString() }.toTypedArray()
            result.sortOrder = json.getString(KEY_SORT_ORDER)
            val jsonArray = json.getJsonArray(KEY_ROWS)
            for (ind in 0 until rowsToTake("fromJson", jsonArray.size)) {
                result.addRow(QueryRow.fromJson(jsonArray[ind].jsonObject))
            }
            return result
        }

        private fun dateTimeZoneFromJson(json: JsonObject): DateTimeZone {
            val zoneId = DateUtil.validatedTimeZoneId(json.optString(KEY_TIME_ZONE_ID))
            return DateTimeZone.forID(if (TextUtils.isEmpty(zoneId)) "UTC" else zoneId)
        }
    }
}
