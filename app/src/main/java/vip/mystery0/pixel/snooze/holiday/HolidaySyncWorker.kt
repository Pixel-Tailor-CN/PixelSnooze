package vip.mystery0.pixel.snooze.holiday

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class HolidaySyncWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params), KoinComponent {
    private val repository: HolidayRepository by inject()

    override suspend fun doWork(): Result {
        if (repository.runPeriodicSync()) return Result.success()
        return if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
