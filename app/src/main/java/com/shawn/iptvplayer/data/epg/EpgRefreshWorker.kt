package com.shawn.iptvplayer.data.epg

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Data
import com.shawn.iptvplayer.data.local.CatalogDatabase
import java.io.IOException
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Refreshes an independently configured XMLTV guide while network is available. */
class EpgRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val profileId = inputData.getString(KEY_PROFILE_ID).orEmpty()
        if (profileId.isBlank()) return Result.failure()
        val sourceUrl = EpgSourceStore.load(applicationContext, profileId)
        if (sourceUrl.isBlank()) return Result.failure()

        return try {
            val dao = CatalogDatabase.getInstance(applicationContext).catalogDao()
            EpgRepository(dao).importFromUrl(profileId, sourceUrl)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalArgumentException) {
            Result.failure()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_PROFILE_ID = "profile_id"
    }
}

object EpgRefreshScheduler {
    private fun workName(profileId: String) = "epg-refresh-$profileId"

    fun schedule(context: Context, profileId: String) {
        if (profileId.isBlank()) return
        val request = PeriodicWorkRequestBuilder<EpgRefreshWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(
                Data.Builder()
                    .putString(EpgRefreshWorker.KEY_PROFILE_ID, profileId)
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            workName(profileId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context, profileId: String) {
        if (profileId.isNotBlank()) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(profileId))
        }
    }
}
