package org.andstatus.todoagenda.prefs

import android.util.Log
import java.io.File

/**
 * Font families, available on the device.
 *
 * A widget is drawn by the launcher process, so only the fonts, installed on the device, can be
 * used: the family name is passed to [android.graphics.Typeface.create] in the launcher.
 * The names are read from the system font configuration; Android has no public API to list them.
 */
object WidgetFonts {
    private val TAG = WidgetFonts::class.java.simpleName
    private val SYSTEM_FONTS_FILE = File("/system/etc/fonts.xml")
    private val FAMILY_NAME = Regex("<family\\s+name=\"([^\"]+)\"")

    /** The generic families, which exist on every Android, in case the system file is unreadable */
    private val FALLBACK_FAMILIES =
        listOf(
            "sans-serif",
            "sans-serif-condensed",
            "sans-serif-light",
            "sans-serif-medium",
            "serif",
            "monospace",
            "casual",
            "cursive",
        )

    /** Empty value means "the font of the layout", i.e. the device default one */
    val defaultFamily: String = ""

    fun availableFamilies(): List<String> = (systemFamilies() + FALLBACK_FAMILIES).distinct().sorted()

    private fun systemFamilies(): List<String> =
        try {
            if (!SYSTEM_FONTS_FILE.canRead()) {
                emptyList()
            } else {
                FAMILY_NAME
                    .findAll(SYSTEM_FONTS_FILE.readText())
                    .map { it.groupValues[1] }
                    .filter { it.isNotBlank() && !it.startsWith("fallback") }
                    .toList()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read ${SYSTEM_FONTS_FILE.path}", e)
            emptyList()
        }

    /** Human readable name of a family, as it is shown in the settings */
    fun displayName(family: String): String =
        family
            .replace('-', ' ')
            .replaceFirstChar { it.uppercase() }
}
