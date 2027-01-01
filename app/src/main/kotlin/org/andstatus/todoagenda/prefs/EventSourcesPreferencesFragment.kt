package org.andstatus.todoagenda.prefs

import android.content.Context
import android.graphics.LightingColorFilter
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import org.andstatus.todoagenda.R

class EventSourcesPreferencesFragment : MyPreferenceFragment() {
    var savedActiveSources: List<OrderedEventSource>? = emptyList<OrderedEventSource>()
    var clickedSources: MutableList<EventSource> = ArrayList()

    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.preferences_event_sources)
    }

    override fun onResume() {
        super.onResume()
        loadActiveSources()
    }

    private fun loadActiveSources() {
        val activeSourcesNew = ApplicationPreferences.getActiveEventSources(requireActivity())
        // Source equality ignores availability, which may have changed during a refresh.
        savedActiveSources = activeSourcesNew
        showAllSources(activeSourcesNew)
    }

    private fun showAllSources(activeSources: List<OrderedEventSource>?) {
        preferenceScreen.removeAll()
        val added: MutableList<EventSource> = ArrayList()
        val availableSources = settings.availableEventSources
        for (saved in activeSources!!) {
            val source = availableSources.firstOrNull { it.source == saved.source }?.source ?: saved.source
            added.add(source)
            addAsPreference(source, true)
        }
        for (clicked in clickedSources) {
            if (!added.contains(clicked)) {
                added.add(clicked)
                addAsPreference(clicked, false)
            }
        }
        if (settings.isLiveMode) {
            for (available in availableSources) {
                if (!added.contains(available.source)) {
                    added.add(available.source)
                    addAsPreference(available.source, false)
                }
            }
        }
    }

    private fun addAsPreference(
        source: EventSource,
        isChecked: Boolean,
    ) {
        val checkboxPref = MultilineCheckBoxPreference(requireActivity())
        checkboxPref.title = source.preferenceTitle(requireContext())
        checkboxPref.summary = source.summary
        checkboxPref.icon = getDrawable(source.providerType.isCalendar, source.color)
        checkboxPref.extras.putString(SOURCE_ID, source.toStoredString())
        preferenceScreen.addPreference(checkboxPref)
        checkboxPref.isChecked = isChecked
    }

    private fun getDrawable(
        isCalendar: Boolean,
        color: Int,
    ): Drawable {
        val drawable =
            resources.getDrawable(
                if (isCalendar) R.drawable.prefs_calendar_entry else R.drawable.task_icon,
            )
        drawable.colorFilter = LightingColorFilter(0x0, color)
        return drawable
    }

    override fun onPause() {
        if (selectedSources != savedActiveSources) {
            saveSelectedSources()
        }
        super.onPause()
    }

    fun saveSelectedSources() =
        activity?.let { activity1 ->
            synchronized(setLock) {
                val selectedSources = selectedSources
                Log.i(classTag, "$this Saving ${selectedSources.size}")
                ApplicationPreferences.setActiveEventSources(activity1, selectedSources)
                savedActiveSources = selectedSources
            }
            loadSelectedInOtherInstances()
        }

    private val selectedSources: List<OrderedEventSource>
        get() {
            val preferenceScreen = preferenceScreen
            val prefCount = preferenceScreen.preferenceCount
            val checkedSources = getCheckedSources(preferenceScreen, prefCount)
            val clickedSelectedSources: MutableList<EventSource> = ArrayList()
            for (clicked in clickedSources) {
                if (checkedSources.contains(clicked)) {
                    checkedSources.remove(clicked)
                    clickedSelectedSources.add(clicked)
                }
            }
            // Previously selected sources are first
            val selectedSources: MutableList<OrderedEventSource> =
                OrderedEventSource.fromSources(checkedSources)
            // Then recently selected sources go
            return OrderedEventSource.addAll(selectedSources, clickedSelectedSources)
        }

    private fun getCheckedSources(
        preferenceScreen: PreferenceScreen,
        prefCount: Int,
    ): MutableList<EventSource> {
        val checkedSources: MutableList<EventSource> = ArrayList()
        for (i in 0 until prefCount) {
            val preference = preferenceScreen.getPreference(i)
            if (preference is CheckBoxPreference) {
                val checkBox = preference
                if (checkBox.isChecked) {
                    val eventSource = sourceFromPreference(checkBox)
                    if (eventSource !== EventSource.EMPTY) {
                        checkedSources.add(eventSource)
                    }
                }
            }
        }
        return checkedSources
    }

    private fun loadSelectedInOtherInstances() {
        for (fragment in requireActivity().supportFragmentManager.fragments) {
            if (fragment is EventSourcesPreferencesFragment && fragment !== this) {
                Log.i(classTag, "$this\nFound loaded $fragment")
                fragment.loadActiveSources()
            }
        }
    }

    private fun sourceFromPreference(preference: Preference): EventSource {
        val key = preference.extras.getString(SOURCE_ID)
        return settings.availableEventSources.firstOrNull { it.source.toStoredString() == key }?.source
            ?: savedActiveSources?.firstOrNull { it.source.toStoredString() == key }?.source
            ?: EventSource.fromStoredString(key)
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        if (preference is CheckBoxPreference) {
            val source = sourceFromPreference(preference)
            clickedSources.remove(source)
            clickedSources.add(source) // last clicked is the last in the list
            showAllSources(selectedSources)
        }
        return super.onPreferenceTreeClick(preference)
    }

    companion object {
        private const val SOURCE_ID = "sourceId"
        private val setLock = Any()
    }
}

internal fun EventSource.preferenceTitle(context: Context): String =
    when {
        isAvailable -> title
        providerType.isUnavailable -> context.getString(R.string.provider_unavailable, title)
        providerType.isCalendar -> context.getString(R.string.calendar_not_found, title)
        else -> context.getString(R.string.task_list_not_found, title)
    }
