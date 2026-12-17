package com.propel.tiffin

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.propel.tiffin.data.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TrialExpiryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        return@withContext try {
            val repository = UserPreferencesRepository(applicationContext)
            val prefs = repository.get()
            val expiry = prefs.trialExpiryMillis ?: return@withContext Result.success()
            val remaining = expiry - System.currentTimeMillis()
            if (remaining > 0) return@withContext Result.retry()
            val activatedNow = repository.activatePlanIfExpired(System.currentTimeMillis())
            if (activatedNow) TiffinNotifications.showPlanActivated(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
