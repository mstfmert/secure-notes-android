package io.github.mstfmert.securenotes.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.mstfmert.securenotes.core.Clock
import io.github.mstfmert.securenotes.data.NoteRepository

/**
 * Periodically deletes self-destructing notes whose timer ran out.
 * The UI already hides expired notes immediately; this worker removes them from disk
 * even if the app is never opened again.
 */
@HiltWorker
class ExpiredNotesCleanupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val notes: NoteRepository,
    private val clock: Clock,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val deleted = notes.deleteExpired(clock.nowMillis())
        Result.success(workDataOf(KEY_DELETED_COUNT to deleted))
    } catch (e: Exception) {
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    companion object {
        const val KEY_DELETED_COUNT = "deleted_count"
        private const val MAX_ATTEMPTS = 3
    }
}
