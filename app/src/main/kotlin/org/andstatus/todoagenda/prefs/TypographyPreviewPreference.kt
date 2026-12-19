package org.andstatus.todoagenda.prefs

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView
import androidx.core.view.updatePadding
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.util.RemoteViewsUtil
import kotlin.math.roundToInt

class TypographyPreviewPreference(context: Context, attrs: AttributeSet) : Preference(context, attrs) {
    fun refresh() = notifyChanged()

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val family = ApplicationPreferences.getFontFamily(context)
        val scale = ApplicationPreferences.getTextSizeScale(context).scaleValue
        val resources = context.resources
        val density = resources.displayMetrics.density
        val titleSize = resources.getDimension(R.dimen.event_entry_title) * scale / density
        val detailsSize = resources.getDimension(R.dimen.event_entry_details) * scale / density
        val padding = (resources.getDimension(ApplicationPreferences.getEntrySpacing(context).padding) * scale).roundToInt()
        val edgePadding = RemoteViewsUtil.entryEdgePadding(ApplicationPreferences.isCompactLayout(context))
        val outer = (resources.getDimension(edgePadding) * scale).roundToInt()
        holder.findViewById(R.id.typography_preview_entry_one).updatePadding(top = outer, bottom = padding)
        holder.findViewById(R.id.typography_preview_entry_two).updatePadding(top = padding, bottom = outer)
        bindText(holder, R.id.typography_preview_title_one, R.string.typography_preview_entry_title, titleSize, family)
        bindText(holder, R.id.typography_preview_details_one, R.string.typography_preview_entry_details, detailsSize, family)
        bindText(holder, R.id.typography_preview_title_two, R.string.typography_preview_entry_title_second, titleSize, family)
        bindText(holder, R.id.typography_preview_details_two, R.string.typography_preview_entry_details_second, detailsSize, family)
    }

    private fun bindText(holder: PreferenceViewHolder, viewId: Int, textId: Int, size: Float, family: String) {
        val view = holder.findViewById(viewId) as TextView
        view.textSize = size
        view.text = RemoteViewsUtil.withFontFamily(family, context.getText(textId))
    }
}
