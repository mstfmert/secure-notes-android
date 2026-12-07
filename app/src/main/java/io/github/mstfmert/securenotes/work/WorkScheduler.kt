package io.github.mstfmert.securenotes.work

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object WorkScheduler {
    const val CLEANUP_WORK_NAME = "expired-notes-cleanup"

    /** Idempotent: keeps the existing schedule if it is already enqueued. */
    fun scheduleCleanup(workManager: WorkManager) {
        val request = PeriodicWorkRequestBuilder<ExpiredNotesCleanupWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(CLEANUP_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
