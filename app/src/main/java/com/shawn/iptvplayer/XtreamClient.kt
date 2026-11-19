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

private data class ArrayActionResult(
    val items: JSONArray,
    val check: ApiCheck
)

object XtreamClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun loadPlaylist(credentials: PlaylistCredentials): LoadResult =
        withContext(Dispatchers.IO) {
            try {
                val authRequest = Request.Builder()
                    .url(apiUrl(credentials, null))
                    .header("User-Agent", "SHAWN IPTV PLAYER/1.1.1")
                    .build()

                val authJson = http.newCall(authRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext LoadResult(
                            false,
                            "Login endpoint returned HTTP ${response.code}. Check the server address or ask the provider whether API access is enabled."
                        )
                    }
                    try {
                        JSONObject(body)
                    } catch (_: Exception) {
                        return@withContext LoadResult(
                            false,
                            "Login endpoint responded, but its body was not valid JSON."
                        )
                    }
                }

                val userInfo = authJson.optJSONObject("user_info")
                    ?: return@withContext LoadResult(
                        false,
                        "Login endpoint did not return user_info. This server may not expose the Xtream Player API."
                    )

                val authText = userInfo.optString("auth", "")
                val isAuthorized = authText == "1" || authText.equals("true", true)
                val accountStatus = userInfo.optString("status", "")
                if (!isAuthorized || accountStatus.equals("Disabled", true) ||
                    accountStatus.equals("Expired", true) ||
                    accountStatus.equals("Banned", true)) {
                    return@withContext LoadResult(
                        false,
                        "The provider rejected the account or reports it as ${accountStatus.ifBlank { "not authorised" }}."
                    )
                }

                // Keep endpoint results separate. A provider can allow login but disable some catalogue actions.
                val actions = listOf(
                    "get_live_categories",
                    "get_live_streams",
                    "get_vod_categories",
                    "get_vod_streams",
                    "get_series_categories",
                    "get_series"
                )
                val results = actions.map { action -> getArray(credentials, action) }

                val liveCatsResult = results[0]
                val liveResult = results[1]
                val movieCatsResult = results[2]
                val movieResult = results[3]
                val seriesCatsResult = results[4]
                val seriesResult = results[5]

                val catalog = XtreamCatalog(
                    liveCategories = parseCategories(liveCatsResult.items),
                    live = parseEntries(liveResult.items, MediaKind.LIVE),
                    movieCategories = parseCategories(movieCatsResult.items),
                    movies = parseEntries(movieResult.items, MediaKind.MOVIE),
                    seriesCategories = parseCategories(seriesCatsResult.items),
                    series = parseEntries(seriesResult.items, MediaKind.SERIES),
                    checks = results.map { it.check }
                )
                val total = catalog.live.size + catalog.movies.size + catalog.series.size
                val failedActions = catalog.checks.filter {
                    it.status != "OK" && it.status != "EMPTY"
                }
                val message = when {
                    total > 0 ->
                        "Loaded ${catalog.live.size} live channels • ${catalog.movies.size} movies • ${catalog.series.size} series."
                    failedActions.isNotEmpty() ->
                        "Login accepted, but catalogue requests failed: " +
                            failedActions.joinToString { "${it.action} (${it.status})" } +
                            ". See API BACKEND CHECK below."
                    else ->
                        "Login accepted. All catalogue endpoints responded, but this account returned zero items."
                }

                // Authentication is valid even when the provider has empty or unavailable catalogue actions.
                LoadResult(true, message, catalog)
            } catch (e: Exception) {
                LoadResult(
                    false,
                    "Connection test failed: ${e.message ?: "Check the server address and internet connection."}"
                )
            }
        }

    suspend fun loadSeriesEpisodes(credentials: PlaylistCredentials, seriesId: String): List<XtreamEntry> =
        withContext(Dispatchers.IO) {
            try {
                val url = apiUrl(credentials, "get_series_info", "series_id" to seriesId)
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "SHAWN IPTV PLAYER/1.1.1")
                    .build()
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
                                    id = id,
                                    name = title,
                                    icon = info?.optString("movie_image").orEmpty(),
                                    categoryId = "",
                                    extension = item.optString("container_extension").ifBlank { "mp4" },
                                    kind = MediaKind.EPISODE,
                                    season = seasonKey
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
            MediaKind.MOVIE -> "$root/movie/$user/$pass/$id.${safeExtension(entry.extension, "mp4")}"
            MediaKind.EPISODE -> "$root/series/$user/$pass/$id.${safeExtension(entry.extension, "mp4")}"
            MediaKind.SERIES -> root
        }
    }

    private fun safeExtension(value: String, fallback: String): String {
        val cleaned = value.trim().lowercase().removePrefix(".")
        return if (cleaned.matches(Regex("[a-z0-9]{2,6}"))) cleaned else fallback
    }

    private fun getArray(credentials: PlaylistCredentials, action: String): ArrayActionResult {
        val request = Request.Builder()
            .url(apiUrl(credentials, action))
            .header("User-Agent", "SHAWN IPTV PLAYER/1.1.1")
            .build()

        return try {
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use ArrayActionResult(
                        JSONArray(),
                        ApiCheck(action, "HTTP ${response.code}", 0, "Server rejected this action")
                    )
                }

                val array = try {
                    JSONArray(body)
                } catch (_: Exception) {
                    try {
                        val root = JSONObject(body)
                        val wrapped = root.optJSONArray("data")
                            ?: root.optJSONArray("items")
                            ?: root.optJSONArray("results")
                        if (wrapped != null) wrapped else {
                            val message = root.optString("error")
                                .ifBlank { root.optString("message") }
                                .ifBlank { "Expected a JSON array, received an object" }
                            return@use ArrayActionResult(
                                JSONArray(),
                                ApiCheck(action, "API ERROR", 0, safeMessage(message))
                            )
                        }
                    } catch (_: Exception) {
                        return@use ArrayActionResult(
                            JSONArray(),
                            ApiCheck(action, "BAD JSON", 0, "Response was not a JSON array")
                        )
                    }
                }

                val count = array.length()
                ArrayActionResult(
                    array,
                    ApiCheck(
                        action,
                        if (count == 0) "EMPTY" else "OK",
                        count,
                        if (count == 0) "Request succeeded; provider returned zero items" else "Items received successfully"
                    )
                )
            }
        } catch (e: Exception) {
            ArrayActionResult(
                JSONArray(),
                ApiCheck(action, "NETWORK ERROR", 0, safeMessage(e.message ?: "Could not reach the endpoint"))
            )
        }
    }

    private fun safeMessage(value: String): String =
        value.replace(Regex("(?i)(username|password)=([^&\\s]+)"), "$1=[hidden]")
            .replace(Regex("https?://[^\\s]+"), "provider endpoint")
            .take(110)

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
            val name = item.optString("name")
                .ifBlank { item.optString("title") }
                .ifBlank { "Item $id" }
            val icon = when (kind) {
                MediaKind.LIVE, MediaKind.MOVIE -> item.optString("stream_icon")
                MediaKind.SERIES -> item.optString("cover")
                MediaKind.EPISODE -> ""
            }
            result.add(
                XtreamEntry(
                    id = id,
                    name = name,
                    icon = icon,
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
