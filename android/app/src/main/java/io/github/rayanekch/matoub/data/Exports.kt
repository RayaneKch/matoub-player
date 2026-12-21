package io.github.rayanekch.matoub.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builders for every text/zip export the site offers (plain lyrics, LRC, M3U, JSON, album/all zips). */
object Exports {
    const val SITE_URL = "https://rayanekch.github.io/matoub-player/"
    const val ARTIST = "Matoub Lounès"

    private fun slugName(input: String): String {
        val folded = Library.songAlphaKey(input)
        val cleaned = buildString {
            var dash = false
            for (c in folded) {
                if (c in 'a'..'z' || c in '0'..'9') {
                    append(c)
                    dash = false
                } else if (!dash && isNotEmpty()) {
                    append('-')
                    dash = true
                }
            }
        }.trim('-')
        return cleaned.ifBlank { "matoub-lounes" }
    }

    fun siteUrl(song: Song): String {
        val path = song.path.trim().trimStart('/')
        return SITE_URL + path
    }

    fun albumUrl(album: Album): String =
        if (album.slug.isBlank()) SITE_URL else SITE_URL + album.slug.trim('/') + "/"

    fun plainLyrics(song: Song): String = song.lyrics.trim().replace("\r\n", "\n")

    fun lrc(song: Song, album: Album?): String {
        if (song.synced.isEmpty()) return ""
        val out = StringBuilder()
        out.append("[ar:").append(ARTIST).append("]\n")
        if (album != null) out.append("[al:").append(album.title).append("]\n")
        out.append("[ti:").append(song.title).append("]\n")
        if (song.lrcBy.isNotBlank()) out.append("[by:").append(song.lrcBy).append("]\n")
        for (line in song.synced) {
            val totalCentis = ((line.timeMs + 5) / 10).coerceAtLeast(0L)
            val minutes = totalCentis / 6000
            val seconds = totalCentis / 100
            val centis = totalCentis % 100
            out.append(String.format("[%02d:%02d.%02d]%s\n", minutes, seconds % 60, centis, line.text))
        }
        return out.toString()
    }

    fun lyricsTextFor(song: Song, album: Album?): String {
        val body = plainLyrics(song)
        if (body.isBlank()) return ""
        return buildString {
            append(song.title).append('\n')
            if (album != null) append(album.title).append(if (album.year > 0) " · ${album.year}" else "").append('\n')
            append('\n').append(body).append('\n')
        }
    }

    /** Files for an album: `{albumSlug}/{songSlug}.txt` and `.lrc` where available. */
    fun albumZipBytes(library: Library, album: Album): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            val albumSlug = album.slug.ifBlank { slugName(album.title) }
            val used = HashSet<String>()
            for (songId in album.songIds) {
                val song = library.songById[songId] ?: continue
                val base = albumSlug + "/" + uniqueBase(song, used)
                val txt = lyricsTextFor(song, album)
                if (txt.isNotBlank()) {
                    zip.putNextEntry(ZipEntry("$base.txt"))
                    zip.write(txt.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                val lrc = lrc(song, album)
                if (lrc.isNotBlank()) {
                    zip.putNextEntry(ZipEntry("$base.lrc"))
                    zip.write(lrc.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry("README.txt"))
            zip.write(
                buildString {
                    append("${album.title}${if (album.year > 0) " (${album.year})" else ""} — $ARTIST\n")
                    append("Paroles en texte simple (.txt) et synchronisées (.lrc)\n")
                    append("Source : ").append(SITE_URL).append('\n')
                }.toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
        }
        return buffer.toByteArray()
    }

    private fun uniqueBase(song: Song, used: MutableSet<String>): String {
        val base = song.slug.ifBlank { slugName(song.title) }
        if (used.add(base)) return base
        val alt = base + "-" + song.id
        used.add(alt)
        return alt
    }

    /** The whole discography as one archive: plain .txt and synced .lrc lyrics for every song that has them. */
    fun allLyricsZipBytes(library: Library): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            for (song in library.songs) {
                val album = library.albumById[song.albumId]
                val albumSlug = album?.slug?.ifBlank { slugName(album.title) } ?: "sans-album"
                val fileBase = albumSlug + "/" + (song.slug.ifBlank { slugName(song.title) + "-" + song.id })
                val txt = lyricsTextFor(song, album)
                if (txt.isNotBlank()) {
                    zip.putNextEntry(ZipEntry("$fileBase.txt"))
                    zip.write(txt.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                val lrc = lrc(song, album)
                if (lrc.isNotBlank()) {
                    zip.putNextEntry(ZipEntry("$fileBase.lrc"))
                    zip.write(lrc.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry("README.txt"))
            zip.write(
                buildString {
                    append("$ARTIST — paroles complètes\n")
                    append("${library.albums.size} albums · ${library.songs.size} chansons\n")
                    append("Chaque chanson : .txt (texte simple) et .lrc (synchronisé) quand disponible.\n")
                    append("Source : ").append(SITE_URL).append('\n')
                }.toByteArray(Charsets.UTF_8),
            )
            zip.closeEntry()
        }
        return buffer.toByteArray()
    }

    fun playlistM3U(library: Library, playlist: Playlist): String = buildString {
        append("#EXTM3U\n")
        append("#PLAYLIST:").append(playlist.name).append('\n')
        for (id in playlist.songIds) {
            val song = library.songById[id] ?: continue
            append("#EXTINF:").append(song.durationSec).append(',').append(ARTIST).append(" - ").append(song.title).append('\n')
            append(song.audio).append('\n')
        }
    }

    fun playlistJson(library: Library, playlist: Playlist): String {
        val root = JSONObject()
        root.put("name", playlist.name)
        root.put("site", SITE_URL)
        root.put("exported", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).format(java.util.Date()))
        val songs = JSONArray()
        for (id in playlist.songIds) {
            val song = library.songById[id] ?: continue
            val album = library.albumById[song.albumId]
            val o = JSONObject()
            o.put("title", song.title)
            o.put("album", album?.title ?: "")
            o.put("year", if (album != null && album.year > 0) album.year else JSONObject.NULL)
            o.put("duration", song.durationSec)
            o.put("url", siteUrl(song))
            if (song.audio.isNotBlank()) o.put("audio", song.audio) else o.put("audio", JSONObject.NULL)
            songs.put(o)
        }
        root.put("songs", songs)
        return root.toString(2) + "\n"
    }

    fun slugNameFor(name: String): String = slugName(name)

    /** Share link the site understands: `bibliotheque/?pl=<audio urls>&name=<name>`. */
    fun playlistShareUrl(library: Library, playlist: Playlist): String {
        val items = playlist.songIds
            .mapNotNull { library.songById[it]?.audio?.takeIf { a -> a.isNotBlank() } }
            .joinToString(",")
        return SITE_URL + "bibliotheque/?pl=" +
            java.net.URLEncoder.encode(items, "UTF-8") +
            "&name=" +
            java.net.URLEncoder.encode(playlist.name, "UTF-8")
    }

    /** Resolve song ids from a JSON playlist export (`{ "name", "songs": [{ "audio" | "url" | "title", "album" }] }` or bare array). */
    fun songIdsFromPlaylistJson(text: String, library: Library): List<Int> {
        return try {
            val trimmed = text.trim()
            val songs = if (trimmed.startsWith("[")) JSONArray(trimmed) else {
                val root = JSONObject(trimmed)
                root.optJSONArray("songs") ?: root.optJSONArray("items") ?: JSONArray()
            }
            val byAudio = library.songs.filter { it.audio.isNotBlank() }.associateBy { it.audio }
            val byUrl = library.songs.associateBy { siteUrl(it) }
            val byTitle = library.songs.groupBy { Library.normalize(it.title) }
            val out = ArrayList<Int>()
            for (i in 0 until songs.length()) {
                val o = songs.optJSONObject(i) ?: continue
                val audio = o.optString("audio", "").trim().takeIf { it.isNotBlank() && it != "null" }
                val url = o.optString("url", "").trim().takeIf { it.isNotBlank() }
                val title = o.optString("title", "").trim().takeIf { it.isNotBlank() }
                val album = o.optString("album", "").trim()
                val song = audio?.let { byAudio[it] }
                    ?: url?.let { byUrl[it] ?: byUrl[it.trimEnd('/') + "/"] }
                    ?: title?.let { t ->
                        byTitle[Library.normalize(t)]?.let { list ->
                            list.firstOrNull { album.isNotBlank() && library.albumById[it.albumId]?.title.equals(album, true) }
                                ?: list.firstOrNull()
                        }
                    }
                if (song != null && song.id !in out) out.add(song.id)
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun playlistNameFromJson(text: String): String? = try {
        JSONObject(text.trim()).optString("name", "").trim().takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

    fun playlistNameFromM3u(text: String): String? =
        Regex("^#PLAYLIST:(.+)$", RegexOption.MULTILINE).find(text)?.groupValues?.getOrNull(1)?.trim()?.take(60)?.takeIf { it.isNotEmpty() }

    /** Best display name for an imported playlist file: JSON name, M3U `#PLAYLIST:`, then filename. */
    fun importedPlaylistName(text: String, filename: String?): String {
        playlistNameFromJson(text)?.let { return it }
        playlistNameFromM3u(text)?.let { return it }
        val stem = filename
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
            ?.take(60)
            .orEmpty()
        return stem.ifBlank { "Playlist importée" }
    }

    /** Resolve song ids from either a JSON export or an M3U playlist. */
    fun songIdsFromImport(text: String, library: Library): List<Int> {
        val json = songIdsFromPlaylistJson(text, library)
        return if (json.isNotEmpty()) json else Library.songIdsFromM3U(text, library.songs)
    }
}
