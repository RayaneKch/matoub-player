package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Library

private const val SEARCH_LIMIT = 100

@Composable
fun SearchScreen(
    library: Library,
    query: String,
    onQueryChange: (String) -> Unit,
    currentSongId: Int?,
    onOpenSong: (Int) -> Unit,
    onOpenAlbum: (Int) -> Unit,
    onPlayHit: (Int, List<Int>) -> Unit,
) {
    val p = LocalAppColors.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val trimmed = query.trim()
    val allHits = remember(library, trimmed) { if (trimmed.isEmpty()) emptyList() else library.search(trimmed) }
    val hits = remember(allHits) { allHits.take(SEARCH_LIMIT) }
    val hitIds = remember(hits) { hits.map { it.songId } }
    val albums = remember(library, trimmed) { if (trimmed.isEmpty()) emptyList() else library.searchAlbums(trimmed) }

    Column(Modifier.fillMaxSize().background(p.bg)) {
        // ---- native search field --------------------------------------------
        val shape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                .height(48.dp)
                .clip(shape)
                .background(p.elev)
                .border(1.dp, if (query.isNotEmpty()) p.fg.copy(alpha = 0.32f) else p.line, shape)
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = p.muted,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Titre, album ou paroles…",
                        color = p.muted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = {
                        onQueryChange("")
                        focusManager.clearFocus()
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Effacer la recherche",
                        tint = p.muted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        // ---- results ---------------------------------------------------------
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (trimmed.isEmpty()) {
                Text(
                    text = "Recherchez un titre, un album ou des paroles.\nL’orthographe simplifiée fonctionne : « ahlili » pour « aḥlili ».",
                    color = p.muted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item(key = "count") {
                        val count = allHits.size + albums.size
                        val suffix = if (allHits.size > SEARCH_LIMIT) " · premiers $SEARCH_LIMIT affichés" else ""
                        val label = when {
                            allHits.isEmpty() && albums.isNotEmpty() -> "${albums.size} album" + (if (albums.size > 1) "s" else "")
                            albums.isEmpty() -> "$count résultat" + (if (count > 1) "s" else "") + suffix
                            else -> "$count résultat" + (if (count > 1) "s" else "") + " · ${albums.size} album" + (if (albums.size > 1) "s" else "")
                        }
                        Text(
                            text = label,
                            color = p.muted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        )
                    }

                    if (albums.isNotEmpty()) {
                        item(key = "albums-head") {
                            SectionHeading(
                                text = "Albums",
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                            )
                        }
                        items(albums, key = { "album-${it.id}" }) { album ->
                            SearchAlbumRow(album, library, onOpenAlbum)
                        }
                    }

                    if (hits.isNotEmpty()) {
                        item(key = "songs-head") {
                            SectionHeading(
                                text = "Chansons",
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                            )
                        }
                        itemsIndexed(hits, key = { _, hit -> "hit-${hit.songId}" }) { _, hit ->
                            Box(Modifier.padding(horizontal = 10.dp)) {
                                SearchResultRow(
                                    hit = hit,
                                    library = library,
                                    query = trimmed,
                                    isCurrent = hit.songId == currentSongId,
                                    onClick = { onOpenSong(hit.songId) },
                                    onPlay = { onPlayHit(hit.songId, hitIds) },
                                )
                            }
                        }
                    }

                    if (allHits.isEmpty() && albums.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                text = "Aucun résultat. Essayez moins de mots, ou l’orthographe simple (par ex. « ahlili » pour « aḥlili »).",
                                color = p.muted,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAlbumRow(album: Album, library: Library, onOpenAlbum: (Int) -> Unit) {
    val p = LocalAppColors.current
    val meta = buildString {
        if (album.year > 0) append("${album.year} · ")
        append(songCountLabelSite(album.songIds.size))
        append(" · ")
        append(fmtTotal(library.albumDurationSec(album)))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(p.elev)
            .clickable(role = Role.Button) { onOpenAlbum(album.id) }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(
            url = album.cover,
            modifier = Modifier.size(46.dp),
            cornerRadius = 6.dp,
            contentDescription = "Pochette de ${album.title}",
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = album.title,
                color = p.fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(text = meta, color = p.muted, fontSize = 12.sp, maxLines = 1)
        }
    }
}
