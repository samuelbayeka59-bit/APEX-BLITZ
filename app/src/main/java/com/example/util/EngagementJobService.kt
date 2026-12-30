package com.example.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Background JobScheduler service triggered by the Android OS as soon as the device
 * gains internet connectivity — even while Apex Blitz is completely closed.
 *
 * Schedules both:
 * 1. A one-shot NETWORK_TYPE_ANY connect job that fires automatically when internet returns.
 * 2. A periodic 4h NETWORK_TYPE_ANY job for recurring engagement + Firebase announcements.
 */
class EngagementJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val ctx = applicationContext
        val lang = AppLocale.getSavedLanguageCode(ctx)

        jobScope.launch {
            try {
                val onlineNow = isDeviceOnline(ctx)
                if (!onlineNow) {
                    return@launch
                }

                // 1. Flush any notification queued while offline
                NotificationHelper.flushPendingNotifications(ctx)

                // 2. Check latest Firebase Console global announcement if user is signed in
                checkFirebaseAnnouncementsInBackground(ctx)

                // 3. Deliver a fresh non-repeating localized engagement notification only when the app
                // is NOT actively open on screen (fires when the phone connects to internet in background).
                if (!isAppInForeground) {
                    NotificationHelper.triggerOrQueueEngagement(ctx, isOnline = true, langCode = lang)
                }
            } finally {
                // Re-arm periodic + next connect job so future internet reconnects keep working
                schedulePeriodicOnly(ctx)
                if (!isAppInForeground) {
                    scheduleOnNextConnect(ctx, delayMs = REARM_DELAY_MS)
                }
                jobFinished(params, false)
            }
        }
        return true // Async work running on jobScope
    }

    private suspend fun checkFirebaseAnnouncementsInBackground(ctx: Context) {
        runCatching {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            if (uid.isBlank()) return
            val dbId = ctx.getString(R.string.firestore_database_id)
            val snap = FirebaseFirestore.getInstance(dbId)
                .collection("games")
                .document("apex_blitz")
                .collection("announcements")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull() ?: return
            val title = doc.getString("title").orEmpty()
            val body = doc.getString("body").orEmpty()
            val version = doc.getLong("version") ?: 0L
            val sec = doc.getTimestamp("updatedAt")?.seconds ?: 0L
            val active = doc.getBoolean("active") ?: true
            if (!active || body.isBlank()) return

            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val keyToken = "${doc.id}_${version}_${sec}"
            val lastSeen = prefs.getString("last_broadcast_key", null)
            if (keyToken != lastSeen) {
                prefs.edit().putString("last_broadcast_key", keyToken).apply()
                NotificationHelper.showBroadcastNotification(
                    context = ctx,
                    title = title,
                    body = body,
                    notifId = 8800 + (kotlin.math.abs(doc.id.hashCode()) % 50)
                )
            }
        }
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val PREFS_NAME = "apex_blitz_prefs"
        private const val PERIODIC_JOB_ID = 4910
        const val CONNECT_JOB_ID = 4911
        private const val PERIOD_MS = 4L * 3600_000L
        private const val REARM_DELAY_MS = 15L * 60_000L

        /** Updated by MainActivity lifecycle callbacks so background wakeups never pop in-app. */
        @Volatile
        var isAppInForeground: Boolean = false

        private fun isDeviceOnline(context: Context): Boolean {
            return try {
                val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
                val network = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(network) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } catch (_: Exception) {
                false
            }
        }

        private fun scheduleWithFallback(
            scheduler: JobScheduler,
            buildInfo: (persisted: Boolean) -> JobInfo
        ) {
            try {
                val res = scheduler.schedule(buildInfo(true))
                if (res == JobScheduler.RESULT_SUCCESS) return
            } catch (_: Exception) {
            }
            try {
                scheduler.schedule(buildInfo(false))
            } catch (_: Exception) {
            }
        }

        /** Schedules both the recurring periodic job and an immediate next-connect job. */
        fun schedule(context: Context) {
            schedulePeriodicOnly(context)
            scheduleOnNextConnect(context, delayMs = 0L)
        }

        /** Ensures the recurring 4h network-backed job is active without firing an immediate popup. */
        fun schedulePeriodicOnly(context: Context) {
            try {
                val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
                if (scheduler.allPendingJobs.any { it.id == PERIODIC_JOB_ID }) return
                val component = ComponentName(context, EngagementJobService::class.java)
                scheduleWithFallback(scheduler) { persisted ->
                    JobInfo.Builder(PERIODIC_JOB_ID, component)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPeriodic(PERIOD_MS)
                        .setPersisted(persisted)
                        .build()
                }
            } catch (_: Exception) {
            }
        }

        /** Cancels the one-shot connect job while the user is actively inside the app. */
        fun cancelConnectJob(context: Context) {
            try {
                context.getSystemService(JobScheduler::class.java)?.cancel(CONNECT_JOB_ID)
            } catch (_: Exception) {
            }
        }

        /**
         * Arms a one-shot NETWORK_TYPE_ANY job so Android wakes the app immediately when the phone
         * connects to Wi-Fi or mobile data — even if the app process is not running.
         */
        fun scheduleOnNextConnect(context: Context, delayMs: Long = 0L) {
            try {
                val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
                val component = ComponentName(context, EngagementJobService::class.java)
                val safeDelay = delayMs.coerceAtLeast(0L)
                scheduleWithFallback(scheduler) { persisted ->
                    val b = JobInfo.Builder(CONNECT_JOB_ID, component)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPersisted(persisted)
                    if (safeDelay > 0L) {
                        b.setMinimumLatency(safeDelay)
                    }
                    b.build()
                }
            } catch (_: Exception) {
            }
        }
    }
}
