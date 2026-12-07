package io.github.mstfmert.securenotes.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.testutil.FakeNoteRepository
import io.github.mstfmert.securenotes.testutil.MutableClock
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpiredNotesCleanupWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = FakeNoteRepository()
    private val clock = MutableClock(now = 1_000)

    private val factory = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
            ExpiredNotesCleanupWorker(appContext, workerParameters, repository, clock)
    }

    @Test
    fun deletesExpiredNotesAndReportsTheCount() = runTest {
        repository.notes.value = listOf(
            Note(1, "expired", "", 0, 0, expiresAt = 500),
            Note(2, "valid", "", 0, 0, expiresAt = 5_000),
            Note(3, "forever", "", 0, 0),
        )
        val worker = TestListenableWorkerBuilder<ExpiredNotesCleanupWorker>(context).setWorkerFactory(factory).build()

        val result = worker.doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Success::class.java)
        assertThat((result as ListenableWorker.Result.Success).outputData.getInt(ExpiredNotesCleanupWorker.KEY_DELETED_COUNT, -1))
            .isEqualTo(1)
        assertThat(repository.notes.value.map { it.id }).containsExactly(2L, 3L)
    }

    @Test
    fun schedulerEnqueuesOneUniquePeriodicWork() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val workManager = WorkManager.getInstance(context)

        WorkScheduler.scheduleCleanup(workManager)
        WorkScheduler.scheduleCleanup(workManager) // idempotent

        val infos = workManager.getWorkInfosForUniqueWork(WorkScheduler.CLEANUP_WORK_NAME).get()
        assertThat(infos).hasSize(1)
        assertThat(infos.single().state).isEqualTo(WorkInfo.State.ENQUEUED)
        assertThat(infos.single().periodicityInfo?.repeatIntervalMillis).isEqualTo(15 * 60 * 1000L)
    }
}
