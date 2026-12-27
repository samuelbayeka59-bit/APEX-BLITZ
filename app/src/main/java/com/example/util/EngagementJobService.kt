package com.example.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/**
 * Background JobScheduler service delivering varied localized notifications (FR/EN/ES)
 * whenever the device has internet connectivity — even while the app is closed.
 */
class EngagementJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val ctx = applicationContext
        val lang = AppLocale.getSavedLanguageCode(ctx)
        NotificationHelper.flushPendingNotifications(ctx)
        NotificationHelper.triggerOrQueueEngagement(ctx, isOnline = true, langCode = lang)
        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    companion object {
        private const val JOB_ID = 4910
        private const val PERIOD_MS = 4L * 3600_000L

        fun schedule(context: Context) {
            try {
                val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
                if (scheduler.allPendingJobs.any { it.id == JOB_ID }) return
                val component = ComponentName(context, EngagementJobService::class.java)
                val info = JobInfo.Builder(JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(PERIOD_MS)
                    .setPersisted(true)
                    .build()
                scheduler.schedule(info)
            } catch (_: Exception) {
            }
        }
    }
}
