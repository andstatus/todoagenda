package org.andstatus.todoagenda.util

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

private val prettyJson = Json { prettyPrint = true }

internal fun JsonObject.toPrettyJson(): String = prettyJson.encodeToString(this)

// Older backups can contain numbers and booleans stored as strings.
internal fun JsonObject.has(key: String): Boolean = containsKey(key)

internal fun JsonObject.optInt(key: String): Int = intOrNull(key) ?: 0

internal fun JsonObject.optString(key: String, fallback: String = ""): String =
    this[key]?.asStoredString() ?: fallback

internal fun JsonElement.asStoredString(): String = (this as? JsonPrimitive)?.content ?: toString()

internal fun JsonObject.getInt(key: String): Int =
    intOrNull(key) ?: invalidField(key, "an integer")

private fun JsonObject.intOrNull(key: String): Int? =
    (this[key] as? JsonPrimitive)?.let { it.longOrNull?.toInt() ?: it.doubleOrNull?.toInt() }

internal fun JsonObject.getLong(key: String): Long =
    (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }
        ?: invalidField(key, "a long")

internal fun JsonObject.getBoolean(key: String): Boolean =
    when ((this[key] as? JsonPrimitive)?.content?.lowercase()) {
        "true" -> true
        "false" -> false
        else -> invalidField(key, "a boolean")
    }

internal fun JsonObject.getString(key: String): String =
    this[key]?.asStoredString() ?: invalidField(key, "a string")

internal fun JsonObject.getJsonArray(key: String): JsonArray =
    this[key] as? JsonArray ?: invalidField(key, "an array")

internal fun JsonObject.getJsonObject(key: String): JsonObject =
    this[key] as? JsonObject ?: invalidField(key, "an object")

private fun invalidField(key: String, expected: String): Nothing =
    throw SerializationException("Expected $expected for '$key'")
