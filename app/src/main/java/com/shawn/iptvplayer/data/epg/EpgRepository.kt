package com.shawn.iptvplayer.data.epg

import com.shawn.iptvplayer.data.local.CatalogDao
import com.shawn.iptvplayer.data.local.EpgProgramEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

data class EpgGuideChannel(
    val itemId: String,
    val channelName: String,
    val iconUrl: String,
    val current: EpgProgramEntity?,
    val next: EpgProgramEntity?
)

data class EpgImportResult(
    val importedPrograms: Int,
    val matchedChannels: Int,
    val unmatchedChannels: Int
)

/**
 * Provider-independent XMLTV import. The source can be any standards-compliant
 * XMLTV URL or a user-selected local file stream. No IPTV provider EPG endpoint
 * is required.
 */
class EpgRepository(private val dao: CatalogDao) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(3, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun importFromUrl(profileId: String, url: String): EpgImportResult =
        withContext(Dispatchers.IO) {
            val parsed = url.trim().toHttpTvUrl()
            val request = Request.Builder()
                .url(parsed)
                .header("User-Agent", "SHAWN IPTV PLAYER EPG")
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("EPG source returned HTTP ${response.code}.")
                }
                val body = response.body ?: throw IOException("EPG source returned an empty response.")
                body.byteStream().use { input ->
                    importFromStream(profileId, input)
                }
            }
        }

    suspend fun importFromStream(profileId: String, input: InputStream): EpgImportResult =
        withContext(Dispatchers.IO) {
            val parsed = XmlTvParser.parse(input, profileId)
            if (parsed.isEmpty()) throw IOException("No valid programmes were found in this XMLTV source.")

            val liveItems = dao.getActiveLiveItems(profileId)
            val byName = liveItems.groupBy { normalize(it.name) }
            val mapped = parsed.map { program ->
                val key = normalize(program.channelName)
                val exact = byName[key]?.singleOrNull()
                val partial = if (exact == null && key.length >= 4) {
                    liveItems.filter { item ->
                        val candidate = normalize(item.name)
                        candidate.length >= 4 && (candidate.contains(key) || key.contains(candidate))
                    }.singleOrNull()
                } else null
                program.copy(matchedItemId = (exact ?: partial)?.itemId.orEmpty())
            }

            dao.clearEpgPrograms(profileId)
            mapped.chunked(500).forEach { batch -> dao.insertEpgPrograms(batch) }
            val matched = mapped.filter { it.matchedItemId.isNotBlank() }
                .map { it.channelId }.distinct().size
            val total = mapped.map { it.channelId }.distinct().size
            EpgImportResult(
                importedPrograms = mapped.size,
                matchedChannels = matched,
                unmatchedChannels = (total - matched).coerceAtLeast(0)
            )
        }

    suspend fun guide(profileId: String, windowHours: Int = 6): List<EpgGuideChannel> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val liveItems = dao.getActiveLiveItems(profileId)
            val programs = dao.getEpgWindow(
                profileId,
                now,
                now + windowHours.coerceIn(1, 24) * 60L * 60L * 1000L
            ).groupBy { it.matchedItemId }

            liveItems.mapNotNull { channel ->
                val schedule = programs[channel.itemId].orEmpty()
                val current = schedule.firstOrNull {
                    it.startTimeUtc <= now && it.endTimeUtc > now
                }
                val next = schedule.firstOrNull { it.startTimeUtc > now }
                if (current == null && next == null) null
                else EpgGuideChannel(channel.itemId, channel.name, channel.iconUrl, current, next)
            }
        }


    suspend fun channels(profileId: String): List<EpgProgramEntity> =
        withContext(Dispatchers.IO) { dao.getEpgChannels(profileId) }

    suspend fun mapChannel(profileId: String, xmltvChannelId: String, liveItemId: String) =
        withContext(Dispatchers.IO) {
            dao.setEpgChannelMatch(profileId, xmltvChannelId, liveItemId)
        }

    suspend fun scheduleForDay(
        profileId: String,
        liveItemId: String,
        dayOffset: Int
    ): List<EpgProgramEntity> = withContext(Dispatchers.IO) {
        val calendar = java.util.Calendar.getInstance()
        calendar.add(java.util.Calendar.DAY_OF_YEAR, dayOffset.coerceIn(0, 6))
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        val from = calendar.timeInMillis
        calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
        dao.getEpgScheduleForDay(profileId, liveItemId, from, calendar.timeInMillis)
    }

    suspend fun programCount(profileId: String): Int = dao.countEpgPrograms(profileId)

    private fun normalize(value: String): String =
        value.lowercase().filter { it.isLetterOrDigit() }

    private fun String.toHttpTvUrl(): String {
        val parsed = try {
            this.toHttpUrl()
        } catch (_: Exception) {
            throw IllegalArgumentException("Enter a valid HTTP or HTTPS XMLTV URL.")
        }
        if (parsed.scheme != "https" && parsed.scheme != "http") {
            throw IllegalArgumentException("EPG sources must use HTTP or HTTPS.")
        }
        return parsed.toString()
    }
}
