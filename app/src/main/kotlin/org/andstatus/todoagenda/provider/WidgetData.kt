package org.andstatus.todoagenda.provider

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.util.toPrettyJson
import java.util.concurrent.CopyOnWriteArrayList

/**
 * @author yvolk@yurivolkov.com
 */
class WidgetData private constructor(private val jsonData: JsonObject) {
    val results: List<QueryResult> = CopyOnWriteArrayList()

    fun toJsonString(): String = toJson().toPrettyJson()

    fun toJson(): JsonObject {
        return jsonData
    }

    override fun toString(): String = "$TAG:$jsonData"

    fun getSettingsForWidget(
        context: Context,
        storedSettings: InstanceSettings?,
        targetWidgetId: Int,
    ): InstanceSettings {
        val jsonSettings = jsonData[KEY_SETTINGS] as? JsonObject
            ?: return InstanceSettings.EMPTY

        val originalSettings: InstanceSettings =
            InstanceSettings.fromJson(context, storedSettings, targetWidgetId, jsonSettings)
        if (originalSettings.isEmpty) return InstanceSettings.EMPTY

        val results: QueryResultsStorage = QueryResultsStorage.fromJson(targetWidgetId, jsonData)
        return originalSettings.copy(
            widgetId = targetWidgetId,
            proposedInstanceName = originalSettings.widgetInstanceName,
            resultsStorage = results.takeIf { results.results.isNotEmpty() },
        )
    }

    companion object {
        val EMPTY = WidgetData(buildJsonObject {})
        private val TAG = WidgetData::class.java.simpleName
        private const val KEY_SETTINGS = "settings"
        private const val KEY_APP_VERSION_NAME = "versionName"
        private const val KEY_APP_VERSION_CODE = "versionCode"
        private const val KEY_APP_INFO = "applicationInfo"
        private const val KEY_DEVICE_INFO = "deviceInfo"
        private const val KEY_ANDROID_VERSION_CODE = "versionCode"
        private const val KEY_ANDROID_VERSION_RELEASE = "versionRelease"
        private const val KEY_ANDROID_VERSION_CODENAME = "versionCodename"
        private const val KEY_ANDROID_MANUFACTURE = "buildManufacturer"
        private const val KEY_ANDROID_BRAND = "buildBrand"
        private const val KEY_ANDROID_MODEL = "buildModel"
        fun fromJson(jso: JsonObject?): WidgetData {
            return jso?.let { WidgetData(it) } ?: EMPTY
        }

        fun fromSettings(context: Context, settings: InstanceSettings?): WidgetData {
            val json = buildJsonObject {
                try {
                    put(KEY_DEVICE_INFO, deviceInfo)
                    put(KEY_APP_INFO, getAppInfo(context))
                    if (settings != null) {
                        put(KEY_SETTINGS, settings.toJson())
                    }
                } catch (e: SerializationException) {
                    Log.w(TAG, "fromSettings failed; $settings", e)
                }
            }
            return WidgetData(json)
        }

        private fun getAppInfo(context: Context): JsonObject = buildJsonObject {
            try {
                val pm = context.packageManager
                val appContext = context.applicationContext
                val pi = pm.getPackageInfo(
                    (appContext ?: context).packageName, 0
                )
                pi.versionName?.let { put(KEY_APP_VERSION_NAME, it) }
                put(KEY_APP_VERSION_CODE, pi.versionCode)
            } catch (e: PackageManager.NameNotFoundException) {
                put(KEY_APP_VERSION_NAME, "Unable to obtain package information $e")
                put(KEY_APP_VERSION_CODE, -1)
            }
        }

        private val deviceInfo: JsonObject
            get() = buildJsonObject {
                put(KEY_ANDROID_VERSION_CODE, Build.VERSION.SDK_INT)
                put(KEY_ANDROID_VERSION_RELEASE, Build.VERSION.RELEASE)
                put(KEY_ANDROID_VERSION_CODENAME, Build.VERSION.CODENAME)
                put(KEY_ANDROID_MANUFACTURE, Build.MANUFACTURER)
                put(KEY_ANDROID_BRAND, Build.BRAND)
                put(KEY_ANDROID_MODEL, Build.MODEL)
            }
    }
}
