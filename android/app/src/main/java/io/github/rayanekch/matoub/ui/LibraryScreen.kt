package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.Playlist
import io.github.rayanekch.matoub.data.Song

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    library: Library,
    favorites: Set<Int>,
    recent: List<Int>,
    playlists: List<Playlist>,
    currentSongId: Int?,
    isPlaying: Boolean,
    onPlayQueue: (ids: List<Int>, startId: Int?, shuffle: Boolean) -> Unit,
    onClearRecent: () -> Unit,
    onOpenSong: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
    onAddToPlaylist: (Int) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveFromPlaylist: (String, Int) -> Unit,
    onExportM3U: (Playlist) -> Unit,
    onExportJson: (Playlist) -> Unit,
    onSharePlaylist: (Playlist) -> Unit,
    onImport: () -> Unit,
    onDownloadSongLyrics: (Song) -> Unit,
) {
    val p = LocalAppColors.current
    val favSongs = remember(library, favorites) { library.songs.filter { it.id in favorites } }
    val recentSongs = remember(library, recent) { recent.mapNotNull { library.songById[it] } }
    var newName by rememberSaveable { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(p.bg),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "hero") {
            HeroHeader(
                kind = "Sur cet appareil",
                title = "Ma bibliothèque",
                meta = "Favoris, écoutés récemment et playlists",
            ) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Vos favoris, vos écoutes récentes et vos playlists sont enregistrés sur cet appareil, " +
                        "sans compte ni serveur. Exportez une playlist en M3U ou partagez-la par lien pour l’emporter ailleurs.",
                    color = p.fg,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            }
        }

        // ---- Favorites --------------------------------------------------------
        item(key = "fav-head") {
            LibrarySectionHeader(Icons.Filled.Favorite, "Favoris") {
                SmallToolButton("Tout lire", { onPlayQueue(favSongs.map { it.id }, favSongs.firstOrNull()?.id, false) }, icon = Icons.Filled.PlayArrow)
                SmallToolButton("Aléatoire", { onPlayQueue(favSongs.map { it.id }, null, true) }, icon = Icons.Filled.Shuffle)
            }
        }
        if (favSongs.isEmpty()) {
            item(key = "fav-empty") {
                EmptyLine("Aucun favori pour l’instant. Appuyez sur le cœur d’une chanson pour la retrouver ici.")
            }
        } else {
            itemsIndexed(favSongs, key = { _, s -> "fav-${s.id}" }) { index, song ->
                val album = library.albumById[song.albumId]
                Box(Modifier.padding(horizontal = 8.dp)) {
                    SongRow(
                        song = song,
                        albumTitle = album?.title ?: "",
                        albumYear = album?.year ?: 0,
                        index = index + 1,
                        isCurrent = currentSongId == song.id,
                        isPlaying = isPlaying,
                        isFavorite = true,
                        onClick = { onPlayQueue(favSongs.map { it.id }, song.id, false) },
                        onFavorite = { onToggleFavorite(song.id) },
                        onPlayNext = { onPlayNext(song.id) },
                        onAddToQueue = { onAddToQueue(song.id) },
                        onAddToPlaylist = { onAddToPlaylist(song.id) },
                        showFavorite = true,
                        showSubtitle = true,
                        onOpenSong = { onOpenSong(song.id) },
                        onDownloadLyrics = { onDownloadSongLyrics(song) },
                    )
                }
            }
        }

        // ---- Recently played --------------------------------------------------
        item(key = "recent-head") {
            LibrarySectionHeader(Icons.Filled.Schedule, "Écoutés récemment") {
                SmallToolButton("Tout lire", { onPlayQueue(recentSongs.map { it.id }, recentSongs.firstOrNull()?.id, false) }, icon = Icons.Filled.PlayArrow)
                if (recentSongs.isNotEmpty()) {
                    SmallToolButton("Effacer", { onClearRecent() }, icon = Icons.Filled.Delete)
                }
            }
        }
        if (recentSongs.isEmpty()) {
            item(key = "recent-empty") {
                EmptyLine("Les chansons que vous écoutez apparaîtront ici.")
            }
        } else {
            itemsIndexed(recentSongs, key = { _, s -> "recent-${s.id}" }) { index, song ->
                val album = library.albumById[song.albumId]
                Box(Modifier.padding(horizontal = 8.dp)) {
                    SongRow(
                        song = song,
                        albumTitle = album?.title ?: "",
                        albumYear = album?.year ?: 0,
                        index = index + 1,
                        isCurrent = currentSongId == song.id,
                        isPlaying = isPlaying,
                        isFavorite = song.id in favorites,
                        onClick = { onPlayQueue(recentSongs.map { it.id }, song.id, false) },
                        onFavorite = { onToggleFavorite(song.id) },
                        onPlayNext = { onPlayNext(song.id) },
                        onAddToQueue = { onAddToQueue(song.id) },
                        onAddToPlaylist = { onAddToPlaylist(song.id) },
                        showFavorite = true,
                        showSubtitle = true,
                        onOpenSong = { onOpenSong(song.id) },
                        onDownloadLyrics = { onDownloadSongLyrics(song) },
                    )
                }
            }
        }

        // ---- Playlists --------------------------------------------------------
        item(key = "pl-head") {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                LibrarySectionHeader(Icons.Filled.PlaylistPlay, "Playlists") {
                    SmallToolButton("Importer M3U", onImport, icon = Icons.Filled.Upload)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SiteTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = "Nom de la nouvelle playlist",
                        modifier = Modifier.weight(1f).padding(top = 2.dp),
                        onSubmit = {
                            val clean = newName.trim()
                            if (clean.isNotEmpty()) {
                                onCreatePlaylist(clean)
                                newName = ""
                            }
                        },
                    )
                    SiteButton(
                        text = "Créer",
                        onClick = {
                            val clean = newName.trim()
                            if (clean.isNotEmpty()) {
                                onCreatePlaylist(clean)
                                newName = ""
                            }
                        },
                        primary = true,
                        enabled = newName.trim().isNotEmpty(),
                    )
                }
            }
        }
        if (playlists.isEmpty()) {
            item(key = "pl-empty") {
                EmptyLine("Aucune playlist pour l’instant. Créez-en une ci-dessus, ou ajoutez une chanson depuis sa page.")
            }
        } else {
            itemsIndexed(playlists, key = { _, pl -> "pl-${pl.id}" }) { _, playlist ->
                val songs = remember(library, playlist) { playlist.songIds.mapNotNull { library.songById[it] } }
                val totalSec = remember(songs) { songs.sumOf { it.durationSec } }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.elev)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                color = p.fg,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Text(
                                text = "${songCountLabelSite(songs.size)} · ${fmtTotal(totalSec)}",
                                color = p.muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SmallToolButton("Lire", { onPlayQueue(playlist.songIds, playlist.songIds.firstOrNull(), false) }, icon = Icons.Filled.PlayArrow)
                        SmallToolButton("Aléatoire", { onPlayQueue(playlist.songIds, null, true) }, icon = Icons.Filled.Shuffle)
                        SmallToolButton("Partager", { onSharePlaylist(playlist) })
                        SmallToolButton("M3U", { onExportM3U(playlist) })
                        SmallToolButton("JSON", { onExportJson(playlist) })
                        SmallToolButton("Renommer", { renameTarget = playlist }, icon = Icons.Filled.Edit)
                        SmallToolButton("Supprimer", { deleteTarget = playlist }, icon = Icons.Filled.Delete, danger = true)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (songs.isEmpty()) {
                        Text(
                            text = "Playlist vide. Ajoutez des chansons avec le bouton Playlist sur une chanson.",
                            color = p.muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        )
                    } else {
                        songs.forEachIndexed { index, song ->
                            val album = library.albumById[song.albumId]
                            SongRow(
                                song = song,
                                albumTitle = album?.title ?: "",
                                albumYear = album?.year ?: 0,
                                index = index + 1,
                                isCurrent = currentSongId == song.id,
                                isPlaying = isPlaying,
                                isFavorite = song.id in favorites,
                                onClick = { onPlayQueue(playlist.songIds, song.id, false) },
                                onFavorite = { onToggleFavorite(song.id) },
                                onPlayNext = { onPlayNext(song.id) },
                                onAddToQueue = { onAddToQueue(song.id) },
                                onAddToPlaylist = { onAddToPlaylist(song.id) },
                                showFavorite = true,
                                showSubtitle = true,
                                onOpenSong = { onOpenSong(song.id) },
                                onDownloadLyrics = { onDownloadSongLyrics(song) },
                                trailing = {
                                    RoundIconButton(
                                        icon = Icons.Filled.Close,
                                        contentDescription = "Retirer de la playlist",
                                        onClick = { onRemoveFromPlaylist(playlist.id, song.id) },
                                        modifier = Modifier.size(34.dp),
                                        iconSize = 18.dp,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        NamePromptDialog(
            title = "Renommer la playlist",
            initial = target.name,
            confirmLabel = "Enregistrer",
            placeholder = "Nom de la playlist",
            onConfirm = { onRenamePlaylist(target.id, it) },
            onDismiss = { renameTarget = null },
        )
    }
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Supprimer la playlist",
            message = "« ${target.name} » et son contenu seront supprimés de cet appareil. Les chansons elles-mêmes restent dans la discographie.",
            confirmLabel = "Supprimer",
            onConfirm = { onDeletePlaylist(target.id) },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun LibrarySectionHeader(
    icon: ImageVector,
    title: String,
    actions: @Composable () -> Unit,
) {
    val p = LocalAppColors.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
    ) {
        val wide = maxWidth >= 440.dp
        val heading: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    color = p.fg,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.2).sp,
                )
            }
        }
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                heading()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions() }
            }
        } else {
            Column {
                heading()
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions() }
            }
        }
    }
}

@Composable
private fun EmptyLine(text: String) {
    val p = LocalAppColors.current
    Text(
        text = text,
        color = p.muted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
    )
}
