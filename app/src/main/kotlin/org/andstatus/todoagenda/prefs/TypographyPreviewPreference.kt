package org.andstatus.todoagenda.prefs

import android.content.Context
import android.text.Spannable
import android.text.SpannableString
import android.text.style.TypefaceSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import org.andstatus.todoagenda.R

/**
 * Shows how the selected font, text size and spacing between entries look in the widget,
 * so the result is visible before returning to the home screen.
 */
class TypographyPreviewPreference(
    context: Context,
    attrs: AttributeSet? = null,
) : Preference(context, attrs) {
    init {
        layoutResource = R.layout.preference_typography_preview
        isSelectable = false
    }

    fun refresh() = notifyChanged()

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val padding = TypographyPreview.spacingPx(context)
        listOf(
            R.id.typography_preview_entry_one to R.id.typography_preview_title_one,
            R.id.typography_preview_entry_two to R.id.typography_preview_title_two,
        ).forEach { (entryId, titleId) ->
            holder.findViewById(entryId)?.setPadding(0, padding, 0, padding)
            applyFont(holder, titleId, textSizeSp(R.dimen.event_entry_title))
        }
        applyFont(holder, R.id.typography_preview_details_one, textSizeSp(R.dimen.event_entry_details))
        applyFont(holder, R.id.typography_preview_details_two, textSizeSp(R.dimen.event_entry_details))
    }

    private fun applyFont(
        holder: PreferenceViewHolder,
        viewId: Int,
        textSizeSp: Float,
    ) {
        val view = holder.findViewById(viewId) as? TextView ?: return
        view.textSize = textSizeSp
        view.text = TypographyPreview.spannedText(context, view.text)
    }

    private fun textSizeSp(dimenId: Int): Float {
        val scale =
            TextSizeScale
                .fromPreferenceValue(ApplicationPreferences.getString(context, InstanceSettings.PREF_TEXT_SIZE_SCALE, ""))
                .scaleValue
        val pixels = context.resources.getDimension(dimenId) * scale
        return pixels / context.resources.displayMetrics.scaledDensity
    }

    object TypographyPreview {
        fun spacingPx(context: Context): Int {
            val settings = ApplicationPreferences.getEntrySpacing(context)
            val density = context.resources.displayMetrics.density
            return Math.round(settings.verticalPaddingDp * density)
        }

        fun spannedText(
            context: Context,
            text: CharSequence,
        ): CharSequence {
            val family = ApplicationPreferences.getFontFamily(context)
            if (family.isBlank()) return text
            return SpannableString(text).apply {
                setSpan(TypefaceSpan(family), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
}
