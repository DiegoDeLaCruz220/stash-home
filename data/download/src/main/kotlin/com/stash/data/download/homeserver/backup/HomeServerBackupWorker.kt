package com.stash.data.download.homeserver.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Stash Home: uploads the backup. A failed upload (server off, no Tailscale, no signal) is retried
 * with backoff, so a phone that was away catches up by itself once the server is back. Nothing on
 * the phone waits for it.
 */
@HiltWorker
class HomeServerBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backup: HomeServerBackup,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val problem = backup.upload() ?: return Result.success()
        if (problem.startsWith("Not signed in")) return Result.success()
        return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    companion object {
        private const val PERIODIC = "home_server_backup"
        private const val NOW = "home_server_backup_now"
        private const val MAX_ATTEMPTS = 20

        private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Every few hours, while signed in. Safe to call on every start. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<HomeServerBackupWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** Soon, for example after a sync or a change worth keeping; coalesced with any waiting run. */
        fun runSoon(context: Context, delayMinutes: Long = 2) {
            val request = OneTimeWorkRequestBuilder<HomeServerBackupWorker>()
                .setConstraints(constraints)
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
