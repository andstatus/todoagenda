package org.andstatus.todoagenda

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.net.toUri
import org.andstatus.todoagenda.prefs.AllSettings
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.util.DateUtil
import org.joda.time.DateTime
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class EnvironmentChangedReceiver : BroadcastReceiver() {
    private fun unRegister(context: Context) {
        context.unregisterReceiver(this)
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        Log.i(TAG, "Received intent: $intent")
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AllSettings.ensureLoadedFromFiles(context)
            clearBootCompleted(context)
        } else {
            if (intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                scheduleStartOfDayAlarms(context, AllSettings.getInstances(context))
            }
            dispatchWidgetAction(context, intent)
        }
    }

    companion object {
        private val registeredReceiver = AtomicReference<EnvironmentChangedReceiver>()
        private val TAG = EnvironmentChangedReceiver::class.java.simpleName

        fun registerReceivers(instances: Map<Int, InstanceSettings>) {
            if (instances.isEmpty()) return
            val instanceSettings = instances.values.iterator().next()
            val context = instanceSettings.context.applicationContext
            synchronized(registeredReceiver) {
                val receiver = EnvironmentChangedReceiver()
                EventProviderType.registerProviderChangedReceivers(context, receiver)
                val filter = IntentFilter()
                filter.addAction(Intent.ACTION_CONFIGURATION_CHANGED)
                filter.addAction(Intent.ACTION_DREAMING_STOPPED)
                filter.addAction(Intent.ACTION_TIME_CHANGED)
                filter.addAction(Intent.ACTION_TIMEZONE_CHANGED)
                context.registerReceiver(receiver, filter)
                val oldReceiver = registeredReceiver.getAndSet(receiver)
                oldReceiver?.unRegister(context)
                scheduleStartOfDayAlarms(context, instances)
                schedulePeriodicAlarms(context, instances)
                TasksChangedJobService.sync(context, instances.values)
                Log.i(TAG, "Receivers are registered")
            }
        }

        private fun scheduleStartOfDayAlarms(
            context: Context,
            instances: Map<Int, InstanceSettings>,
        ) {
            val alarmTimes: MutableSet<DateTime> = HashSet()
            for (settings in instances.values) {
                alarmTimes.add(
                    settings.clock
                        .now()
                        .withTimeAtStartOfDay()
                        .plusDays(1),
                )
            }
            for ((counter, alarmTime) in alarmTimes.withIndex()) {
                val intent =
                    Intent(context, EnvironmentChangedReceiver::class.java)
                        .setAction(RemoteViewsFactory.ACTION_MIDNIGHT_ALARM)
                        .setData("intent:midnightAlarm$counter".toUri())
                val pendingIntent =
                    PendingIntent.getBroadcast(
                        context,
                        RemoteViewsFactory.REQUEST_CODE_MIDNIGHT_ALARM + counter,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT + PendingIntent.FLAG_IMMUTABLE,
                    )
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager?
                // setAndAllowWhileIdle is delivered from Doze (possibly inexact), unlike a
                // plain set(), so the header date is refreshed shortly after midnight even when
                // the device is idle.
                am?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime.millis, pendingIntent)
            }
        }

        private fun schedulePeriodicAlarms(
            context: Context,
            instances: Map<Int, InstanceSettings>,
        ) {
            var periodMinutes = TimeUnit.DAYS.toMinutes(1).toInt()
            for (settings in instances.values) {
                val period = settings.refreshPeriodMinutes
                if (period in 1..<periodMinutes) {
                    periodMinutes = period
                }
            }
            val intent =
                Intent(context, EnvironmentChangedReceiver::class.java)
                    .setAction(RemoteViewsFactory.ACTION_PERIODIC_ALARM)
            val pendingIntent =
                PendingIntent.getBroadcast(
                    context,
                    RemoteViewsFactory.REQUEST_CODE_PERIODIC_ALARM,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT + PendingIntent.FLAG_IMMUTABLE,
                )
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager?
            if (am != null) {
                val alarmTime = DateUtil.exactMinutesPlusMinutes(DateTime.now(), periodMinutes)
                am.setInexactRepeating(
                    AlarmManager.RTC,
                    alarmTime.millis,
                    TimeUnit.MINUTES.toMillis(periodMinutes.toLong()),
                    pendingIntent,
                )
            }
        }

        fun forget() {
            registeredReceiver.set(null)
        }
    }
}
