package org.andstatus.todoagenda.prefs

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.File
import java.io.IOException
import kotlin.math.ceil

/**
 * Fonts offered in the "Font family" list.
 *
 * Font names come from fonts.xml: on many devices the family name is the only way to address
 * a system font by name (the public SystemFonts API returns font files without names).
 * fonts.xml is deprecated by Google and differs per device/vendor, so it is parsed defensively
 * and every candidate is checked by rendering: only fonts whose glyphs really differ from the
 * default and from each other are offered. Nothing here is tied to the font names of one device.
 */
internal object WidgetFonts {
    private const val TAG = "WidgetFonts"
    private const val FONTS_XML = "/system/etc/fonts.xml"
    private const val SAMPLE_SIZE = 26f
    private const val SAMPLE_TEXT = "Team meeting Ag 19:30 – 20:30 All day"

    // Families known to the AOSP font configuration: their names are preferred when two
    // names render identically (e.g. "sans-serif-light" over a vendor copy of the same face).
    private val canonicalFamilies = listOf("sans-serif", "serif", "monospace", "cursive", "casual")
    private val preferredFamilies = canonicalFamilies.toSet()
    private val canonicalAliases = listOf(
        "sans-serif-thin", "sans-serif-light", "sans-serif-medium", "sans-serif-semibold", "sans-serif-black",
        "serif-bold", "sans-serif-condensed", "sans-serif-condensed-light", "sans-serif-condensed-medium",
    )

    val availableFamilies: List<String> by lazy { chooseFamilies(candidateNames()) }

    /** Groups candidates by rendered glyphs and keeps one name per visually distinct font. */
    private fun chooseFamilies(candidates: List<String>): List<String> {
        val defaultSignature = signature(Typeface.DEFAULT)
        val groups = mutableListOf<Pair<IntArray, MutableList<String>>>()
        for (name in candidates) {
            val typeface = Typeface.create(name, Typeface.NORMAL) ?: continue
            if (typeface == Typeface.DEFAULT) continue
            val sample = signature(typeface)
            if (sample.contentEquals(defaultSignature)) continue
            val group = groups.firstOrNull { it.first.contentEquals(sample) }
            if (group != null) group.second += name else groups += sample to mutableListOf(name)
        }
        return groups.map { (_, names) -> chooseName(names) }
    }

    /**
     * Among names that render the same, prefer a name whose base family is a known one:
     * "sans-serif-medium" over "sans-en-medium" (two vendor spellings of the same face).
     */
    private fun chooseName(names: List<String>): String = names.minByOrNull { rank(it) } ?: names.first()

    private fun rank(name: String): Int = when {
        name in preferredFamilies -> canonicalFamilies.indexOf(name)
        name in canonicalAliases -> 100 + canonicalAliases.indexOf(name)
        // Alias of a canonical family with a weight suffix, e.g. "sans-serif-foo"
        name.substringBeforeLast('-', "") in preferredFamilies -> 200
        else -> 1000
    }

    /** Candidate family names: plain families first, then aliases that change the weight. */
    private fun candidateNames(): List<String> {
        val families = mutableListOf<String>()
        val aliases = mutableListOf<String>()
        try {
            File(FONTS_XML).inputStream().use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, null)
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG) continue
                    val name = parser.getAttributeValue(null, "name")?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    when (parser.name) {
                        "family" -> families += name
                        "alias" -> if ((parser.getAttributeValue(null, "weight")?.toIntOrNull() ?: 400) != 400) {
                            aliases += name
                        }
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Cannot read $FONTS_XML, falling back to generic families", e)
        } catch (e: XmlPullParserException) {
            Log.w(TAG, "Cannot parse $FONTS_XML, falling back to generic families", e)
        }
        if (families.isEmpty()) {
            // Android 17+ deprecates fonts.xml; these names are still understood by Typeface.create.
            return listOf(
                "sans-serif", "serif", "monospace", "cursive",
                "sans-serif-thin", "sans-serif-light", "sans-serif-medium",
                "sans-serif-semibold", "sans-serif-black",
            )
        }
        return (families + aliases).distinct()
    }

    /**
     * Rendered image of the sample text: fonts with the same advance widths but different
     * glyph shapes (e.g. a serif and a sans-serif face) give different pixels.
     */
    private fun signature(typeface: Typeface): IntArray {
        val paint = Paint().apply {
            isAntiAlias = true
            textSize = SAMPLE_SIZE
            this.typeface = typeface
            color = 0xFFFFFFFF.toInt()
        }
        val metrics = paint.fontMetrics
        val width = ceil(paint.measureText(SAMPLE_TEXT)).toInt().coerceAtLeast(1) + 4
        val height = ceil(metrics.descent - metrics.ascent).toInt().coerceAtLeast(1) + 4
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawText(SAMPLE_TEXT, 2f, 2f - metrics.ascent, paint)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()
        return pixels
    }

    fun displayName(family: String): String =
        family.replace('-', ' ').replaceFirstChar { it.uppercase() }
}
