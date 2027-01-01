package org.andstatus.todoagenda.util

import android.content.Context
import android.content.res.Resources.NotFoundException
import android.graphics.Color
import android.graphics.Paint
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TypefaceSpan
import android.util.Log
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.AttrRes
import androidx.annotation.DimenRes
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.colors.TextColorPref

object RemoteViewsUtil {
    private val TAG = RemoteViewsUtil::class.java.simpleName
    private const val METHOD_SET_TEXT_SIZE = "setTextSize"
    private const val METHOD_SET_CLIP_TO_OUTLINE = "setClipToOutline"
    private const val METHOD_SET_BACKGROUND_COLOR = "setBackgroundColor"
    private const val METHOD_SET_BACKGROUND_RESOURCE = "setBackgroundResource"
    private const val METHOD_SET_SINGLE_LINE = "setSingleLine"
    private const val METHOD_SET_ALPHA = "setAlpha"
    private const val METHOD_SET_COLOR_FILTER = "setColorFilter"
    private const val METHOD_SET_WIDTH = "setWidth"
    private const val METHOD_SET_MIN_WIDTH = "setMinWidth"
    private const val METHOD_SET_HEIGHT = "setHeight"
    private const val METHOD_SET_PAINT_FLAGS = "setPaintFlags"

    fun setEntryPadding(settings: InstanceSettings, rv: RemoteViews, isFirst: Boolean, isLast: Boolean) {
        val horizontal = if (settings.isCompactLayout) R.dimen.zero else R.dimen.calender_padding
        val betweenEntries = settings.entrySpacing.padding
        val outer = entryEdgePadding(settings.isCompactLayout)
        setPadding(
            settings,
            rv,
            R.id.event_entry,
            horizontal,
            if (isFirst) outer else betweenEntries,
            horizontal,
            if (isLast) outer else betweenEntries,
        )
    }

    @DimenRes
    fun entryEdgePadding(isCompactLayout: Boolean): Int =
        if (isCompactLayout) R.dimen.zero else R.dimen.entry_top_bottom_padding

    fun setText(settings: InstanceSettings, rv: RemoteViews, @IdRes viewId: Int, text: CharSequence) {
        rv.setTextViewText(viewId, withFontFamily(settings.fontFamily, text))
    }

    // The launcher resolves the named family when it draws the widget.
    fun withFontFamily(fontFamily: String, text: CharSequence): CharSequence {
        if (fontFamily.isBlank() || text.isEmpty()) return text
        return SpannableString(text).apply {
            setSpan(TypefaceSpan(fontFamily), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    fun setPadding(
        settings: InstanceSettings,
        rv: RemoteViews,
        @IdRes viewId: Int,
        @DimenRes leftDimenId: Int,
        @DimenRes topDimenId: Int,
        @DimenRes rightDimenId: Int,
        @DimenRes bottomDimenId: Int,
    ) {
        val leftPadding = getScaledValueInPixels(settings, leftDimenId)
        val topPadding = getScaledValueInPixels(settings, topDimenId)
        val rightPadding = getScaledValueInPixels(settings, rightDimenId)
        val bottomPadding = getScaledValueInPixels(settings, bottomDimenId)
        rv.setViewPadding(viewId, leftPadding, topPadding, rightPadding, bottomPadding)
    }

    fun setAlpha(
        rv: RemoteViews,
        viewId: Int,
        alpha: Int,
    ) {
        rv.setInt(viewId, METHOD_SET_ALPHA, alpha)
    }

    fun setColorFilter(rv: RemoteViews, viewId: Int, color: Int) {
        rv.setInt(viewId, METHOD_SET_COLOR_FILTER, color)
    }

    fun setHeaderButtonSize(
        settings: InstanceSettings,
        rv: RemoteViews,
        viewId: Int,
    ) {
        val valuePixels = getDimension(settings.context, R.dimen.widget_header_button_size)
        // density
        val scaledValue = valuePixels * settings.widgetHeaderButtonsScale.scaleValue
        rv.setViewLayoutWidth(viewId, scaledValue, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(viewId, scaledValue, TypedValue.COMPLEX_UNIT_DIP)
    }

    fun setViewWidth(
        settings: InstanceSettings,
        rv: RemoteViews,
        viewId: Int,
        dimenId: Int,
        widthPx: Int?,
    ) {
        rv.setInt(viewId, METHOD_SET_WIDTH, widthPx ?: getScaledValueInPixels(settings, dimenId))
    }

    fun setViewMinWidth(
        settings: InstanceSettings,
        rv: RemoteViews,
        viewId: Int,
        dimenId: Int,
    ) {
        // setWidth on a previously rendered row also set its maximum.
        rv.setInt(viewId, "setMaxWidth", Int.MAX_VALUE)
        rv.setInt(viewId, METHOD_SET_MIN_WIDTH, getScaledValueInPixels(settings, dimenId))
    }

    fun setViewHeight(settings: InstanceSettings, rv: RemoteViews, viewId: Int, dimenId: Int) {
        rv.setInt(viewId, METHOD_SET_HEIGHT, getScaledValueInPixels(settings, dimenId))
    }

    fun setTextSize(settings: InstanceSettings, rv: RemoteViews, viewId: Int, dimenId: Int) {
        rv.setFloat(viewId, METHOD_SET_TEXT_SIZE, getScaledValueInScaledPixels(settings, dimenId))
    }

    fun setTextColor(
        settings: InstanceSettings,
        textColorPref: TextColorPref,
        rv: RemoteViews,
        viewId: Int,
        colorAttrId: Int
    ) {
        val color = settings.colors().getTextColor(settings.context, textColorPref, colorAttrId)
        rv.setTextColor(viewId, color)
    }

    fun setTextStrikethrough(rv: RemoteViews, viewID: Int, isStrikethrough: Boolean) {
        if (isStrikethrough) {
            rv.setInt(
                viewID,
                METHOD_SET_PAINT_FLAGS,
                Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG
            )
        } else {
            rv.setInt(viewID, METHOD_SET_PAINT_FLAGS, Paint.ANTI_ALIAS_FLAG)
        }
    }

    fun setBackgroundColorFromAttr(
        context: Context?,
        rv: RemoteViews,
        viewId: Int,
        colorAttrId: Int
    ) {
        setBackgroundColor(rv, viewId, getColorValue(context, colorAttrId))
    }

    fun setWidgetCornersRadius(rv: RemoteViews, radiusDp: Int) {
        // Explicitly disable clipping when the launcher reuses a previously rounded view.
        rv.setBoolean(android.R.id.background, METHOD_SET_CLIP_TO_OUTLINE, radiusDp >= 0)
        if (radiusDp >= 0) {
            rv.setViewOutlinePreferredRadius(android.R.id.background, radiusDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    fun setBackgroundColor(rv: RemoteViews, viewId: Int, color: Int) {
        rv.setInt(viewId, METHOD_SET_BACKGROUND_COLOR, color)
    }

    fun setBackgroundResource(rv: RemoteViews, viewId: Int, @DrawableRes drawable: Int) {
        rv.setInt(viewId, METHOD_SET_BACKGROUND_RESOURCE, drawable)
    }

    private fun getScaledValueInPixels(settings: InstanceSettings, dimenId: Int): Int {
        val resValue = getDimension(settings.context, dimenId)
        return Math.round(resValue * settings.textSizeScale.scaleValue)
    }

    internal fun getScaledValueInScaledPixels(settings: InstanceSettings, dimenId: Int): Float {
        val resValue = getDimension(settings.context, dimenId)
        val density = settings.context.resources.displayMetrics.density
        return resValue * settings.textSizeScale.scaleValue / density
    }

    fun getColorValue(context: Context?, @AttrRes attrId: Int): Int =
        try {
            val theme = context!!.theme
            val outValue = TypedValue()
            if (theme.resolveAttribute(attrId, outValue, true)) {
                val colorResourceId = outValue.resourceId
                try {
                    context.resources.getColor(colorResourceId, theme)
                } catch (e: Exception) {
                    Log.w(
                        TAG,
                        "context.getResources() failed to resolve color for resource Id:$colorResourceId" +
                            " derived from attribute Id:$attrId",
                        e,
                    )
                    Color.GRAY
                }
            } else {
                Log.w(TAG, "getColorValue failed to resolve color for attribute Id:$attrId")
                Color.GRAY
            }
        } catch (e: Exception) {
            Log.w(TAG, "getColorValue failed to resolve color for attribute Id:$attrId", e)
            Color.GRAY
        }

    private fun getDimension(context: Context?, dimensionResourceId: Int): Float =
        try {
            context!!.resources.getDimension(dimensionResourceId)
        } catch (_: NotFoundException) {
            Log.w(TAG, "getDimension failed for dimension resource Id:$dimensionResourceId")
            0f
        }

    /**
     * Note: Looks like "setEllipsize" is not supported for RemoteViews
     * */
    fun setMaxLines(rv: RemoteViews, viewId: Int, maxLines: Int) {
        rv.setInt(viewId, "setMaxLines", maxLines)
    }

    fun setMultiline(rv: RemoteViews, viewId: Int, multiLine: Boolean) {
        rv.setBoolean(viewId, METHOD_SET_SINGLE_LINE, !multiLine)
    }

    fun setImageFromAttr(context: Context?, rv: RemoteViews, viewId: Int, attrResId: Int) {
        val outValue = TypedValue()
        if (context!!.theme.resolveAttribute(attrResId, outValue, true)) {
            setImage(rv, viewId, outValue.resourceId)
        } else {
            Log.w(
                TAG,
                "setImageFromAttr: not found; attrResId:" + attrResId + ", resourceId:" + outValue.resourceId +
                    ", out:" + outValue + ", context:" + context,
            )
        }
    }

    fun setImage(rv: RemoteViews, viewId: Int, resId: Int) {
        rv.setImageViewResource(viewId, resId)
    }
}
