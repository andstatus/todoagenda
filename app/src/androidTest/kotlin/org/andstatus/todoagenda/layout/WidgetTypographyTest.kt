package org.andstatus.todoagenda.layout

import android.os.Parcel
import android.text.Spanned
import android.text.TextPaint
import android.text.style.TypefaceSpan
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.util.RemoteViewsUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTypographyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun monospaceRendersEqualWidthLettersAfterTransferToLauncher() {
        val settings = InstanceSettings(contextIn = context, widgetId = 1, fontFamily = "monospace")
        val views = RemoteViews(context.packageName, R.layout.event_entry)
        RemoteViewsUtil.setText(settings, views, R.id.event_entry_title, "Event title")

        val parcel = Parcel.obtain()
        try {
            views.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val root = RemoteViews.CREATOR.createFromParcel(parcel).apply(context, null)
            val text = root.findViewById<TextView>(R.id.event_entry_title).text as Spanned
            assertEquals("Event title", text.toString())
            val font = text.getSpans(0, text.length, TypefaceSpan::class.java).single()
            assertEquals("monospace", font.family)
            val paint = TextPaint().apply { textSize = 32f }
            assertTrue(paint.measureText("i") < paint.measureText("W"))
            font.updateMeasureState(paint)
            assertEquals(paint.measureText("i"), paint.measureText("W"), 0.1f)
        } finally {
            parcel.recycle()
        }
    }
}
