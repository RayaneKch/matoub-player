package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Exports
import io.github.rayanekch.matoub.data.Library

fun volumeLabel(vol: String): String {
    val m = Regex("^Vol\\.?\\s*(\\d+)\\s*-\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(vol.trim())
    return if (m != null) "Vol. ${m.groupValues[1]} · ${m.groupValues[2].trim()}" else vol
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlbumScreen(
    album: Album,
    library: Library,
    currentSongId: Int?,
    isPlaying: Boolean,
    favorites: Set<Int>,
    onPlayAlbum: (shuffle: Boolean) -> Unit,
    onPlaySong: (Int) -> Unit,
    onOpenSong: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
    onAddToPlaylist: (Int) -> Unit,
    onDownloadAlbumZip: (Album) -> Unit,
    onDownloadSongLyrics: (io.github.rayanekch.matoub.data.Song) -> Unit,
) {
    val p = LocalAppColors.current
    val context = LocalContext.current
    val songs = remember(album, library) { album.songIds.mapNotNull { library.songById[it] } }
    val totalSec = remember(album, library) { library.albumDurationSec(album) }
    val yearPrefix = if (album.year > 0) "${album.year} · " else ""
    val meta = "Matoub Lounès · $yearPrefix${songCountLabelSite(songs.size)} · ${fmtTotal(totalSec)}"

    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)) {
        val wide = maxWidth >= 600.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroBrush(p))
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
                ) {
                    if (wide) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Cover(album.cover, Modifier.size(150.dp), 6.dp, contentDescription = "Pochette de l’album ${album.title}")
                            Spacer(Modifier.width(18.dp))
                            Column(Modifier.weight(1f)) {
                                Text("ALBUM", color = p.fg.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(album.title, color = p.fg, fontSize = 42.sp, lineHeight = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp, maxLines = 3)
                                Spacer(Modifier.height(8.dp))
                                Text(meta, color = p.fg.copy(alpha = 0.84f), fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        }
                    } else {
                        Cover(album.cover, Modifier.size(132.dp), 6.dp, contentDescription = "Pochette de l’album ${album.title}")
                        Spacer(Modifier.height(14.dp))
                        Text("ALBUM", color = p.fg.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(album.title, color = p.fg, fontSize = 32.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp, maxLines = 3)
                        Spacer(Modifier.height(8.dp))
                        Text(meta, color = p.fg.copy(alpha = 0.84f), fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }

            item(key = "actions") {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(p.accent)
                            .clickable(role = Role.Button) { onPlayAlbum(false) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Lire l’album", tint = p.onAccent, modifier = Modifier.size(30.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(p.elev)
                            .clickable(role = Role.Button) { onPlayAlbum(true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = "Mélanger l’album", tint = p.fg, modifier = Modifier.size(22.dp))
                    }
                    ToolChip("Partager", {
                        shareUrl(
                            context = context,
                            chooserTitle = "Partager l’album",
                            url = Exports.albumUrl(album),
                            title = "${album.title} · Matoub Lounès",
                        )
                    }, icon = Icons.Filled.Share)
                    ToolChip(
                        "ZIP",
                        { onDownloadAlbumZip(album) },
                        icon = Icons.Filled.Download,
                    )
                    if (album.archive.isNotBlank()) {
                        ToolChip(
                            "Internet Archive",
                            { openUrl(context, album.archive) },
                            icon = Icons.Filled.OpenInNew,
                        )
                    }
                }
            }

            if (album.note.isNotBlank()) {
                item(key = "note") {
                    Text(
                        text = album.note,
                        color = p.fg,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                }
            }

            itemsIndexed(songs, key = { _, s -> s.id }) { position, song ->
                val prev = songs.getOrNull(position - 1)
                val showVolume = song.volume.isNotBlank() && (prev == null || prev.volume != song.volume)
                Column(Modifier.padding(horizontal = 8.dp)) {
                    if (showVolume) {
                        Text(
                            text = volumeLabel(song.volume).uppercase(),
                            color = p.dim,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    SongRow(
                        song = song,
                        albumTitle = "",
                        albumYear = album.year,
                        index = position + 1,
                        isCurrent = currentSongId == song.id,
                        isPlaying = isPlaying && currentSongId == song.id,
                        isFavorite = song.id in favorites,
                        onClick = { onPlaySong(song.id) },
                        onFavorite = { onToggleFavorite(song.id) },
                        onPlayNext = { onPlayNext(song.id) },
                        onAddToQueue = { onAddToQueue(song.id) },
                        onAddToPlaylist = { onAddToPlaylist(song.id) },
                        showSubtitle = false,
                        onOpenSong = { onOpenSong(song.id) },
                        onDownloadLyrics = { onDownloadSongLyrics(song) },
                    )
                }
            }
        }
    }
}
