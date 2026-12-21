package io.github.rayanekch.matoub.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {
    private val album1 = Album(
        id = 1,
        title = "Lweḥch",
        year = 1990,
        cover = "https://example.test/1.jpg",
        archive = "",
        songIds = listOf(1, 2),
        slug = "lwech",
    )
    private val album2 = Album(
        id = 2,
        title = "Identité",
        year = 2000,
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
        lyrics = "Awal\nAzul fell-ak",
        synced = listOf(LyricLine(0, "Azul"), LyricLine(1500, "fell-ak")),
        instrumental = false,
        slug = "lghanja",
        path = "lwech/lghanja/",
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
    fun normalizeFoldsAccentsCaseAndKabyleLetters() {
        assertEquals("lghanja", Library.normalize("Lɣanja"))
        assertEquals("a3rab", Library.normalize("Aɛrab"))
        assertEquals("a3rab", Library.normalize("Aεrab"))
        assertEquals("ete 1998 ", Library.normalize("Été 1998!"))
        assertEquals("matoub lounes", Library.normalize("Matoub-Lounès"))
        assertEquals("oeuvre", Library.normalize("Œuvre"))
    }

    @Test
    fun songAlphaKeyFoldsForAlphabeticalIndex() {
        assertEquals("lganja", Library.songAlphaKey("Lɣanja"))
        assertEquals("aerab", Library.songAlphaKey("Aɛrab"))
        assertEquals("ete", Library.songAlphaKey("Été"))
        assertEquals("oeuvre", Library.songAlphaKey("Œuvre"))
    }

    @Test
    fun searchMatchesTitleAlbumAndLyrics() {
        assertEquals(listOf(1), library.search("lghanja").map { it.songId })
        assertEquals(listOf(2), library.search("a3rab").map { it.songId })
        assertEquals(listOf(1), library.search("lgh").map { it.songId })
        assertEquals(listOf(3), library.search("ete 1998").map { it.songId })

        val lyricHit = library.search("azul").single()
        assertEquals(1, lyricHit.songId)
        assertEquals(1, lyricHit.lineIndex)

        val multiTerm = library.search("fell ak").single()
        assertEquals(1, multiTerm.songId)
        assertEquals(1, multiTerm.lineIndex)
    }

    @Test
    fun searchRespectsAllTermsAndEmptyQuery() {
        assertTrue(library.search("lghanja a3rab").isEmpty())
        assertTrue(library.search("").isEmpty())
        assertTrue(library.search("   ").isEmpty())
        assertTrue(library.search("introuvable").isEmpty())
    }

    @Test
    fun searchFindsSongsByAlbumTitle() {
        // "lwehch" (Lweḥch folded) is only in the album title of songs 1 and 2; ties sort by title.
        val hits = library.search("lwehch")
        assertEquals(listOf(2, 1), hits.map { it.songId })
    }

    @Test
    fun searchAlbumsMatchesTitleOrYearNewestFirst() {
        assertEquals(listOf(2, 1), library.searchAlbums("0").map { it.id })
        assertEquals(listOf(2), library.searchAlbums("identite").map { it.id })
        assertEquals(listOf(1), library.searchAlbums("1990").map { it.id })
        assertTrue(library.searchAlbums("").isEmpty())
    }

    @Test
    fun highlightRangesMapFoldedMatchesBackToSource() {
        assertEquals(listOf(0..5), Library.highlightRanges("Lɣanja", "lghanja"))
        assertEquals(listOf(0..2), Library.highlightRanges("Été", "ete"))
        assertEquals(
            listOf(5..8, 10..11),
            Library.highlightRanges("Azul fell-ak", "fell ak"),
        )
        assertTrue(Library.highlightRanges("Azul", "").isEmpty())
        assertTrue(Library.highlightRanges("Azul", "zzz").isEmpty())
    }

    @Test
    fun songIdsFromM3uMatchesAudioUrlSlugAndExtinfTitle() {
        val text = """
            #EXTM3U
            #PLAYLIST:Ma liste
            #EXTINF:200,Matoub Lounès - Inconnue
            https://example.test/unknown.mp3
            #EXTINF:180,Matoub Lounès - Aɛrab
            https://example.test/other.mp3
            https://archive.org/download/a/1.mp3
            https://example.test/songs/lghanja
            https://archive.org/download/a/2.mp3
        """.trimIndent()
        assertEquals(listOf(2, 1), Library.songIdsFromM3U(text, library.songs))
    }

    @Test
    fun albumDurationSumsTrackDurations() {
        assertEquals(380, library.albumDurationSec(album1))
        assertEquals(150, library.albumDurationSec(album2))
    }
}
