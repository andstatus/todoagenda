package org.andstatus.todoagenda.prefs

import android.graphics.Typeface
import android.graphics.fonts.FontStyle.FONT_WEIGHT_NORMAL
import android.util.Log
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.File
import java.io.IOException

internal object WidgetFonts {
    private val fallbackFamilies = listOf("sans-serif", "sans-serif-condensed", "serif", "monospace", "cursive")

    // Android has no public API for enumerating the named families the launcher can use.
    val availableFamilies: List<String> by lazy {
        (systemFamilies() + fallbackFamilies)
            .distinct()
            .filter { Typeface.create(it, Typeface.NORMAL) != Typeface.DEFAULT }
            .sorted()
    }

    private fun systemFamilies(): List<String> = try {
        File("/system/etc/fonts.xml").inputStream().use { input ->
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            buildList {
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG) continue
                    val name = parser.getAttributeValue(null, "name") ?: continue
                    // Unweighted aliases repeat the regular face under a different name.
                    val weight = parser.getAttributeValue(null, "weight")?.toIntOrNull() ?: FONT_WEIGHT_NORMAL
                    if (name.isNotBlank() &&
                        (
                            parser.name == "family" ||
                                (parser.name == "alias" && weight != FONT_WEIGHT_NORMAL)
                        )
                    ) {
                        add(name)
                    }
                }
            }
        }
    } catch (e: IOException) {
        Log.w("WidgetFonts", "Could not read the system font configuration", e)
        emptyList()
    } catch (e: XmlPullParserException) {
        Log.w("WidgetFonts", "Could not parse the system font configuration", e)
        emptyList()
    }

    fun displayName(family: String): String = family.replace('-', ' ').replaceFirstChar { it.uppercase() }
}
