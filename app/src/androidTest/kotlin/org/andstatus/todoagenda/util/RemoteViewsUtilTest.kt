package org.andstatus.todoagenda.util

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.View
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.core.spec.style.AnnotationSpec
import io.kotest.matchers.shouldBe
import io.kotest.runner.junit4.KotestTestRunner
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.prefs.EntrySpacing
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.junit.runner.RunWith

@RunWith(KotestTestRunner::class)
class RemoteViewsUtilTest : AnnotationSpec() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun defaultFontFamilyKeepsTextAsIs() {
        val text: CharSequence = "Event title"
        (RemoteViewsUtil.withFontFamily("", text) === text) shouldBe true
    }

    @Test
    fun selectedFontFamilyIsAppliedAsTypefaceSpan() {
        val result = RemoteViewsUtil.withFontFamily("sans-serif-condensed", "Event title")
        val spanned = result as Spanned
        val spans = spanned.getSpans(0, spanned.length, TypefaceSpan::class.java)
        spans.size shouldBe 1
        spans.first().family shouldBe "sans-serif-condensed"
    }

    @Test
    fun existingSpansArePreserved() {
        val source = SpannableString("Event title")
        source.setSpan(
            StyleSpan(Typeface.BOLD),
            0,
            source.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        val result = RemoteViewsUtil.withFontFamily("serif", source) as Spanned
        result.getSpans(0, result.length, TypefaceSpan::class.java).size shouldBe 1
        result.getSpans(0, result.length, StyleSpan::class.java).size shouldBe 1
    }

    @Test
    fun remoteViewsApplyFontFamily() {
        val view = applyToTextView(instance(fontFamily = "sans-serif-condensed"))
        view.text.toString() shouldBe "Event title"
        val spans = (view.text as Spanned).getSpans(0, view.text.length, TypefaceSpan::class.java)
        spans.size shouldBe 1
        spans.first().family shouldBe "sans-serif-condensed"
    }


    @Test
    fun defaultFontSettingsKeepTheLayoutFont() {
        val view = applyToTextView(instance())
        view.text.toString() shouldBe "Event title"
        (view.text is Spanned) shouldBe false
    }

    @Test
    fun entrySpacingIncreasesVerticalPadding() {
        val normal = applyToEntry(EntrySpacing.NORMAL)
        val relaxed = applyToEntry(EntrySpacing.RELAXED)
        val loose = applyToEntry(EntrySpacing.LOOSE)
        (relaxed.paddingTop > normal.paddingTop) shouldBe true
        (loose.paddingTop > relaxed.paddingTop) shouldBe true
        normal.paddingTop shouldBe normal.paddingBottom
    }

    @Test
    fun compactLayoutAffectsOnlyHorizontalPadding() {
        val normal = applyToEntry(EntrySpacing.NORMAL)
        val compact = applyToEntry(EntrySpacing.NORMAL, compactLayout = true)
        (compact.paddingLeft < normal.paddingLeft) shouldBe true
        compact.paddingTop shouldBe normal.paddingTop
        compact.paddingBottom shouldBe normal.paddingBottom
    }

    @Test
    fun compactSpacingRemovesVerticalPaddingOnly() {
        val compact = applyToEntry(EntrySpacing.COMPACT)
        compact.paddingTop shouldBe 0
        compact.paddingBottom shouldBe 0
        (compact.paddingLeft > 0) shouldBe true
    }

    private fun instance(
        fontFamily: String = "",
        entrySpacing: EntrySpacing = EntrySpacing.NORMAL,
        compactLayout: Boolean = false,
    ) = InstanceSettings(
        contextIn = context,
        widgetId = 1,
        entrySpacing = entrySpacing,
        compactLayout = compactLayout,
        fontFamily = fontFamily,
    )

    private fun applyToTextView(settings: InstanceSettings): TextView {
        val rv = RemoteViews(context.packageName, R.layout.event_entry)
        RemoteViewsUtil.setText(settings, rv, R.id.event_entry_title, "Event title")
        return rv.apply(context, null).findViewById(R.id.event_entry_title)
    }

    private fun applyToEntry(
        entrySpacing: EntrySpacing,
        compactLayout: Boolean = false,
    ): View {
        val rv = RemoteViews(context.packageName, R.layout.event_entry)
        RemoteViewsUtil.setEntrySpacing(instance(entrySpacing = entrySpacing, compactLayout = compactLayout), rv)
        return rv.apply(context, null)
    }
}
