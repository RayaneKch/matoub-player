package io.github.rayanekch.matoub.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

data class LyricLine(val timeMs: Long, val text: String)

data class Song(
    val id: Int,
    val title: String,
    val albumId: Int,
    val volume: String,
    val audio: String,
    val durationSec: Int,
    val lyrics: String,
    val synced: List<LyricLine>,
    val instrumental: Boolean,
) {
    val lyricLines: List<String> get() = lyrics.lines().map { it.trim() }.filter { it.isNotEmpty() }
}

data class Album(
    val id: Int,
    val title: String,
    val year: Int,
    val cover: String,
    val archive: String,
    val songIds: List<Int>,
)

data class SearchHit(val songId: Int, val lineIndex: Int, val score: Int)

class Library(val albums: List<Album>, val songs: List<Song>) {
    val albumById: Map<Int, Album> = albums.associateBy { it.id }
    val songById: Map<Int, Song> = songs.associateBy { it.id }
    val allSongIds: List<Int> = songs.map { it.id }

    private data class IndexedSong(
        val song: Song,
        val title: String,
        val album: String,
        val albumYear: Int,
        val lines: List<String>,
        val all: String,
    )

    private val index: List<IndexedSong> = songs.map { song ->
        val album = albumById[song.albumId]
        val lines = song.lyricLines.map(::normalize)
        IndexedSong(
            song = song,
            title = normalize(song.title),
            album = normalize(album?.title ?: ""),
            albumYear = album?.year ?: 0,
            lines = lines,
            all = (listOf(normalize(song.title), normalize(album?.title ?: "")) + lines).joinToString("\n"),
        )
    }

    fun albumDurationSec(album: Album): Int = album.songIds.sumOf { songById[it]?.durationSec ?: 0 }

    /** Songs whose title, album or lyrics contain every search term (best matches first). */
    fun search(query: String): List<SearchHit> {
        val terms = query.trim().split(Regex("\\s+")).map(::normalize).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        val hits = ArrayList<SearchHit>()
        for (entry in index) {
            if (!terms.all { entry.all.contains(it) }) continue
            var score = 0
            for (term in terms) {
                if (entry.title.contains(term)) score += 10
                if (entry.album.contains(term)) score += 2
            }
            if (terms.all { entry.title.contains(it) }) score += 50
            var bestLine = -1
            var bestCount = 0
            entry.lines.forEachIndexed { i, line ->
                val c = terms.count { line.contains(it) }
                if (c > bestCount) {
                    bestCount = c
                    bestLine = i
                }
            }
            score += bestCount * 3
            hits += SearchHit(entry.song.id, bestLine, score)
        }
        hits.sortWith(
            compareByDescending<SearchHit> { it.score }
                .thenByDescending { songById[it.songId]?.let { s -> albumById[s.albumId]?.year } ?: 0 }
                .thenBy { songById[it.songId]?.title ?: "" },
        )
        return hits
    }

    /** Albums matching every search term in their title or year. */
    fun searchAlbums(query: String): List<Album> {
        val terms = query.trim().split(Regex("\\s+")).map(::normalize).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        return albums.filter { album ->
            val haystack = normalize(album.title) + " " + album.year
            terms.all { haystack.contains(it) }
        }.sortedWith(compareByDescending<Album> { it.year }.thenBy { it.title })
    }

    companion object {
        private val special = mapOf(
            'ɣ' to "gh", 'ɛ' to "3", 'ε' to "3", 'œ' to "oe", 'æ' to "ae",
        )
        private val combining = Regex("\\p{M}+")

        fun normalize(input: String): String {
            val src = Normalizer.normalize(input, Normalizer.Form.NFC)
            val out = StringBuilder(src.length + 8)
            for (ch in src) {
                val lower = ch.lowercaseChar()
                val mapped = special[lower]
                if (mapped != null) {
                    out.append(mapped)
                    continue
                }
                val decomposed = Normalizer.normalize(lower.toString(), Normalizer.Form.NFD)
                val stripped = combining.replace(decomposed, "")
                for (c in stripped) {
                    when {
                        c in 'a'..'z' || c in '0'..'9' -> out.append(c)
                        else -> out.append(' ')
                    }
                }
            }
            return out.toString()
        }

        fun fromAssets(context: Context): Library {
            val raw = context.assets.open("library.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(raw)
            val songs = ArrayList<Song>()
            val songsJson = root.getJSONArray("songs")
            for (i in 0 until songsJson.length()) {
                val o = songsJson.getJSONObject(i)
                val syncedJson = o.optJSONArray("synced") ?: JSONArray()
                val synced = ArrayList<LyricLine>(syncedJson.length())
                for (j in 0 until syncedJson.length()) {
                    val pair = syncedJson.getJSONArray(j)
                    synced += LyricLine((pair.getDouble(0) * 1000.0).toLong(), pair.getString(1))
                }
                songs += Song(
                    id = o.getInt("id"),
                    title = o.getString("title"),
                    albumId = o.getInt("albumId"),
                    volume = o.optString("volume", ""),
                    audio = o.optString("audio", ""),
                    durationSec = o.optInt("durationSec", 0),
                    lyrics = o.optString("lyrics", ""),
                    synced = synced,
                    instrumental = o.optBoolean("instrumental", false),
                )
            }
            val albums = ArrayList<Album>()
            val albumsJson = root.getJSONArray("albums")
            for (i in 0 until albumsJson.length()) {
                val o = albumsJson.getJSONObject(i)
                val idsJson = o.getJSONArray("songIds")
                val ids = ArrayList<Int>(idsJson.length())
                for (j in 0 until idsJson.length()) ids += idsJson.getInt(j)
                albums += Album(
                    id = o.getInt("id"),
                    title = o.getString("title"),
                    year = o.optInt("year", 0),
                    cover = o.optString("cover", ""),
                    archive = o.optString("archive", ""),
                    songIds = ids,
                )
            }
            return Library(albums, songs)
        }
    }
}
