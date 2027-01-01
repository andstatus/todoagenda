package org.andstatus.todoagenda

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import org.andstatus.todoagenda.prefs.InstanceSettings
import org.andstatus.todoagenda.provider.EventProviderType
import org.andstatus.todoagenda.task.astrid.AstridCloneTasksProvider

/** Let Android observe Tasks.org's notifyChange calls even while our process is frozen. */
class TasksChangedJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        // Content triggers are one-shot. Re-arm before requesting the widget update.
        schedule(this, getSystemService(JobScheduler::class.java))
        updateAllWidgets(this)
        return false
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val JOB_ID = 156

        fun sync(context: Context, instances: Collection<InstanceSettings>) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val scheduled = scheduler.getPendingJob(JOB_ID) != null
            val needed = instances.any { settings ->
                settings.activeEventSources.any {
                    it.source.providerType == EventProviderType.ASTRID_CLONE_TASKS ||
                        it.source.providerType == EventProviderType.ASTRID_CLONE_GOOGLE_TASKS
                }
            }
            if (needed && !scheduled) schedule(context, scheduler)
            if (!needed && scheduled) scheduler.cancel(JOB_ID)
        }

        private fun schedule(context: Context, scheduler: JobScheduler) {
            val uri = "content://${AstridCloneTasksProvider.AUTHORITY}".toUri()
            val trigger = JobInfo.TriggerContentUri(
                uri,
                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
            )
            val job =
                JobInfo.Builder(JOB_ID, ComponentName(context, TasksChangedJobService::class.java))
                    .addTriggerContentUri(trigger)
                    .setTriggerContentUpdateDelay(1000)
                    .setTriggerContentMaxDelay(5000)
                    .build()
            if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) {
                Log.w("TasksChangedJobService", "Could not schedule Tasks.org updates")
            }
        }
    }
}
