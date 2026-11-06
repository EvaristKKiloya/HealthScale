package com.techiart.bmicalculator

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth

class AccountBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val preferences = applicationContext.getSharedPreferences("healthscale", Context.MODE_PRIVATE)
        if (!preferences.getBoolean("automatic_backup", true) ||
            FirebaseAuth.getInstance().currentUser == null
        ) {
            return Result.success()
        }
        return AccountCloudBackup.uploadAwait(applicationContext)
            .fold(
                onSuccess = { Result.success() },
                onFailure = { if (runAttemptCount < 3) Result.retry() else Result.failure() }
            )
    }

    companion object {
        const val WORK_NAME = "healthscale-automatic-backup"
    }
}
