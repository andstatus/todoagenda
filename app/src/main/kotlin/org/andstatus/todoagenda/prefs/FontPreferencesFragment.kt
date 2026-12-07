package org.andstatus.todoagenda.prefs

import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.os.Bundle
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import org.andstatus.todoagenda.R

/**
 * Font family, text size and the preview of the result: the settings, which are about texts only.
 */
class FontPreferencesFragment :
    PreferenceFragmentCompat(),
    OnSharedPreferenceChangeListener {
    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.preferences_font)
        showFontList()
        showSelectedEntry(InstanceSettings.PREF_TEXT_SIZE_SCALE)
    }

    /**
     * The font list is built from the fonts, installed on the device, because a widget is drawn by
     * the launcher: a font, which is missing on the device, can't be applied.
     */
    private fun showFontList() {
        val fontPreference = findPreference<ListPreference>(InstanceSettings.PREF_FONT_FAMILY) ?: return
        val families = WidgetFonts.availableFamilies()
        fontPreference.entries =
            (listOf(getString(R.string.device_default_font)) + families.map(WidgetFonts::displayName))
                .toTypedArray()
        fontPreference.entryValues = (listOf(WidgetFonts.defaultFamily) + families).toTypedArray()
        fontPreference.summaryProvider =
            Preference.SummaryProvider<ListPreference> { preference ->
                preference.entry?.toString() ?: getString(R.string.device_default_font)
            }
        if (fontPreference.value == null) {
            fontPreference.value = WidgetFonts.defaultFamily
        }
    }

    private fun showSelectedEntry(key: String) =
        findPreference<ListPreference>(key)?.apply {
            summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
        }

    override fun onResume() {
        super.onResume()
        preferenceManager.sharedPreferences!!.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        preferenceManager.sharedPreferences!!.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onSharedPreferenceChanged(
        sharedPreferences: SharedPreferences?,
        key: String?,
    ) {
        when (key) {
            InstanceSettings.PREF_FONT_FAMILY,
            InstanceSettings.PREF_TEXT_SIZE_SCALE,
            -> findPreference<TypographyPreviewPreference>(PREVIEW_KEY)?.refresh()

            else -> {}
        }
    }

    companion object {
        private const val PREVIEW_KEY = "typographyPreview"
    }
}
