package com.shawn.iptvplayer.playback

import android.content.Context

enum class PlayerEngine(val title: String, val description: String) {
    LIBVLC("VLC Engine", "Recommended · Broad format and streaming support"),
    MEDIA3("Media3 Engine", "Android native player · Compatibility alternative")
}

object PlayerEnginePreferences {
    private const val PREFS_NAME = "shawn_player_preferences"
    private const val KEY_ENGINE = "preferred_player_engine"

    fun load(context: Context): PlayerEngine {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENGINE, PlayerEngine.LIBVLC.name)

        return runCatching { PlayerEngine.valueOf(stored ?: PlayerEngine.LIBVLC.name) }
            .getOrDefault(PlayerEngine.LIBVLC)
    }

    fun save(context: Context, engine: PlayerEngine) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENGINE, engine.name)
            .apply()
    }
}
