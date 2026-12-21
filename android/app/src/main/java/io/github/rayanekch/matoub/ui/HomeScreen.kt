package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.Song

@Composable
fun HomeScreen(
    library: Library,
    currentSongId: Int?,
    isPlaying: Boolean,
    favorites: Set<Int>,
    onOpenAlbum: (Int) -> Unit,
    onPlayAlbum: (Int) -> Unit,
    onSongClick: (Int, List<Int>) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
    onShuffleAll: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Matoub Lounès",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${library.albums.size} albums · ${library.songs.size} titres · paroles synchronisées",
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onShuffleAll, modifier = Modifier.size(46.dp)) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = "Tout lire en aléatoire",
                    tint = Accent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = {
                Text(
                    "Rechercher un titre, un album, des paroles…",
                    color = TextMuted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = TextMuted)
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche", tint = TextMuted)
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                focus.clearFocus()
            }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SurfaceRaised,
                unfocusedContainerColor = SurfaceRaised,
                disabledContainerColor = SurfaceRaised,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                cursorColor = Accent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
            ),
        )

        if (query.isNotBlank()) {
            SearchResults(
                library = library,
                query = query,
                currentSongId = currentSongId,
                favorites = favorites,
                onOpenAlbum = onOpenAlbum,
                onSongClick = onSongClick,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Albums", "Titres", "Favoris").forEachIndexed { i, label ->
                    val selected = tab == i
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Accent else SurfaceRaised)
                            .clickable { tab = i }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            when (tab) {
                0 -> AlbumsTab(
                    library = library,
                    sort = sort,
                    onSortChange = { sort = it },
                    onOpenAlbum = onOpenAlbum,
                    onPlayAlbum = onPlayAlbum,
                )
                1 -> SongsTab(
                    library = library,
                    currentSongId = currentSongId,
                    favorites = favorites,
                    onSongClick = onSongClick,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onOpenAlbum = onOpenAlbum,
                )
                else -> FavoritesTab(
                    library = library,
                    favorites = favorites,
                    currentSongId = currentSongId,
                    onSongClick = onSongClick,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                )
            }
        }
    }
}

@Composable
private fun AlbumsTab(
    library: Library,
    sort: Int,
    onSortChange: (Int) -> Unit,
    onOpenAlbum: (Int) -> Unit,
    onPlayAlbum: (Int) -> Unit,
) {
    val sortLabels = listOf(
        "Année (récent → ancien)",
        "Année (ancien → récent)",
        "Titre (A → Z)",
        "Nombre de titres",
    )
    val sorted = remember(library, sort) {
        when (sort) {
            1 -> library.albums.sortedWith(compareBy<Album> { it.year }.thenBy { it.title })
            2 -> library.albums.sortedBy { it.title.lowercase() }
            3 -> library.albums.sortedWith(compareByDescending<Album> { it.songIds.size }.thenByDescending { it.year })
            else -> library.albums.sortedWith(compareByDescending<Album> { it.year }.thenBy { it.title })
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextButton(onClick = { menuOpen = true }) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(sortLabels[sort], color = TextMuted, fontSize = 12.sp)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = TextMuted)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = SurfaceRaised,
            ) {
                sortLabels.forEachIndexed { i, label ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                color = if (i == sort) Accent else Color.White,
                                fontWeight = if (i == sort) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onSortChange(i)
                        },
                    )
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(sorted, key = { it.id }) { album ->
                AlbumCard(
                    album = album,
                    songCount = album.songIds.size,
                    onClick = { onOpenAlbum(album.id) },
                    onPlay = { onPlayAlbum(album.id) },
                )
            }
        }
    }
}

@Composable
private fun AlbumCard(album: Album, songCount: Int, onClick: () -> Unit, onPlay: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Cover(
                url = album.cover,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                cornerRadius = 12.dp,
                contentDescription = "Pochette de ${album.title}",
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Lire ${album.title}",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${album.year} · $songCount titres",
            color = TextMuted,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun SongsTab(
    library: Library,
    currentSongId: Int?,
    favorites: Set<Int>,
    onSongClick: (Int, List<Int>) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
    onOpenAlbum: (Int) -> Unit,
) {
    val context = library.allSongIds
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
    ) {
        items(library.songs, key = { it.id }) { song ->
            val album = library.albumById[song.albumId]
            SongRow(
                song = song,
                subtitle = "${album?.title ?: ""} · ${album?.year ?: ""}",
                isCurrent = currentSongId == song.id,
                isPlaying = false,
                isFavorite = song.id in favorites,
                onClick = { onSongClick(song.id, context) },
                onToggleFavorite = { onToggleFavorite(song.id) },
                onPlayNext = { onPlayNext(song.id) },
                onAddToQueue = { onAddToQueue(song.id) },
                onViewAlbum = album?.let { a -> { onOpenAlbum(a.id) } },
                coverUrl = album?.cover,
            )
        }
    }
}

@Composable
private fun FavoritesTab(
    library: Library,
    favorites: Set<Int>,
    currentSongId: Int?,
    onSongClick: (Int, List<Int>) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
) {
    val favSongs = remember(library, favorites) { library.songs.filter { it.id in favorites } }
    if (favSongs.isEmpty()) {
        EmptyState(
            title = "Aucun favori pour l'instant",
            subtitle = "Touchez le cœur d'un titre pour le retrouver ici.",
        )
        return
    }
    val context = favSongs.map { it.id }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
    ) {
        item {
            Text(
                text = "${favSongs.size} titres aimés",
                color = TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        items(favSongs, key = { it.id }) { song ->
            val album = library.albumById[song.albumId]
            SongRow(
                song = song,
                subtitle = "${album?.title ?: ""} · ${album?.year ?: ""}",
                isCurrent = currentSongId == song.id,
                isPlaying = false,
                isFavorite = true,
                onClick = { onSongClick(song.id, context) },
                onToggleFavorite = { onToggleFavorite(song.id) },
                onPlayNext = { onPlayNext(song.id) },
                onAddToQueue = { onAddToQueue(song.id) },
                coverUrl = album?.cover,
            )
        }
    }
}

@Composable
private fun SearchResults(
    library: Library,
    query: String,
    currentSongId: Int?,
    favorites: Set<Int>,
    onOpenAlbum: (Int) -> Unit,
    onSongClick: (Int, List<Int>) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    onAddToQueue: (Int) -> Unit,
) {
    val hits = remember(library, query) { library.search(query) }
    val albums = remember(library, query) { library.searchAlbums(query) }
    val songHits = remember(library, hits) {
        hits.mapNotNull { hit -> library.songById[hit.songId]?.let { song -> song to hit } }
    }
    val context = remember(songHits) { songHits.map { it.first.id } }

    if (hits.isEmpty() && albums.isEmpty()) {
        EmptyState(
            title = "Aucun résultat",
            subtitle = "Essayez avec moins de mots, ou tapez « gh » pour ɣ, « 3 » pour ɛ.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 2.dp, bottom = 16.dp),
    ) {
        if (albums.isNotEmpty()) {
            item { SectionTitle("Albums (${albums.size})") }
            items(albums, key = { "album-${it.id}" }) { album ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAlbum(album.id) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(url = album.cover, modifier = Modifier.size(50.dp), cornerRadius = 7.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = album.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${album.year} · ${album.songIds.size} titres",
                            color = TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        if (songHits.isNotEmpty()) {
            item { SectionTitle("Titres (${songHits.size})") }
            items(songHits, key = { "song-${it.first.id}" }) { (song, hit) ->
                val album = library.albumById[song.albumId]
                SongRow(
                    song = song,
                    subtitle = "${album?.title ?: ""} · ${album?.year ?: ""}",
                    isCurrent = currentSongId == song.id,
                    isPlaying = false,
                    isFavorite = song.id in favorites,
                    onClick = { onSongClick(song.id, context) },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onPlayNext = { onPlayNext(song.id) },
                    onAddToQueue = { onAddToQueue(song.id) },
                    coverUrl = album?.cover,
                    snippet = song.lyricLines.getOrNull(hit.lineIndex),
                )
            }
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.FavoriteBorder,
            contentDescription = null,
            tint = Accent,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = TextMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
        )
    }
}
