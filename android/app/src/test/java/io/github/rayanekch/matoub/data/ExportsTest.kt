package io.github.rayanekch.matoub.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ExportsTest {
    private val album1 = Album(
        id = 1,
        title = "Lweḥch",
        year = 1990,
        cover = "",
        archive = "",
        songIds = listOf(1, 2),
        slug = "lwech",
    )
    private val album2 = Album(
        id = 2,
        title = "Identité",
        year = 0,
        cover = "",
        archive = "",
        songIds = listOf(3),
        slug = "",
    )
    private val song1 = Song(
        id = 1,
        title = "Lɣanja",
        albumId = 1,
        volume = "1",
        audio = "https://archive.org/download/a/1.mp3",
        durationSec = 200,
        lyrics = "Awal\r\nAzul fell-ak\r\n",
        synced = listOf(LyricLine(0, "Azul"), LyricLine(1496, "fell-ak")),
        instrumental = false,
        slug = "lghanja",
        path = "/lwech/lghanja/",
        lrcBy = "Test",
    )
    private val song2 = Song(
        id = 2,
        title = "Aɛrab",
        albumId = 1,
        volume = "1",
        audio = "https://archive.org/download/a/2.mp3",
        durationSec = 180,
        lyrics = "",
        synced = emptyList(),
        instrumental = true,
        slug = "",
        path = "lwech/a3rab/",
    )
    private val song3 = Song(
        id = 3,
        title = "Été 1998",
        albumId = 2,
        volume = "2",
        audio = "https://archive.org/download/b/3.mp3",
        durationSec = 150,
        lyrics = "line",
        synced = emptyList(),
        instrumental = false,
        slug = "ete-1998",
        path = "identite/ete-1998/",
    )
    private val library = Library(listOf(album1, album2), listOf(song1, song2, song3))

    @Test
    fun slugNamesAreAsciiAndStable() {
        assertEquals("lganja", Exports.slugNameFor("Lɣanja"))
        assertEquals("aerab", Exports.slugNameFor("Aɛrab"))
        assertEquals("ete-1998", Exports.slugNameFor("Été 1998!"))
        assertEquals("lounes-matoub", Exports.slugNameFor("Lounès Matoub"))
        assertEquals("matoub-lounes", Exports.slugNameFor("!!!"))
    }

    @Test
    fun urlsPointToTheSitePaths() {
        assertEquals("https://rayanekch.github.io/matoub-player/lwech/lghanja/", Exports.siteUrl(song1))
        assertEquals("https://rayanekch.github.io/matoub-player/lwech/", Exports.albumUrl(album1))
        // Albums without a slug link to the site root.
        assertEquals("https://rayanekch.github.io/matoub-player/", Exports.albumUrl(album2))
    }

    @Test
    fun lrcFormatsMetadataAndRoundedTimestamps() {
        val expected = """
            [ar:Matoub Lounès]
            [al:Lweḥch]
            [ti:Lɣanja]
            [by:Test]
            [00:00.00]Azul
            [00:01.50]fell-ak
        """.trimIndent() + "\n"
        assertEquals(expected, Exports.lrc(song1, album1))
        assertEquals("", Exports.lrc(song2, album1))
    }

    @Test
    fun plainTextExportNormalizesLineEndings() {
        assertEquals("Awal\nAzul fell-ak", Exports.plainLyrics(song1))
        assertEquals(
            "Lɣanja\nLweḥch · 1990\n\nAwal\nAzul fell-ak\n",
            Exports.lyricsTextFor(song1, album1),
        )
        assertEquals("", Exports.lyricsTextFor(song2, album1))
    }

    @Test
    fun m3uExportContainsExtinfAndAudioUrls() {
        val playlist = Playlist("p1", "Mes favoris", listOf(1, 2, 999))
        val m3u = Exports.playlistM3U(library, playlist)
        assertEquals(
            """
                #EXTM3U
                #PLAYLIST:Mes favoris
                #EXTINF:200,Matoub Lounès - Lɣanja
                https://archive.org/download/a/1.mp3
                #EXTINF:180,Matoub Lounès - Aɛrab
                https://archive.org/download/a/2.mp3
            """.trimIndent() + "\n",
            m3u,
        )
        assertEquals(listOf(1, 2), Library.songIdsFromM3U(m3u, library.songs))
    }

    @Test
    fun playlistJsonRoundTripsThroughImporter() {
        val playlist = Playlist("p1", "Voiture", listOf(1, 2, 3))
        val json = Exports.playlistJson(library, playlist)
        assertTrue(json.contains("\"name\": \"Voiture\""))
        assertTrue(json.contains("\"url\": \"https://rayanekch.github.io/matoub-player/lwech/lghanja/\""))
        assertTrue(json.contains("\"year\": 1990"))
        assertTrue(json.contains("\"year\": null"))
        assertEquals(listOf(1, 2, 3), Exports.songIdsFromPlaylistJson(json, library))
        assertEquals("Voiture", Exports.playlistNameFromJson(json))
        assertEquals(listOf(1, 2, 3), Exports.songIdsFromImport(json, library))
    }

    @Test
    fun jsonImporterFallsBackToUrlTitleAndAlbum() {
        val json = """
            {
              "songs": [
                { "url": "https://rayanekch.github.io/matoub-player/lwech/a3rab/" },
                { "title": "Lɣanja", "album": "Lweḥch" },
                { "title": "Aɛrab", "album": "Mauvais album" },
                { "title": "Inconnue" }
              ]
            }
        """.trimIndent()
        assertEquals(listOf(2, 1), Exports.songIdsFromPlaylistJson(json, library))
    }

    @Test
    fun bareJsonArrayIsAcceptedAndMalformedInputIsEmpty() {
        val json = """[{"title": "Été 1998"}, {"audio": "https://archive.org/download/a/1.mp3"}]"""
        assertEquals(listOf(3, 1), Exports.songIdsFromPlaylistJson(json, library))
        assertTrue(Exports.songIdsFromPlaylistJson("not json", library).isEmpty())
        assertTrue(Exports.songIdsFromPlaylistJson("", library).isEmpty())
    }

    @Test
    fun importedPlaylistNameChoosesBestSource() {
        assertEquals("Mon nom", Exports.importedPlaylistName("""{"name":"Mon nom"}""", "fichier.m3u"))
        assertEquals(
            "Liste M3U",
            Exports.importedPlaylistName("#EXTM3U\n#PLAYLIST:Liste M3U\nhttps://x/y.mp3", "ignore.json"),
        )
        assertEquals("Ma playlist", Exports.importedPlaylistName("https://x/y.mp3", "Ma_playlist.m3u8"))
        assertEquals("Playlist importée", Exports.importedPlaylistName("", null))
        assertNull(Exports.playlistNameFromJson("not json"))
    }

    @Test
    fun albumZipContainsTxtLrcAndReadme() {
        val entries = unzip(Exports.albumZipBytes(library, album1))
        assertEquals(setOf("lwech/lghanja.txt", "lwech/lghanja.lrc", "README.txt"), entries.keys)
        assertTrue(entries.getValue("README.txt").contains("Lweḥch (1990)"))
        assertFalse(entries.keys.any { it.contains("aerab") })
    }

    @Test
    fun allLyricsZipSkipsSongsWithoutLyricsAndFallsBackToAlbumSlug() {
        val entries = unzip(Exports.allLyricsZipBytes(library))
        assertEquals(
            setOf("lwech/lghanja.txt", "lwech/lghanja.lrc", "identite/ete-1998.txt", "README.txt"),
            entries.keys,
        )
        val readme = entries.getValue("README.txt")
        assertTrue(readme.contains("2 albums · 3 chansons"))
    }

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    out[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        return out
    }
}
