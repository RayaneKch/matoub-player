package io.github.rayanekch.matoub.data

import android.content.Context
import android.content.SharedPreferences

/** Small persistent store: favorites, recents, last queue/position and playback preferences. */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("matoub_player", Context.MODE_PRIVATE)

    fun favoriteUrls(): Set<String> = sp.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    fun saveFavoriteUrls(urls: Set<String>) = sp.edit().putStringSet(KEY_FAVORITES, urls).apply()

    fun recentUrls(): List<String> = decodeList(sp.getString(KEY_RECENTS, "") ?: "")
    fun saveRecentUrls(urls: List<String>) = sp.edit().putString(KEY_RECENTS, encodeList(urls)).apply()

    var shuffle: Boolean
        get() = sp.getBoolean(KEY_SHUFFLE, false)
        set(value) = sp.edit().putBoolean(KEY_SHUFFLE, value).apply()

    var repeatMode: Int
        get() = sp.getInt(KEY_REPEAT, 0)
        set(value) = sp.edit().putInt(KEY_REPEAT, value).apply()

    var syncedLyrics: Boolean
        get() = sp.getBoolean(KEY_SYNCED, true)
        set(value) = sp.edit().putBoolean(KEY_SYNCED, value).apply()

    var lyricsScale: Float
        get() = sp.getFloat(KEY_LYRICS_SCALE, 1f)
        set(value) = sp.edit().putFloat(KEY_LYRICS_SCALE, value).apply()

    fun saveQueue(base: List<Int>, order: List<Int>, shuffle: Boolean) {
        sp.edit()
            .putString(KEY_BASE_QUEUE, base.joinToString(","))
            .putString(KEY_PLAY_ORDER, order.joinToString(","))
            .putBoolean(KEY_SHUFFLE, shuffle)
            .apply()
    }

    fun savedBaseQueue(): List<Int> = decodeIds(sp.getString(KEY_BASE_QUEUE, "") ?: "").first
    fun savedPlayOrder(): List<Int> = decodeIds(sp.getString(KEY_PLAY_ORDER, "") ?: "").first

    fun saveProgress(songId: Int, positionMs: Long) {
        sp.edit()
            .putInt(KEY_LAST_SONG, songId)
            .putLong(KEY_LAST_POSITION, positionMs)
            .apply()
    }

    val lastSongId: Int get() = sp.getInt(KEY_LAST_SONG, -1)
    val lastPositionMs: Long get() = sp.getLong(KEY_LAST_POSITION, 0L)

    private fun encodeList(items: List<String>): String = items.joinToString("\n") { it.replace("\n", " ") }

    private fun decodeList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else raw.split("\n").filter { it.isNotBlank() }

    private fun decodeIds(raw: String): Pair<List<Int>, Boolean> {
        if (raw.isBlank()) return emptyList<Int>() to false
        val ids = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        return ids to (ids.size == raw.split(",").size)
    }

    companion object {
        private const val KEY_FAVORITES = "favorite_urls"
        private const val KEY_RECENTS = "recent_urls"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_REPEAT = "repeat_mode"
        private const val KEY_SYNCED = "lyrics_synced"
        private const val KEY_LYRICS_SCALE = "lyrics_scale"
        private const val KEY_BASE_QUEUE = "queue_base"
        private const val KEY_PLAY_ORDER = "queue_order"
        private const val KEY_LAST_SONG = "last_song"
        private const val KEY_LAST_POSITION = "last_position"
    }
}
