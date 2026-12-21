package io.github.rayanekch.matoub.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Small persistent store: favorites, recents, playlists, queue and playback/view preferences. */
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

    // Site data attributes / keys mirrored on Android.
    var theme: String
        get() = sp.getString(KEY_THEME, "") ?: ""
        set(value) = sp.edit().putString(KEY_THEME, value).apply()

    var volume: Float
        get() = sp.getFloat(KEY_VOLUME, 1f).coerceIn(0f, 1f)
        set(value) = sp.edit().putFloat(KEY_VOLUME, value.coerceIn(0f, 1f)).apply()

    var muted: Boolean
        get() = sp.getBoolean(KEY_MUTED, false)
        set(value) = sp.edit().putBoolean(KEY_MUTED, value).apply()

    var albumSort: String
        get() = sp.getString(KEY_ALBUM_SORT, "year-asc") ?: "year-asc"
        set(value) = sp.edit().putString(KEY_ALBUM_SORT, value).apply()

    var songSort: String
        get() = sp.getString(KEY_SONG_SORT, "title-asc") ?: "title-asc"
        set(value) = sp.edit().putString(KEY_SONG_SORT, value).apply()

    var lyricAlign: String
        get() = sp.getString(KEY_LYRIC_ALIGN, "left") ?: "left"
        set(value) = sp.edit().putString(KEY_LYRIC_ALIGN, value).apply()

    var lyricOffsetSec: Float
        get() = sp.getFloat(KEY_LYRIC_OFFSET, 0f)
        set(value) = sp.edit().putFloat(KEY_LYRIC_OFFSET, value).apply()

    var autoScroll: Boolean
        get() = sp.getBoolean(KEY_AUTO_SCROLL, true)
        set(value) = sp.edit().putBoolean(KEY_AUTO_SCROLL, value).apply()

    var lyricsOnPlay: Boolean
        get() = sp.getBoolean(KEY_LYRICS_ON_PLAY, false)
        set(value) = sp.edit().putBoolean(KEY_LYRICS_ON_PLAY, value).apply()

    fun loadPlaylists(validSongIds: Set<Int>): List<Playlist> {
        val raw = sp.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val out = ArrayList<Playlist>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val name = o.optString("name", "").trim().take(60).ifBlank { "Ma playlist" }
                val ids = ArrayList<Int>()
                val items = o.optJSONArray("songIds") ?: JSONArray()
                for (j in 0 until items.length()) {
                    val songId = items.optInt(j, -1)
                    if (songId in validSongIds && songId !in ids) ids.add(songId)
                }
                out.add(
                    Playlist(
                        id = id,
                        name = name,
                        songIds = ids,
                        created = o.optLong("created", 0L),
                        updated = o.optLong("updated", 0L),
                    ),
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePlaylists(playlists: List<Playlist>) {
        val array = JSONArray()
        for (pl in playlists) {
            val o = JSONObject()
            o.put("id", pl.id)
            o.put("name", pl.name)
            o.put("created", pl.created)
            o.put("updated", pl.updated)
            val items = JSONArray()
            for (id in pl.songIds) items.put(id)
            o.put("songIds", items)
            array.put(o)
        }
        sp.edit().putString(KEY_PLAYLISTS, array.toString()).apply()
    }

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
        private const val KEY_THEME = "theme"
        private const val KEY_VOLUME = "vol"
        private const val KEY_MUTED = "muted"
        private const val KEY_ALBUM_SORT = "sort"
        private const val KEY_SONG_SORT = "songSort"
        private const val KEY_LYRIC_ALIGN = "lyricAlign"
        private const val KEY_LYRIC_OFFSET = "lyricOffsetSec"
        private const val KEY_AUTO_SCROLL = "autoScroll"
        private const val KEY_LYRICS_ON_PLAY = "lyricsOnPlay"
        private const val KEY_PLAYLISTS = "playlists"
    }
}
