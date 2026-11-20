package com.shawn.iptvplayer.data.epg

import android.content.Context
import com.shawn.iptvplayer.EpgSourceStore
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shawn.iptvplayer.data.local.CatalogDatabase
import java.io.IOException
import kotlinx.coroutines.CancellationException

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
