package org.andstatus.todoagenda.prefs

import androidx.annotation.DimenRes
import org.andstatus.todoagenda.R

enum class EntrySpacing(val preferenceValue: String, @param:DimenRes @get:DimenRes val padding: Int) {
    COMPACT("compact", R.dimen.zero),
    NORMAL("normal", R.dimen.entry_top_bottom_padding),
    RELAXED("relaxed", R.dimen.entry_top_bottom_padding_relaxed),
    LOOSE("loose", R.dimen.entry_top_bottom_padding_loose),
    ;

    companion object {
        fun fromPreferenceValue(value: String, legacyCompactLayout: Boolean): EntrySpacing =
            entries.firstOrNull { it.preferenceValue == value }
                ?: if (legacyCompactLayout) COMPACT else NORMAL
    }
}
