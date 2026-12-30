package org.andstatus.todoagenda.prefs

/**
 * Horizontal scaling of the text ("synthetic condensed"), because on some devices
 * (e.g. Android 17 with ColorOS) the system's condensed families don't narrow the text.
 */
enum class FontWidthScale(
    val preferenceValue: String,
    val scaleX: Float,
) {
    NORMAL("1.0", 1.0f),
    CONDENSED("0.85", 0.85f);

    companion object {
        fun fromPreferenceValue(preferenceValue: String?): FontWidthScale =
            entries.firstOrNull { it.preferenceValue == preferenceValue } ?: NORMAL
    }
}
