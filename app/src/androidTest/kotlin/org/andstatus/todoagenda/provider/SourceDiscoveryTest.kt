package org.andstatus.todoagenda.provider

import android.appwidget.AppWidgetManager
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.shouldBe
import org.andstatus.todoagenda.R
import org.andstatus.todoagenda.RemoteViewsFactory
import org.andstatus.todoagenda.dispatchWidgetAction
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.EventSource
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.prefs.OrderedEventSource
import org.andstatus.todoagenda.prefs.preferenceTitle
import org.junit.After
import org.junit.Test

class SourceDiscoveryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val tasks = EventProviderType.ASTRID_CLONE_TASKS
    private val saved = EventSource(tasks, 7, "Inbox", "", 0, false)
    private val provider = ListProvider()
    private val testContext = object : ContextWrapper(context) {
        override fun getApplicationContext(): Context = this
        override fun getSystemService(name: String): Any? =
            if (name == APPWIDGET_SERVICE) null else super.getSystemService(name)

        override fun sendBroadcast(intent: Intent) = Unit
        override fun getContentResolver(): ContentResolver = ContentResolver.wrap(provider)
    }

    @After
    fun restoreProviders() {
        AllSettings.reInitialize(context)
    }

    @Test
    fun failedQueryThenMissingListThenRecovery() {
        fun discover(): EventSource {
            EventProviderType.initialize(testContext, true)
            return EventSource.fromJson(saved.toJson()).toAvailable()
        }

        val unavailable = discover()
        unavailable.preferenceTitle(context) shouldBe context.getString(R.string.provider_unavailable, "Inbox")
        tasks.isPermissionNeeded shouldBe false
        val settings = InstanceSettings(null, 1, activeEventSourcesIn = listOf(OrderedEventSource(unavailable, 1)))
        settings.hasUnavailableSources shouldBe true

        provider.lists = { throw IllegalArgumentException("Provider unavailable") }
        discover().preferenceTitle(context) shouldBe context.getString(R.string.provider_unavailable, "Inbox")

        provider.lists = { MatrixCursor(columns) }
        val missing = discover()
        missing.preferenceTitle(context) shouldBe context.getString(R.string.task_list_not_found, "Inbox")
        val calendar = EventSource(EventProviderType.CALENDAR, 9, "Work", "", 0, false)
        calendar.preferenceTitle(context) shouldBe context.getString(R.string.calendar_not_found, "Work")

        provider.lists = { MatrixCursor(columns).apply { addRow(arrayOf<Any>(7, "Inbox", 0)) } }
        val recovered = discover()
        recovered.preferenceTitle(context) shouldBe "Inbox"
        settings.copy(activeEventSourcesIn = listOf(OrderedEventSource(recovered, 1))).hasUnavailableSources shouldBe false
    }

    @Test
    fun onlyManualRefreshRetriesUnavailableSelections() {
        AllSettings.reInitialize(testContext)
        val widgetId = 195
        val settings = InstanceSettings(null, widgetId, activeEventSourcesIn = listOf(OrderedEventSource(saved, 1)))
        AllSettings.loadedInstances[widgetId] = settings
        provider.lists = { MatrixCursor(columns).apply { addRow(arrayOf<Any>(7, "Inbox", 0)) } }

        fun dispatch(action: String) {
            dispatchWidgetAction(testContext, Intent(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }

        dispatch(Intent.ACTION_TIME_CHANGED)
        tasks.isUnavailable shouldBe true
        dispatch(RemoteViewsFactory.ACTION_REFRESH)
        tasks.isUnavailable shouldBe false
        val recovered = saved.toAvailable()
        recovered.isAvailable shouldBe true

        AllSettings.loadedInstances[widgetId] = settings.copy(activeEventSourcesIn = listOf(OrderedEventSource(recovered, 1)))
        provider.lists = { null }
        dispatch(RemoteViewsFactory.ACTION_REFRESH)
        tasks.isUnavailable shouldBe false
    }

    private val columns = arrayOf("cdl_id", "cdl_name", "cdl_color")

    private class ListProvider : ContentProvider() {
        var lists: () -> Cursor? = { null }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = when (uri.lastPathSegment) {
            "lists" -> lists()
            "google_lists" -> MatrixCursor(arrayOf("gtl_id", "gtl_title", "gtl_color")).apply {
                addRow(arrayOf<Any>(42, "Other", 0))
            }
            else -> MatrixCursor(arrayOf("_id"))
        }

        override fun onCreate() = true
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    }
}
