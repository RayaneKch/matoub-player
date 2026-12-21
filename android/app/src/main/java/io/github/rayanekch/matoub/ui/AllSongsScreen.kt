package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.Song
import kotlinx.coroutines.launch

private val SONG_SORTS = listOf(
    "title-asc" to "Titre · A–Z",
    "title-desc" to "Titre · Z–A",
    "album" to "Album · par année",
    "dur-asc" to "Durée · croissante",
    "dur-desc" to "Durée · décroissante",
)

private sealed interface SongIndexEntry {
    data class Letter(val value: String) : SongIndexEntry
    data class Row(val song: Song, val number: Int) : SongIndexEntry
}

private fun songLetter(title: String): String {
    val key = Library.songAlphaKey(title).trimStart()
    val first = key.firstOrNull()?.uppercaseChar()
    return if (first != null && first in 'A'..'Z') first.toString() else "#"
}

/** Site orderings: title A–Z/Z–A, album by year then track order, duration ascending/descending. */
fun sortSongsForIndex(library: Library, sort: String): List<Song> = when (sort) {
    "title-desc" -> library.songs.sortedWith(
        compareByDescending<Song> { Library.songAlphaKey(it.title) }.thenByDescending { it.title },
    )
    "album" -> library.songs.sortedWith(
        compareBy<Song> { library.albumById[it.albumId]?.year ?: 0 }
            .thenBy { library.albumById[it.albumId]?.id ?: 0 }
            .thenBy { library.albumById[it.albumId]?.songIds?.indexOf(it.id)?.takeIf { i -> i >= 0 } ?: Int.MAX_VALUE },
    )
    "dur-asc" -> library.songs.sortedWith(compareBy<Song> { it.durationSec }.thenBy { Library.songAlphaKey(it.title) })
    "dur-desc" -> library.songs.sortedWith(compareByDescending<Song> { it.durationSec }.thenBy { Library.songAlphaKey(it.title) })
    else -> library.songs.sortedWith(
        compareBy<Song> { Library.songAlphaKey(it.title) }.thenBy { it.title },
    )
}

@Composable
fun AllSongsScreen(
    library: Library,
    songSort: String,
    onSongSort: (String) -> Unit,
    currentSongId: Int?,
    isPlaying: Boolean,
    favorites: Set<Int>,
    onPlaySong: (Int) -> Unit,
    onOpenSong: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
    onAddToPlaylist: (Int) -> Unit,
    onDownloadSongLyrics: (Song) -> Unit,
) {
    val p = LocalAppColors.current
    val grouped = songSort == "title-asc" || songSort == "title-desc"
    val entries = remember(library, songSort) {
        val sorted = sortSongsForIndex(library, songSort)
        val out = ArrayList<SongIndexEntry>(sorted.size + 27)
        var previous = ""
        sorted.forEachIndexed { index, song ->
            if (grouped) {
                val letter = songLetter(song.title)
                if (letter != previous) {
                    out.add(SongIndexEntry.Letter(letter))
                    previous = letter
                }
            }
            out.add(SongIndexEntry.Row(song, index + 1))
        }
        out
    }
    val letterIndex = remember(entries) {
        entries.mapIndexedNotNull { idx, entry ->
            if (entry is SongIndexEntry.Letter) entry.value to idx else null
        }.toMap()
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val entryOffset = 2 // hero + sort bar precede the index entries in the LazyColumn
    val activeLetter by remember(grouped, letterIndex) {
        derivedStateOf {
            if (!grouped) null
            else {
                val entryIndex = (listState.firstVisibleItemIndex - entryOffset).coerceAtLeast(0)
                letterIndex.entries.filter { it.value <= entryIndex }.maxByOrNull { it.value }?.key
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)) {
        val wide = maxWidth >= 700.dp
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "hero") {
                HeroHeader(
                    kind = "Index",
                    title = "Toutes les chansons",
                    meta = "${songCountLabelSite(library.songs.size)} · triables par titre, album ou durée",
                ) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Parcourez l’intégralité du répertoire de Matoub Lounès : triez les chansons par titre, " +
                            "album ou durée ; chaque titre mène à ses paroles synchronisées, et un toucher lance " +
                            "la lecture de l’album.",
                        color = p.fg,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    )
                }
            }
            item(key = "sortbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeading("Chansons")
                    SortDropdown(
                        options = SONG_SORTS,
                        selected = songSort,
                        onSelect = onSongSort,
                        compact = !wide,
                    )
                }
            }
            items(
                items = entries,
                key = { entry ->
                    when (entry) {
                        is SongIndexEntry.Letter -> "letter-${entry.value}"
                        is SongIndexEntry.Row -> "song-${entry.song.id}"
                    }
                },
            ) { entry ->
                when (entry) {
                    is SongIndexEntry.Letter -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.value,
                                color = p.accentText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f).height(1.dp).background(p.line))
                        }
                    }
                    is SongIndexEntry.Row -> {
                        val song = entry.song
                        val album = library.albumById[song.albumId]
                        Box(Modifier.padding(horizontal = if (wide) 10.dp else 6.dp)) {
                            SongRow(
                                song = song,
                                albumTitle = album?.title ?: "",
                                albumYear = album?.year ?: 0,
                                index = entry.number,
                                isCurrent = currentSongId == song.id,
                                isPlaying = isPlaying,
                                isFavorite = song.id in favorites,
                                onClick = { onPlaySong(song.id) },
                                onFavorite = { onToggleFavorite(song.id) },
                                onPlayNext = { onPlayNext(song.id) },
                                onAddToQueue = { onAddToQueue(song.id) },
                                onAddToPlaylist = { onAddToPlaylist(song.id) },
                                showAlbumColumn = wide,
                                showSubtitle = !wide,
                                showFavorite = true,
                                onOpenSong = { onOpenSong(song.id) },
                                onDownloadLyrics = { onDownloadSongLyrics(song) },
                                modifier = Modifier.padding(end = if (grouped) 26.dp else 0.dp),
                            )
                        }
                    }
                }
            }
        }

        if (grouped && letterIndex.size > 1) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 210.dp, bottom = 10.dp, end = 2.dp)
                    .width(24.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(p.panel.copy(alpha = 0.86f))
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                letterIndex.forEach { (letter, idx) ->
                    val active = activeLetter == letter
                    Box(
                        modifier = Modifier
                            .size(width = 22.dp, height = 17.dp)
                            .clip(CircleShape)
                            .background(if (active) p.accent else p.panel.copy(alpha = 0f))
                            .clickable(role = Role.Button) {
                                scope.launch { listState.animateScrollToItem(idx + entryOffset) }
                            }
                            .semantics { contentDescription = "Aller à la lettre $letter" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letter,
                            color = if (active) p.onAccent else p.muted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 10.sp,
                        )
                    }
                }
            }
        }
    }
}
