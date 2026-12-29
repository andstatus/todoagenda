package org.andstatus.todoagenda.provider

import android.database.Cursor
import android.provider.CalendarContract
import androidx.core.database.getStringOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.provider.QueryRow.TypedValue.CursorFieldType
import org.andstatus.todoagenda.util.has
import org.andstatus.todoagenda.util.optInt
import org.andstatus.todoagenda.util.toPrettyJson

/**
 * Useful for logging and Mocking CalendarContentProvider
 *
 * @author yvolk@yurivolkov.com
 */
class QueryRow {
    private class TypedValue {
        val type: CursorFieldType
        val value: Any?
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || javaClass != other.javaClass) return false
            val that = other as TypedValue
            if (type !== CursorFieldType.UNKNOWN && that.type !== CursorFieldType.UNKNOWN) {
                if (type !== that.type) return false
            }
            return !if (value != null) value.toString() != that.value.toString() else that.value != null
        }

        override fun hashCode(): Int {
            var result = type.hashCode()
            result = 31 * result + (value?.toString()?.hashCode() ?: 0)
            return result
        }

        enum class CursorFieldType(val code: Int) {
            UNKNOWN(-1),
            STRING(Cursor.FIELD_TYPE_STRING) {
                override fun columnToObject(cursor: Cursor, columnIndex: Int): Any? {
                    return cursor.getStringOrNull(columnIndex)
                }
            },
            INTEGER(Cursor.FIELD_TYPE_INTEGER) {
                override fun columnToObject(cursor: Cursor, columnIndex: Int): Any {
                    return cursor.getLong(columnIndex)
                }
            },
            BLOB(Cursor.FIELD_TYPE_BLOB) {
                override fun columnToObject(cursor: Cursor, columnIndex: Int): Any? {
                    return cursor.getBlob(columnIndex)
                }
            },
            FLOAT(Cursor.FIELD_TYPE_FLOAT) {
                override fun columnToObject(cursor: Cursor, columnIndex: Int): Any {
                    return cursor.getDouble(columnIndex)
                }
            },
            NULL(Cursor.FIELD_TYPE_NULL);

            open fun columnToObject(cursor: Cursor, columnIndex: Int): Any? {
                return null
            }

            companion object {
                fun fromColumnType(cursorColumnType: Int): CursorFieldType {
                    for (`val` in entries) {
                        if (`val`.code == cursorColumnType) {
                            return `val`
                        }
                    }
                    return UNKNOWN
                }
            }
        }

        constructor(cursor: Cursor, columnIndex: Int) {
            type = CursorFieldType.fromColumnType(cursor.getType(columnIndex))
            value = type.columnToObject(cursor, columnIndex)
        }

        constructor(any: Any?) : this(CursorFieldType.UNKNOWN, any)
        constructor(type: CursorFieldType, any: Any?) {
            this.type = type
            value = any
        }

        fun toJson(): JsonObject = buildJsonObject {
            put(KEY_TYPE, type.code)
            when (val storedValue = value) {
                null -> Unit // Older snapshots omit the value for null columns.
                is Boolean -> put(KEY_VALUE, storedValue)
                is Number -> {
                    if ((storedValue is Double || storedValue is Float) && !storedValue.toDouble().isFinite()) {
                        throw SerializationException("Non-finite cursor value")
                    }
                    put(KEY_VALUE, storedValue)
                }
                is JsonElement -> put(KEY_VALUE, storedValue)
                else -> put(KEY_VALUE, storedValue.toString())
            }
        }

        companion object {
            private const val KEY_TYPE = "type"
            private const val KEY_VALUE = "value"
            fun fromJson(json: JsonObject): TypedValue {
                var type = CursorFieldType.UNKNOWN
                if (json.has(KEY_TYPE)) {
                    type = CursorFieldType.fromColumnType(json.optInt(KEY_TYPE))
                }
                val value = when (val element = json[KEY_VALUE]) {
                    null, JsonNull -> element
                    is JsonPrimitive -> if (element.isString) {
                        element.content
                    } else {
                        element.longOrNull ?: element.doubleOrNull ?: element.booleanOrNull ?: element.content
                    }
                    else -> element
                }
                return TypedValue(type, value)
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false
        val that = other as QueryRow
        if (mRow.size != that.mRow.size) {
            return false
        }
        for ((key, value) in mRow) {
            if (!that.mRow.containsKey(key)) {
                return false
            }
            if (value != that.mRow[key]) {
                return false
            }
        }
        return mRow == that.mRow
    }

    override fun hashCode(): Int {
        var result = 0
        for ((_, value) in mRow) {
            result += 31 * value.hashCode()
        }
        return result
    }

    private val mRow: MutableMap<String, TypedValue> = HashMap()
    private fun setColumn(columnName: String, columnValue: Any?): QueryRow {
        mRow[columnName] = TypedValue(columnValue)
        return this
    }

    fun setCalendarId(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.CALENDAR_ID, obj)
    }

    fun setEventId(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.EVENT_ID, obj)
    }

    fun setTitle(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.TITLE, obj)
    }

    fun setBegin(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.BEGIN, obj)
    }

    fun setEnd(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.END, obj)
    }

    fun setAllDay(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.ALL_DAY, obj)
    }

    fun setEventLocation(obj: Any?): QueryRow {
        return setColumn(CalendarContract.Instances.EVENT_LOCATION, obj)
    }

    fun setDescription(obj: Any?): QueryRow {
        return setColumn(CalendarContract.Instances.DESCRIPTION, obj)
    }

    fun setHasAlarm(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.HAS_ALARM, obj)
    }

    fun setRRule(obj: Any?): QueryRow {
        return setColumn(CalendarContract.Instances.RRULE, obj)
    }

    override fun toString(): String {
        return try {
            toJson().toPrettyJson()
        } catch (e: SerializationException) {
            (
                TAG + " Error converting to Json " +
                    e.message + "; " + mRow.toString()
            )
        }
    }

    fun setDisplayColor(obj: Any): QueryRow {
        return setColumn(CalendarContract.Instances.DISPLAY_COLOR, obj)
    }

    val columnNames: Array<String>
        get() = mRow.keys.toTypedArray<String>()

    fun getArray(projection: Array<String>): Array<Any?> =
        Array(projection.size) { ind ->
            get(projection[ind])
        }

    private operator fun get(columnName: String?): Any? {
        return if (mRow.containsKey(columnName)) {
            mRow[columnName]!!.value
        } else {
            null
        }
    }

    fun toJson(): JsonObject = buildJsonObject {
        for ((key, value) in mRow) {
            put(key, value.toJson())
        }
    }

    fun dropNullColumns() {
        val it: MutableIterator<Map.Entry<String?, TypedValue>> = mRow.entries.iterator()
        while (it.hasNext()) {
            val (_, value) = it.next()
            if (value.type === CursorFieldType.NULL ||
                value.value == null
            ) {
                it.remove()
            }
        }
    }

    companion object {
        private val TAG = QueryRow::class.java.simpleName
        fun fromCursor(cursor: Cursor?): QueryRow {
            val row = QueryRow()
            if (cursor != null && !cursor.isClosed) {
                for (ind in 0 until cursor.columnCount) {
                    row.mRow[cursor.getColumnName(ind)] = TypedValue(cursor, ind)
                }
            }
            return row
        }

        fun fromJson(json: JsonObject?): QueryRow {
            val row = QueryRow()
            json?.forEach { (columnName, value) ->
                row.mRow[columnName] = TypedValue.fromJson(value.jsonObject)
            }
            return row
        }
    }
}
