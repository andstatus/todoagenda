package org.andstatus.todoagenda.prefs

import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.os.Bundle
import android.text.InputType
import androidx.fragment.app.DialogFragment
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.WidgetConfigurationActivity
import org.andstatus.todoagenda.prefs.dateformat.DateFormatDialog
import org.andstatus.todoagenda.prefs.dateformat.DateFormatPreference

class LayoutPreferencesFragment : PreferenceFragmentCompat(), OnSharedPreferenceChangeListener {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.preferences_layout)
        configureWidgetCornersRadius()
    }

    private fun configureWidgetCornersRadius() {
        val preference =
            findPreference<MultilineEditTextPreference>(InstanceSettings.PREF_WIDGET_CORNERS_RADIUS)
                ?: return
        val default = InstanceSettings.PREF_WIDGET_CORNERS_RADIUS_DEFAULT

        fun radius(value: String?): Int = value?.toIntOrNull()?.coerceIn(
            default,
            InstanceSettings.PREF_WIDGET_CORNERS_RADIUS_MAX
        ) ?: default

        preference.dialogMessage = getString(
            R.string.corners_radius_dialog,
            InstanceSettings.PREF_WIDGET_CORNERS_RADIUS_MAX
        )
        preference.setOnBindEditTextListener { editor ->
            editor.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            editor.selectAll()
        }
        preference.setOnPreferenceChangeListener { _, value ->
            val normalized = radius(value as? String).toString()
            if (normalized != value) preference.text = normalized
            normalized == value
        }
        preference.summaryProvider = Preference.SummaryProvider<MultilineEditTextPreference> {
            val radius = radius(it.text)
            when (radius) {
                default -> getString(R.string.corners_radius_default)
                0 -> getString(R.string.corners_radius_square)
                else -> getString(R.string.corners_radius_value, radius)
            }
        }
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

    private fun showEventEntryLayout() {
        val layout = ApplicationPreferences.getEventEntryLayout(requireActivity())
        findPreference<Preference>(InstanceSettings.PREF_EVENT_ENTRY_LAYOUT)?.setSummary(layout.summaryResId)
        findPreference<Preference>(InstanceSettings.PREF_AUTO_SIZE_COLUMNS)?.isVisible = layout.supportsAutoSizeColumns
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

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            InstanceSettings.PREF_EVENT_ENTRY_LAYOUT -> showEventEntryLayout()
            InstanceSettings.PREF_WIDGET_HEADER_LAYOUT -> showWidgetHeaderLayout()
            InstanceSettings.PREF_MAXLINES_TITLE -> showMaxLinesTitle()
            InstanceSettings.PREF_MAXLINES_DETAILS -> showMaxLinesDetails()
            else -> Unit
        }
    }
}
