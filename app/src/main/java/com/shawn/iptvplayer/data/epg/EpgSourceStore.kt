package com.shawn.iptvplayer.data.epg

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the XMLTV source URL encrypted with a device-bound Android Keystore key. */
object EpgSourceStore {
    private const val PREFS = "shawn_epg_secure_sources"
    private const val KEY_ALIAS = "shawn_iptv_epg_aes_v1"

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun save(context: Context, profileId: String, sourceUrl: String) {
        if (profileId.isBlank() || sourceUrl.isBlank()) return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(sourceUrl.toByteArray(Charsets.UTF_8))
        val stored = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "." +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(profileId, stored).apply()
    }

    fun load(context: Context, profileId: String): String {
        if (profileId.isBlank()) return ""
        val appContext = context.applicationContext
        val securePreferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = securePreferences.getString(profileId, null)
        if (stored == null) {
            // Migrate URLs saved by earlier builds in plaintext preferences, then erase them.
            val legacy = appContext.getSharedPreferences("shawn_epg_preferences", Context.MODE_PRIVATE)
            val legacyUrl = (legacy.getString("xmltv_url_$profileId", null)
                ?: legacy.getString("xmltv_url", null)).orEmpty()
            if (legacyUrl.isBlank()) return ""
            save(appContext, profileId, legacyUrl)
            legacy.edit().remove("xmltv_url_$profileId").remove("xmltv_url").apply()
            return legacyUrl
        }
        return try {
            val parts = stored.split(".", limit = 2)
            require(parts.size == 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun clear(context: Context, profileId: String) {
        if (profileId.isBlank()) return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(profileId).apply()
    }
}
