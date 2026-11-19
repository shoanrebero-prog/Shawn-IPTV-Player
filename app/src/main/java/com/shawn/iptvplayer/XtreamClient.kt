package com.shawn.iptvplayer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object XtreamClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun loadPlaylist(credentials: PlaylistCredentials): LoadResult =
        withContext(Dispatchers.IO) {
            try {
                val authRequest = Request.Builder()
                    .url(apiUrl(credentials, null))
                    .header("User-Agent", "SHAWN IPTV PLAYER/1.1")
                    .build()
                val authJson = http.newCall(authRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext LoadResult(false, "Login server returned HTTP ${response.code}.")
                    }
                    JSONObject(response.body?.string().orEmpty())
                }
                val userInfo = authJson.optJSONObject("user_info")
                    ?: return@withContext LoadResult(false, "The server did not return a valid Xtream account response.")
                val auth = userInfo.optInt("auth", 0)
                val accountStatus = userInfo.optString("status", "")
                if (auth != 1 || accountStatus.equals("Disabled", true) ||
                    accountStatus.equals("Expired", true)) {
                    return@withContext LoadResult(false, "Login failed or the IPTV account is not active.")
                }

                val liveCats = getArray(credentials, "get_live_categories")
                val liveStreams = getArray(credentials, "get_live_streams")
                val movieCats = getArray(credentials, "get_vod_categories")
                val movies = getArray(credentials, "get_vod_streams")
                val seriesCats = getArray(credentials, "get_series_categories")
                val series = getArray(credentials, "get_series")

                val catalog = XtreamCatalog(
                    liveCategories = parseCategories(liveCats),
                    live = parseEntries(liveStreams, MediaKind.LIVE),
                    movieCategories = parseCategories(movieCats),
                    movies = parseEntries(movies, MediaKind.MOVIE),
                    seriesCategories = parseCategories(seriesCats),
                    series = parseEntries(series, MediaKind.SERIES)
                )
                val total = catalog.live.size + catalog.movies.size + catalog.series.size
                val message = if (total == 0) {
                    "Login accepted, but the provider returned no Live TV, Movies or Series catalogue."
                } else {
                    "Loaded ${catalog.live.size} live channels • ${catalog.movies.size} movies • ${catalog.series.size} series."
                }
                LoadResult(true, message, catalog)
            } catch (e: Exception) {
                LoadResult(false, "Could not load playlist: ${e.message ?: "Check the server and internet connection."}")
            }
        }

    suspend fun loadSeriesEpisodes(credentials: PlaylistCredentials, seriesId: String): List<XtreamEntry> =
        withContext(Dispatchers.IO) {
            try {
                val url = apiUrl(credentials, "get_series_info", "series_id" to seriesId)
                val request = Request.Builder().url(url).header("User-Agent", "SHAWN IPTV PLAYER/1.1").build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val root = JSONObject(response.body?.string().orEmpty())
                    val episodeObject = root.optJSONObject("episodes") ?: return@withContext emptyList()
                    val result = mutableListOf<XtreamEntry>()
                    val keys = episodeObject.keys()
                    while (keys.hasNext()) {
                        val seasonKey = keys.next()
                        val seasonArray = episodeObject.optJSONArray(seasonKey) ?: continue
                        for (i in 0 until seasonArray.length()) {
                            val item = seasonArray.optJSONObject(i) ?: continue
                            val id = item.optString("id").ifBlank { item.optString("stream_id") }
                            if (id.isBlank()) continue
                            val info = item.optJSONObject("info")
                            val title = item.optString("title")
                                .ifBlank { info?.optString("name").orEmpty() }
                                .ifBlank { "Episode $id" }
                            result.add(
                                XtreamEntry(
                                    id = id, name = title, icon = info?.optString("movie_image").orEmpty(),
                                    categoryId = "",
                                    extension = item.optString("container_extension").ifBlank { "mp4" },
                                    kind = MediaKind.EPISODE, season = seasonKey
                                )
                            )
                        }
                    }
                    result
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    fun streamUrl(credentials: PlaylistCredentials, entry: XtreamEntry): String {
        val root = credentials.server.trimEnd('/')
        val user = pathPart(credentials.username)
        val pass = pathPart(credentials.password)
        val id = pathPart(entry.id)
        return when (entry.kind) {
            MediaKind.LIVE -> "$root/live/$user/$pass/$id.ts"
            MediaKind.MOVIE -> "$root/movie/$user/$pass/$id.${entry.extension.ifBlank { "mp4" }}"
            MediaKind.EPISODE -> "$root/series/$user/$pass/$id.${entry.extension.ifBlank { "mp4" }}"
            MediaKind.SERIES -> root
        }
    }

    private fun getArray(credentials: PlaylistCredentials, action: String): JSONArray {
        val request = Request.Builder()
            .url(apiUrl(credentials, action))
            .header("User-Agent", "SHAWN IPTV PLAYER/1.1")
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use JSONArray()
            try {
                JSONArray(response.body?.string().orEmpty())
            } catch (_: Exception) {
                JSONArray()
            }
        }
    }

    private fun apiUrl(
        credentials: PlaylistCredentials,
        action: String?,
        extra: Pair<String, String>? = null
    ): String {
        val builder = (credentials.server.trimEnd('/') + "/player_api.php")
            .toHttpUrl().newBuilder()
            .addQueryParameter("username", credentials.username)
            .addQueryParameter("password", credentials.password)
        if (!action.isNullOrBlank()) builder.addQueryParameter("action", action)
        if (extra != null) builder.addQueryParameter(extra.first, extra.second)
        return builder.build().toString()
    }

    private fun pathPart(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun parseCategories(array: JSONArray): List<XtreamCategory> {
        val result = mutableListOf<XtreamCategory>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("category_id")
            val name = item.optString("category_name")
            if (id.isNotBlank() && name.isNotBlank()) result.add(XtreamCategory(id, name))
        }
        return result
    }

    private fun parseEntries(array: JSONArray, kind: MediaKind): List<XtreamEntry> {
        val result = mutableListOf<XtreamEntry>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = when (kind) {
                MediaKind.LIVE, MediaKind.MOVIE -> item.optString("stream_id")
                MediaKind.SERIES -> item.optString("series_id")
                MediaKind.EPISODE -> item.optString("id")
            }
            if (id.isBlank()) continue
            val name = item.optString("name").ifBlank { item.optString("title") }.ifBlank { "Item $id" }
            val icon = when (kind) {
                MediaKind.LIVE, MediaKind.MOVIE -> item.optString("stream_icon")
                MediaKind.SERIES -> item.optString("cover")
                MediaKind.EPISODE -> ""
            }
            result.add(
                XtreamEntry(
                    id = id, name = name, icon = icon,
                    categoryId = item.optString("category_id"),
                    extension = item.optString("container_extension").ifBlank {
                        if (kind == MediaKind.LIVE) "ts" else "mp4"
                    },
                    kind = kind
                )
            )
        }
        return result
    }
}
