package org.andstatus.todoagenda.prefs

/**
 * Vertical space above and below an entry of a widget, in dp.
 *
 * [COMPACT] also removes the horizontal padding: this is the old "Compact layout" option.
 */
enum class EntrySpacing(
    val preferenceValue: String,
    val verticalPaddingDp: Int,
) {
    COMPACT("compact", 0),
    NORMAL("normal", 2),
    RELAXED("relaxed", 6),
    LOOSE("loose", 10),
    ;

    val isCompact: Boolean
        get() = this == COMPACT

    companion object {
        fun fromPreferenceValue(preferenceValue: String?): EntrySpacing =
            entries.firstOrNull { it.preferenceValue == preferenceValue } ?: NORMAL

        /** Migrates the old "Compact layout" checkbox, which was stored as a separate boolean */
        fun fromLegacyCompactLayout(isCompactLayout: Boolean): EntrySpacing =
            if (isCompactLayout) COMPACT else NORMAL
    }
}
