package com.shawn.iptvplayer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Minimal Xtream Codes-compatible authentication check.
 * Credentials are not persisted by this prototype.
 */
object XtreamClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun connect(
        serverInput: String,
        username: String,
        password: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val base = serverInput.trim().trimEnd('/')
            require(base.startsWith("http://") || base.startsWith("https://")) {
                "Enter a valid server URL including http:// or https://."
            }

            val encodedUser = URLEncoder.encode(username, "UTF-8")
            val encodedPassword = URLEncoder.encode(password, "UTF-8")
            val request = Request.Builder()
                .url("$base/player_api.php?username=$encodedUser&password=$encodedPassword")
                .header("User-Agent", "SHAWN IPTV PLAYER/1.0")
                .build()

            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext "Server returned HTTP ${response.code}."
                }

                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val info = json.optJSONObject("user_info")
                    ?: return@withContext "The server did not return a valid Xtream account response."

                val auth = info.optInt("auth", 0)
                val accountStatus = info.optString("status", "")
                if (auth != 1 || accountStatus.equals("Disabled", ignoreCase = true)) {
                    "Login failed. Check the server URL, username and password."
                } else {
                    "Connected • Account status: ${accountStatus.ifBlank { "Active" }}"
                }
            }
        } catch (e: Exception) {
            "Connection failed: ${e.message ?: "Check your details and internet connection."}"
        }
    }
}
