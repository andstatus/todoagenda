package org.andstatus.todoagenda.prefs

import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.WidgetConfigurationActivity
import org.andstatus.todoagenda.prefs.dateformat.DateFormatDialog
import org.andstatus.todoagenda.prefs.dateformat.DateFormatPreference

class LayoutPreferencesFragment :
    PreferenceFragmentCompat(),
    OnSharedPreferenceChangeListener {
    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.preferences_layout)
        showSelectedEntry(InstanceSettings.PREF_ENTRY_SPACING)
        showSelectedEntry(InstanceSettings.PREF_TEXT_SIZE_SCALE)
        showFontList()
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

    private fun refreshPreview() {
        findPreference<TypographyPreviewPreference>("typographyPreview")?.refresh()
    }

    /**
     * Shows the currently selected entry as the summary.
     * A summary provider is used instead of setting a summary text directly, because
     * [ListPreference.getSummary] treats the summary as a format string and crashes
     * on '%' characters (e.g. on the "Condensed (80%)" entry).
     */
    private fun showSelectedEntry(key: String) =
        findPreference<ListPreference>(key)?.apply {
            summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
        }

    override fun onResume() {
        super.onResume()
        showEventEntryLayout()
        showWidgetHeaderLayout()
        showMaxLinesTitle()
        showMaxLinesDetails()
        showLastEntryAppearance()
        preferenceManager.sharedPreferences!!.registerOnSharedPreferenceChangeListener(this)
    }

    private fun showEventEntryLayout() =
        findPreference<Preference>(InstanceSettings.PREF_EVENT_ENTRY_LAYOUT)?.apply {
            setSummary(ApplicationPreferences.getEventEntryLayout(requireActivity()).summaryResId)
        }

    private fun showWidgetHeaderLayout() =
        findPreference<Preference>(InstanceSettings.PREF_WIDGET_HEADER_LAYOUT)?.apply {
            setSummary(ApplicationPreferences.getWidgetHeaderLayout(requireActivity()).summaryResId)
        }

    private fun showMaxLinesTitle() =
        findPreference<Preference>(InstanceSettings.PREF_MAXLINES_TITLE)?.apply {
            summary = ApplicationPreferences.getMaxLinesTitle(requireActivity()).toString()
        }

    private fun showMaxLinesDetails() =
        findPreference<Preference>(InstanceSettings.PREF_MAXLINES_DETAILS)?.apply {
            summary = ApplicationPreferences.getMaxLinesDetails(requireActivity()).toString()
        }

    private fun showLastEntryAppearance() =
        findPreference<Preference>(InstanceSettings.PREF_LAST_ENTRY_APPEARANCE)?.setSummary(
            ApplicationPreferences.getLastEntryAppearance(requireActivity()).valueResId,
        )

    override fun onDisplayPreferenceDialog(preference: Preference) {
        var dialogFragment: DialogFragment? = null
        if (preference is DateFormatPreference) {
            dialogFragment = DateFormatDialog(preference)
        }
        if (dialogFragment != null) {
            dialogFragment.setTargetFragment(this, 0)
            dialogFragment.show(requireFragmentManager(), WidgetConfigurationActivity.FRAGMENT_TAG)
        } else {
            super.onDisplayPreferenceDialog(preference)
        }
    }

    override fun onPause() {
        super.onPause()
        preferenceManager.sharedPreferences!!.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(
        sharedPreferences: SharedPreferences?,
        key: String?,
    ) {
        when (key) {
            InstanceSettings.PREF_EVENT_ENTRY_LAYOUT -> showEventEntryLayout()
            InstanceSettings.PREF_WIDGET_HEADER_LAYOUT -> showWidgetHeaderLayout()
            InstanceSettings.PREF_MAXLINES_TITLE -> showMaxLinesTitle()
            InstanceSettings.PREF_MAXLINES_DETAILS -> showMaxLinesDetails()
            InstanceSettings.PREF_FONT_FAMILY,
            InstanceSettings.PREF_TEXT_SIZE_SCALE,
            InstanceSettings.PREF_ENTRY_SPACING,
            -> refreshPreview()

            else -> {}
        }
    }
}
