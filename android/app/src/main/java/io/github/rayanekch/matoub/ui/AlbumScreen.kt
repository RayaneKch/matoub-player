package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Library

@Composable
fun AlbumScreen(
    album: Album,
    library: Library,
    currentSongId: Int?,
    favorites: Set<Int>,
    onBack: () -> Unit,
    onPlayAlbum: (Int, Boolean) -> Unit,
    onSongClick: (Int, List<Int>) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val duration = library.albumDurationSec(album)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Retour",
                    tint = Color.White,
                )
            }
            Text(
                text = "Album",
                color = TextMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    Cover(
                        url = album.cover,
                        modifier = Modifier.size(216.dp),
                        cornerRadius = 14.dp,
                        contentDescription = "Pochette de ${album.title}",
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = album.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 27.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${album.year} · ${songCountLabel(album.songIds.size)} · ${fmtTotal(duration)}",
                        color = TextMuted,
                        fontSize = 13.sp,
                    )
                    if (album.archive.isNotBlank()) {
                        TextButton(onClick = { runCatching { uriHandler.openUri(album.archive) } }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Internet Archive", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Button(
                            onClick = { onPlayAlbum(album.id, false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Accent,
                                contentColor = Color.Black,
                            ),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 11.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Lecture", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Spacer(Modifier.size(10.dp))
                        OutlinedButton(
                            onClick = { onPlayAlbum(album.id, true) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFF444444)),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Aléatoire", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            itemsIndexed(album.songIds, key = { _, id -> id }) { idx, songId ->
                val song = library.songById[songId] ?: return@itemsIndexed
                SongRow(
                    song = song,
                    subtitle = song.volume.ifBlank { album.year.toString() },
                    isCurrent = currentSongId == song.id,
                    isPlaying = false,
                    isFavorite = song.id in favorites,
                    onClick = { onSongClick(song.id, album.songIds) },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onPlayNext = { onPlayNext(song.id) },
                    onAddToQueue = { onAddToQueue(song.id) },
                    index = idx + 1,
                )
            }
        }
    }
}
