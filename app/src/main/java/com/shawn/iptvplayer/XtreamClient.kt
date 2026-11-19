package com.shawn.iptvplayer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Stream helpers retained while the catalogue itself is served from Room/Paging.
 * No credentials or authenticated URLs are written to logs.
 */
object XtreamClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun loadSeriesEpisodes(
        credentials: PlaylistCredentials,
        seriesId: String
    ): List<XtreamEntry> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (attempt in 1..3) {
            try {
                val request = Request.Builder()
                    .url(apiUrl(credentials, "get_series_info", "series_id" to seriesId))
                    .header("User-Agent", "SHAWN IPTV PLAYER")
                    .build()

                return@withContext http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Provider returned HTTP ${response.code} for series information.")
                    }
                    val root = JSONObject(response.body?.string().orEmpty())
                    val episodeObject = root.optJSONObject("episodes") ?: return@use emptyList()
                    val result = mutableListOf<XtreamEntry>()
                    val seasons = episodeObject.keys()
                    while (seasons.hasNext()) {
                        val seasonKey = seasons.next()
                        val seasonArray = episodeObject.optJSONArray(seasonKey) ?: continue
                        for (index in 0 until seasonArray.length()) {
                            val item = seasonArray.optJSONObject(index) ?: continue
                            val id = item.optString("id").ifBlank { item.optString("stream_id") }
                            if (id.isBlank()) continue
                            val info = item.optJSONObject("info")
                            val title = item.optString("title")
                                .ifBlank { info?.optString("name").orEmpty() }
                                .ifBlank { "Episode $id" }
                            result += XtreamEntry(
                                id = id,
                                name = title,
                                icon = info?.optString("movie_image").orEmpty(),
                                categoryId = "",
                                extension = item.optString("container_extension").ifBlank { "mp4" },
                                kind = MediaKind.EPISODE,
                                season = seasonKey
                            )
                        }
                    }
                    result
                }
            } catch (error: Exception) {
                lastError = error
                if (error !is IOException || attempt == 3) break
                delay(500L * (1L shl (attempt - 1)))
            }
        }
        // Deliberately return an empty episode list; the screen presents a retry-able empty state.
        emptyList()
    }

    fun streamUrl(credentials: PlaylistCredentials, entry: XtreamEntry): String {
        val root = credentials.server.trimEnd('/')
        val user = pathPart(credentials.username)
        val pass = pathPart(credentials.password)
        val id = pathPart(entry.id)
        return when (entry.kind) {
            MediaKind.LIVE -> "$root/live/$user/$pass/$id.ts"
            MediaKind.MOVIE -> "$root/movie/$user/$pass/$id.${safeExtension(entry.extension, "mp4")}"
            MediaKind.EPISODE -> "$root/series/$user/$pass/$id.${safeExtension(entry.extension, "mp4")}"
            MediaKind.SERIES -> root
        }
    }

    private fun apiUrl(
        credentials: PlaylistCredentials,
        action: String,
        extra: Pair<String, String>? = null
    ): String {
        val builder = (credentials.server.trimEnd('/') + "/player_api.php")
            .toHttpUrl().newBuilder()
            .addQueryParameter("username", credentials.username)
            .addQueryParameter("password", credentials.password)
            .addQueryParameter("action", action)
        if (extra != null) builder.addQueryParameter(extra.first, extra.second)
        return builder.build().toString()
    }

    private fun pathPart(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun safeExtension(value: String, fallback: String): String {
        val cleaned = value.trim().lowercase().removePrefix(".")
        return if (cleaned.matches(Regex("[a-z0-9]{2,6}"))) cleaned else fallback
    }
}
