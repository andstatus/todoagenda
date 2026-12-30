package org.andstatus.todoagenda.prefs

import android.content.SharedPreferences
import android.os.Bundle
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import org.andstatus.todoagenda.R

class FontPreferencesFragment :
    PreferenceFragmentCompat(),
    SharedPreferences.OnSharedPreferenceChangeListener {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.preferences_font)
        val font = findPreference<ListPreference>(InstanceSettings.PREF_FONT_FAMILY) ?: return
        val families = WidgetFonts.availableFamilies
        font.entries = (listOf(getString(R.string.device_default_font)) + families.map(WidgetFonts::displayName)).toTypedArray()
        font.entryValues = (listOf("") + families).toTypedArray()
        font.summaryProvider = Preference.SummaryProvider<ListPreference> {
            it.entry ?: it.value?.takeIf(String::isNotBlank)?.let(WidgetFonts::displayName)
                ?: getString(R.string.device_default_font)
        }
    }

    override fun onResume() {
        super.onResume()
        preferenceManager.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        preferenceManager.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        if (key == InstanceSettings.PREF_FONT_FAMILY || key == InstanceSettings.PREF_FONT_WIDTH || key == InstanceSettings.PREF_TEXT_SIZE_SCALE) {
            findPreference<TypographyPreviewPreference>("typographyPreview")?.refresh()
        }
    }
}
