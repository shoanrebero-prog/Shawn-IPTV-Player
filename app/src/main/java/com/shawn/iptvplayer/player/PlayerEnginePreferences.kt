package com.shawn.iptvplayer.player

import android.content.Context

enum class PlayerEngine {
    VLC,
    MEDIA3
}

class PlayerEnginePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "shawn_player_preferences",
        Context.MODE_PRIVATE
    )

    fun preferredEngine(): PlayerEngine =
        runCatching {
            PlayerEngine.valueOf(preferences.getString(KEY_ENGINE, PlayerEngine.VLC.name) ?: PlayerEngine.VLC.name)
        }.getOrDefault(PlayerEngine.VLC)

    fun setPreferredEngine(engine: PlayerEngine) {
        preferences.edit().putString(KEY_ENGINE, engine.name).apply()
    }

    companion object {
        private const val KEY_ENGINE = "preferred_engine"
    }
}
