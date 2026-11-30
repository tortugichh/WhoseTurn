package com.example.project.reminders

import android.content.Context
import android.database.SQLException
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.project.WhoseTurnApplication
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class ChoreReminderWorker(
    context: Context,
    params: WorkerParameters,
    private val check: ReminderCheck,
) : CoroutineWorker(context, params) {

    constructor(context: Context, params: WorkerParameters) : this(
        context,
        params,
        (context.applicationContext as WhoseTurnApplication).reminderCheck,
    )

    override suspend fun doWork(): Result = try {
        check.run()
        Result.success()
    } catch (error: Exception) {
        if (error is CancellationException || !error.isTemporary()) throw error
        Log.w(TAG, "Could not read due chores", error)
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    private fun Exception.isTemporary(): Boolean = this is IOException || this is SQLException

    private companion object {
        const val TAG = "ChoreReminderWorker"
        const val MAX_ATTEMPTS = 3
    }
}
