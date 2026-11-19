package com.shawn.iptvplayer.data.remote

import android.util.JsonReader
import android.util.JsonToken
import com.shawn.iptvplayer.PlaylistCredentials
import com.shawn.iptvplayer.data.local.CatalogCategoryEntity
import com.shawn.iptvplayer.data.local.CatalogDao
import com.shawn.iptvplayer.data.local.CatalogItemEntity
import com.shawn.iptvplayer.data.local.CatalogSectionStateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.dnsoverhttps.DnsOverHttps
import okhttp3.Dns
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class CatalogKind(val apiName: String, val categoryAction: String, val streamAction: String) {
    LIVE("LIVE", "get_live_categories", "get_live_streams"),
    MOVIE("MOVIE", "get_vod_categories", "get_vod_streams"),
    SERIES("SERIES", "get_series_categories", "get_series")
}

data class AuthenticationResult(val success: Boolean, val message: String)
data class SectionRefreshResult(
    val kind: CatalogKind,
    val success: Boolean,
    val itemCount: Long = 0,
    val categoryCount: Int = 0,
    val message: String = ""
)

data class EpgProgramme(
    val title: String,
    val description: String,
    val startTimestamp: Long,
    val stopTimestamp: Long
)

class XtreamRemoteDataSource {
    private val dohBootstrapClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    private val cloudflareDns = DnsOverHttps.Builder()
        .client(dohBootstrapClient)
        .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("1.1.1.1"),
            InetAddress.getByName("1.0.0.1")
        )
        .build()

    private val googleDns = DnsOverHttps.Builder()
        .client(dohBootstrapClient)
        .url("https://dns.google/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("8.8.4.4")
        )
        .build()

    private val fallbackDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            try {
                return Dns.SYSTEM.lookup(hostname)
            } catch (systemError: UnknownHostException) {
                var lastError: UnknownHostException = systemError
                for (resolver in listOf(cloudflareDns, googleDns)) {
                    try {
                        val addresses = resolver.lookup(hostname)
                        if (addresses.isNotEmpty()) return addresses
                    } catch (fallbackError: Exception) {
                        if (fallbackError is UnknownHostException) lastError = fallbackError
                    }
                }
                throw lastError
            }
        }
    }

    private val http = OkHttpClient.Builder()
        .dns(fallbackDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(3, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()

    fun profileId(credentials: PlaylistCredentials): String {
        // Some Xtream panels use case-sensitive usernames; preserve the exact entered account name.
        val raw = "${credentials.server.trimEnd('/').lowercase()}|${credentials.username.trim()}"
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    suspend fun authenticate(credentials: PlaylistCredentials): AuthenticationResult =
        withContext(Dispatchers.IO) {
            try {
                val json = executeWithRetry("account authentication") {
                    val request = Request.Builder()
                        .url(apiUrl(credentials, null))
                        .header("User-Agent", "SHAWN IPTV PLAYER/1.2")
                        .build()
                    http.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        checkHttp(response, body)
                        try {
                            JSONObject(body)
                        } catch (_: Exception) {
                            throw NonRetryableApiException("Login endpoint did not return valid JSON.")
                        }
                    }
                }
                val userInfo = json.optJSONObject("user_info")
                    ?: return@withContext AuthenticationResult(
                        false,
                        "The server did not return Xtream user_info. Check that the Player API is enabled."
                    )
                val auth = userInfo.optString("auth", "")
                val status = userInfo.optString("status", "")
                val authorized = auth == "1" || auth.equals("true", true)
                val blocked = status.equals("Disabled", true) ||
                    status.equals("Expired", true) || status.equals("Banned", true)
                if (!authorized || blocked) {
                    AuthenticationResult(false, "The provider rejected this account or reports it as ${status.ifBlank { "not authorised" }}.")
                } else {
                    AuthenticationResult(true, "Account authenticated. Loading catalogue sections…")
                }
            } catch (error: Exception) {
                AuthenticationResult(false, safeError(error))
            }
        }


    suspend fun getShortEpg(
        credentials: PlaylistCredentials,
        streamId: String,
        limit: Int = 2
    ): List<EpgProgramme> = withContext(Dispatchers.IO) {
        executeWithRetry("short EPG") {
            val url = apiUrl(credentials, "get_short_epg").toHttpUrl().newBuilder()
                .addQueryParameter("stream_id", streamId)
                .addQueryParameter("limit", limit.coerceIn(1, 10).toString())
                .build()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SHAWN IPTV PLAYER/1.4")
                .build()
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                checkHttp(response, body)
                val root = runCatching { JSONObject(body) }.getOrElse {
                    throw NonRetryableApiException("Provider returned an invalid EPG response.")
                }
                val array = root.optJSONArray("epg_listings")
                    ?: root.optJSONArray("data")
                    ?: JSONArray()
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        val start = item.optString("start_timestamp").toLongOrNull()
                            ?: item.optString("start_time").toLongOrNull()
                            ?: 0L
                        val stop = item.optString("stop_timestamp").toLongOrNull()
                            ?: item.optString("end_timestamp").toLongOrNull()
                            ?: 0L
                        if (start <= 0L || stop <= start) continue
                        add(
                            EpgProgramme(
                                title = decodeEpgText(item.optString("title")).ifBlank { "Programme" },
                                description = decodeEpgText(item.optString("description")),
                                startTimestamp = start,
                                stopTimestamp = stop
                            )
                        )
                    }
                }.sortedBy { it.startTimestamp }.take(limit.coerceIn(1, 10))
            }
        }
    }

    private fun decodeEpgText(value: String): String {
        if (value.isBlank()) return ""
        val decoded = runCatching {
            String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull() ?: return value
        return if (decoded.isNotBlank() &&
            decoded.any { it.isLetterOrDigit() } &&
            decoded.none { it == '\\u0000' || it == '\\uFFFD' }
        ) decoded else value
    }

    suspend fun refreshSection(
        credentials: PlaylistCredentials,
        profileId: String,
        kind: CatalogKind,
        dao: CatalogDao,
        onProgress: (Long) -> Unit = {}
    ): SectionRefreshResult = withContext(Dispatchers.IO) {
        val snapshotId = UUID.randomUUID().toString()
        try {
            val categories = fetchCategories(credentials, profileId, kind, snapshotId)
            dao.insertCategories(categories)
            val categoryNames = categories.associate { it.categoryId to it.name }

            val received = streamItemsIntoDatabase(
                credentials = credentials,
                profileId = profileId,
                snapshotId = snapshotId,
                kind = kind,
                categoryNames = categoryNames,
                dao = dao,
                onProgress = onProgress
            )

            // Preserve user choices and playback progress when a provider refresh replaces the snapshot.
            dao.copyPersonalStateToSnapshot(profileId, kind.apiName, snapshotId)
            dao.setSectionState(
                com.shawn.iptvplayer.data.local.CatalogSectionStateEntity(
                    profileId = profileId,
                    kind = kind.apiName,
                    snapshotId = snapshotId,
                    itemCount = received,
                    categoryCount = categories.size,
                    lastSyncedAt = System.currentTimeMillis(),
                    status = if (received == 0L) "EMPTY" else "READY",
                    errorMessage = ""
                )
            )
            // Only remove the previous snapshot after the replacement is fully downloaded and committed.
            dao.deleteOldItemSnapshots(profileId, kind.apiName, snapshotId)
            dao.deleteOldCategorySnapshots(profileId, kind.apiName, snapshotId)
            SectionRefreshResult(
                kind = kind,
                success = true,
                itemCount = received,
                categoryCount = categories.size,
                message = if (received == 0L) "Provider returned no items for this section." else "Loaded $received items."
            )
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            // Delete only the partial candidate. The previously active snapshot remains queryable.
            dao.deleteItemSnapshot(profileId, kind.apiName, snapshotId)
            dao.deleteCategorySnapshot(profileId, kind.apiName, snapshotId)
            val message = safeError(error)
            val updated = dao.markSectionError(
                profileId = profileId,
                kind = kind.apiName,
                errorMessage = message,
                failedAt = System.currentTimeMillis()
            )
            if (updated == 0) {
                dao.setSectionState(
                    CatalogSectionStateEntity(
                        profileId = profileId,
                        kind = kind.apiName,
                        snapshotId = "",
                        itemCount = 0,
                        categoryCount = 0,
                        lastSyncedAt = System.currentTimeMillis(),
                        status = "ERROR",
                        errorMessage = message
                    )
                )
            }
            SectionRefreshResult(
                kind = kind,
                success = false,
                message = message
            )
        }
    }

    private suspend fun fetchCategories(
        credentials: PlaylistCredentials,
        profileId: String,
        kind: CatalogKind,
        snapshotId: String
    ): List<CatalogCategoryEntity> = executeWithRetry(kind.categoryAction) {
        val request = Request.Builder()
            .url(apiUrl(credentials, kind.categoryAction))
            .header("User-Agent", "SHAWN IPTV PLAYER/1.2")
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            checkHttp(response, body)
            val array = try {
                JSONArray(body)
            } catch (_: Exception) {
                val detail = try {
                    val error = JSONObject(body)
                    error.optString("error").ifBlank { error.optString("message") }
                } catch (_: Exception) {
                    "Expected a category array from the provider."
                }
                throw NonRetryableApiException(safeText(detail))
            }

            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val categoryId = item.optString("category_id")
                    val name = item.optString("category_name")
                    if (categoryId.isBlank() || name.isBlank()) continue
                    add(
                        CatalogCategoryEntity(
                            profileId = profileId,
                            kind = kind.apiName,
                            snapshotId = snapshotId,
                            categoryId = categoryId,
                            name = name,
                            parentId = item.optString("parent_id")
                        )
                    )
                }
            }
        }
    }

    private suspend fun streamItemsIntoDatabase(
        credentials: PlaylistCredentials,
        profileId: String,
        snapshotId: String,
        kind: CatalogKind,
        categoryNames: Map<String, String>,
        dao: CatalogDao,
        onProgress: (Long) -> Unit
    ): Long = executeWithRetry(kind.streamAction) {
        // A retry replays the response from the beginning; discard this failed attempt's partial batch.
        dao.deleteItemSnapshot(profileId, kind.apiName, snapshotId)
        val request = Request.Builder()
            .url(apiUrl(credentials, kind.streamAction))
            .header("User-Agent", "SHAWN IPTV PLAYER/1.2")
            .build()

        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                checkHttp(response, body)
            }
            val input = response.body?.charStream()
                ?: throw NonRetryableApiException("Provider returned an empty response body.")
            val reader = JsonReader(input.buffered())
            reader.isLenient = true
            try {
                if (reader.peek() != JsonToken.BEGIN_ARRAY) {
                    val detail = readApiError(reader)
                    throw NonRetryableApiException(detail)
                }

                reader.beginArray()
                val batch = ArrayList<CatalogItemEntity>(BATCH_SIZE)
                var sourceOrder = 0L
                var inserted = 0L
                while (reader.hasNext()) {
                    val values = readObject(reader)
                    sourceOrder++
                    val itemId = when (kind) {
                        CatalogKind.LIVE, CatalogKind.MOVIE -> values["stream_id"].orEmpty()
                        CatalogKind.SERIES -> values["series_id"].orEmpty()
                    }
                    if (itemId.isBlank()) continue

                    val name = values["name"].orEmpty()
                        .ifBlank { values["title"].orEmpty() }
                        .ifBlank { "Item $itemId" }
                    val categoryId = values["category_id"].orEmpty()
                    val added = values["added"]?.toLongOrNull() ?: 0L
                    val rating = values["rating"]?.toDoubleOrNull() ?: 0.0
                    val year = values["year"]?.toIntOrNull()
                        ?: values["releaseDate"]?.take(4)?.toIntOrNull()
                        ?: 0
                    val upperName = name.uppercase()
                    val hd = upperName.contains("4K") ||
                        upperName.contains("UHD") ||
                        Regex("\\b(FHD|HD|1080P|720P)\\b").containsMatchIn(upperName)

                    batch += CatalogItemEntity(
                        profileId = profileId,
                        kind = kind.apiName,
                        snapshotId = snapshotId,
                        itemId = itemId,
                        name = name,
                        categoryId = categoryId,
                        categoryName = categoryNames[categoryId].orEmpty(),
                        iconUrl = values["stream_icon"].orEmpty().ifBlank { values["cover"].orEmpty() },
                        extension = values["container_extension"].orEmpty()
                            .ifBlank { if (kind == CatalogKind.LIVE) "ts" else "mp4" },
                        addedTimestamp = added,
                        rating = rating,
                        year = year,
                        language = values["language"].orEmpty(),
                        country = values["country"].orEmpty(),
                        isHd = hd,
                        sourceOrder = sourceOrder
                    )

                    if (batch.size >= BATCH_SIZE) {
                        dao.insertItems(batch.toList())
                        inserted += batch.size
                        batch.clear()
                        onProgress(inserted)
                    }
                }
                reader.endArray()
                if (batch.isNotEmpty()) {
                    dao.insertItems(batch.toList())
                    inserted += batch.size
                    onProgress(inserted)
                }
                inserted
            } finally {
                reader.close()
            }
        }
    }

    private fun readObject(reader: JsonReader): Map<String, String> {
        val values = HashMap<String, String>(24)
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            val token = reader.peek()
            when (token) {
                JsonToken.STRING, JsonToken.NUMBER -> values[key] = reader.nextString()
                JsonToken.BOOLEAN -> values[key] = reader.nextBoolean().toString()
                JsonToken.NULL -> {
                    reader.nextNull()
                    values[key] = ""
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return values
    }

    private fun readApiError(reader: JsonReader): String {
        return try {
            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                val fields = readObject(reader)
                safeText(fields["error"].orEmpty()
                    .ifBlank { fields["message"].orEmpty() }
                    .ifBlank { "Provider did not return a JSON array for this section." })
            } else {
                "Provider did not return a JSON array for this section."
            }
        } catch (_: Exception) {
            "Provider did not return a valid JSON array for this section."
        }
    }

    private fun checkHttp(response: Response, body: String) {
        if (response.isSuccessful) return
        val detail = if (response.code == 401 || response.code == 403) {
            "Provider denied access to this API action (HTTP ${response.code})."
        } else {
            "Provider returned HTTP ${response.code} for this API action."
        }
        if (response.code == 429 || response.code >= 500) {
            throw RetryableHttpException(detail, response.code)
        }
        throw NonRetryableApiException(detail)
    }

    private suspend fun <T> executeWithRetry(
        operation: String,
        maxAttempts: Int = 4,
        block: suspend () -> T
    ): T {
        var lastError: Exception? = null
        for (attempt in 1..maxAttempts) {
            try {
                return block()
            } catch (error: Exception) {
                lastError = error
                val retryable = error is IOException &&
                    (error !is NonRetryableApiException)
                val retryableHttp = error is RetryableHttpException
                if ((!retryable && !retryableHttp) || attempt == maxAttempts) throw error
                delay(600L * (1L shl (attempt - 1)))
            }
        }
        throw lastError ?: IOException("$operation failed.")
    }

    private fun apiUrl(
        credentials: PlaylistCredentials,
        action: String?
    ): String {
        val builder = (credentials.server.trimEnd('/') + "/player_api.php")
            .toHttpUrl().newBuilder()
            .addQueryParameter("username", credentials.username)
            .addQueryParameter("password", credentials.password)
        if (!action.isNullOrBlank()) builder.addQueryParameter("action", action)
        return builder.build().toString()
    }

    private fun safeError(error: Throwable): String {
        val raw = when (error) {
            is UnknownHostException -> "Unable to resolve provider host. Check the hostname, DNS or network connection."
            is SocketTimeoutException -> "The provider took too long to respond. Try again."
            is ConnectException -> "Could not connect to the provider. Check the server and network."
            else -> error.message ?: "Unexpected provider error."
        }
        return safeText(raw).take(180)
    }

    private fun safeText(value: String): String =
        value.replace(Regex("(?i)(username|password)=([^&\\s]+)")) { match ->
            "${match.groupValues[1]}=[hidden]"
        }.replace(Regex("https?://[^\\s]+"), "provider endpoint")

    private open class NonRetryableApiException(message: String) : IOException(message)
    private class RetryableHttpException(message: String, val code: Int) : IOException(message)

    companion object {
        private const val BATCH_SIZE = 400
    }
}
