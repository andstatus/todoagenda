package org.andstatus.todoagenda.prefs.colors

import android.content.Context
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.InstanceSettings.Companion.PREF_DARK_THEME
import org.andstatus.todoagenda.util.getJsonObject
import org.andstatus.todoagenda.util.has

class ColorThemes(
    private val themesMap: Map<ColorThemeType, ColorTheme> = emptyMap(),
) {
    fun hasTheme(colorThemeType: ColorThemeType): Boolean = themesMap.containsKey(colorThemeType)

    operator fun plus(colorTheme: ColorTheme?): ColorThemes =
        colorTheme?.let {
            ColorThemes(themesMap + (it.colorThemeType to it))
        } ?: this

    fun theme(
        context: Context?,
        colorSettingsSource: ColorSettingsSource,
        darkLightTheme: DarkLightTheme,
    ): ColorTheme {
        if (!colorSettingsSource.supportedByDevice) {
            error("$colorSettingsSource is not supported by the device")
        }
        if (context == null) {
            return manualColorTheme(ColorThemeType.LIGHT)
        }
        val isDarkThemeOn = InstanceSettings.isDarkThemeOn(context)
        val colorThemeType = colorSettingsSource.themeType(darkLightTheme, isDarkThemeOn)
        return if (colorSettingsSource.manuallyDefinedColors) {
            manualColorTheme(colorThemeType)
        } else {
            // Only colors are provided by the device, settings are stored in this theme
            dynamicColorTheme(
                context,
                colorSettingsSource,
                darkLightTheme.isDark(isDarkThemeOn),
                themesMap[colorThemeType],
            )
        }
    }

    fun manualColorTheme(colorThemeType: ColorThemeType): ColorTheme {
        themesMap[colorThemeType]?.let { return it }
        val otherTheme =
            when (colorThemeType) {
                ColorThemeType.DARK -> themesMap[ColorThemeType.LIGHT]
                ColorThemeType.LIGHT -> themesMap[ColorThemeType.DARK]
                else -> null
            }
        // Settings of the other theme are a starting point for the not yet customized one
        return (otherTheme as? ManualColorTheme)?.copy(colorThemeType = colorThemeType)
            ?: if (colorThemeType.manuallyDefinedColors) {
                ManualColorTheme(colorThemeType)
            } else {
                error("Unexpected colorThemeType $colorThemeType")
            }
    }

    fun writeJson(json: JsonObjectBuilder) {
        val themes = themesMap.values
            .filter { it.colorThemeType.supportedByDevice }
            .map { it.toJson() }
        json.put(PREF_COLOR_THEMES, JsonArray(themes))
    }

    companion object {
        const val PREF_COLOR_THEMES = "colorThemes"

        fun fromJson(rootJson: JsonObject): ColorThemes {
            val themesArray: JsonArray =
                rootJson[PREF_COLOR_THEMES] as? JsonArray
                    ?: return fromJsonV4p14(rootJson)

            return themesArray
                .mapNotNull { theme ->
                    val themeJson = theme as? JsonObject
                        ?: throw SerializationException("Expected an object in '$PREF_COLOR_THEMES'")
                    ColorTheme
                        .fromJson(null, themeJson)
                        .takeIf { it.colorThemeType.supportedByDevice }
                }.associateBy { it.colorThemeType }
                .let {
                    ColorThemes(it)
                }
        }

        /** For app versions up to 4.14 */
        private fun fromJsonV4p14(json: JsonObject): ColorThemes {
            val colorThemeMap: MutableMap<ColorThemeType, ColorTheme> = mutableMapOf()
            ColorTheme
                .fromJson(ColorThemeType.LIGHT, json)
                .also {
                    colorThemeMap[it.colorThemeType] = it
                }
            if (ColorThemeType.DARK.supportedByDevice && json.has(PREF_DARK_THEME)) {
                // Use the settings stored at the widget level as defaults for the legacy dark theme.
                val widgetDefaults = json.filterKeys {
                    it == ColorTheme.PREF_TEXT_SHADOW || it == ColorTheme.PREF_TIME_UNTIL_BACKGROUND_SOURCE
                }
                val legacyDarkThemeJson = JsonObject(widgetDefaults + json.getJsonObject(PREF_DARK_THEME))
                ColorTheme
                    .fromJson(ColorThemeType.DARK, legacyDarkThemeJson)
                    .also {
                        colorThemeMap[it.colorThemeType] = it
                    }
            }
            return ColorThemes(colorThemeMap.toMap())
        }
    }
}
