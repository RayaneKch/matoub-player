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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Library

private val ALBUM_SORTS = listOf(
    "year-asc" to "Année · du plus ancien",
    "year-desc" to "Année · du plus récent",
    "title" to "Titre · A–Z",
    "songs" to "Plus de chansons",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    library: Library,
    albumSort: String,
    onAlbumSort: (String) -> Unit,
    onOpenAlbum: (Int) -> Unit,
    onOpenArtist: () -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenLibrary: () -> Unit,
    onShuffleAll: () -> Unit,
    onShuffleAlbums: () -> Unit,
    onPlayAllInOrder: () -> Unit,
    onDownloadAllLyrics: () -> Unit,
) {
    val p = LocalAppColors.current
    val sorted = remember(library, albumSort) { sortAlbums(library.albums, albumSort) }
    val years = remember(library) { library.albums.map { it.year }.filter { it > 0 } }
    val span = if (years.isNotEmpty()) " · ${years.min()}–${years.max()}" else ""
    val totalSongs = library.songs.size

    BoxWithConstraints(Modifier.fillMaxSize().background(p.bg)) {
        val wide = maxWidth >= 700.dp
        val compactLandscape = maxHeight < 500.dp && maxWidth > maxHeight
        val columns = if (wide) (maxWidth.value / 178f).toInt().coerceAtLeast(3) else 3

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroBrush(p))
                        .padding(horizontal = 16.dp, vertical = 0.dp)
                        .padding(top = if (compactLandscape) 10.dp else 26.dp, bottom = if (compactLandscape) 10.dp else 18.dp),
                ) {
                    if (!compactLandscape) {
                        Text(
                            "DISCOGRAPHIE COMPLÈTE",
                            color = p.fg.copy(alpha = 0.92f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        "Matoub Lounès",
                        color = p.fg,
                        fontSize = when {
                            compactLandscape -> 32.sp
                            wide -> 54.sp
                            else -> 38.sp
                        },
                        lineHeight = when {
                            compactLandscape -> 34.sp
                            wide -> 56.sp
                            else -> 40.sp
                        },
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    )
                    Spacer(Modifier.height(if (compactLandscape) 4.dp else 8.dp))
                    Text(
                        "${albumCountLabel(library.albums.size)} · ${songCountLabelSite(totalSongs)}$span",
                        color = p.fg.copy(alpha = 0.84f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(if (compactLandscape) 10.dp else 18.dp))

                    val primary = "Lecture aléatoire"
                    val shuffleAlbums = "Mélanger les albums"
                    val inOrder = "Écouter dans l’ordre"
                    val allLyrics = if (wide) "Télécharger toutes les paroles" else "Toutes les paroles"

                    if (wide) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SiteButton(primary, onShuffleAll, icon = Icons.Filled.Shuffle, primary = true)
                            SiteButton(shuffleAlbums, onShuffleAlbums, icon = Icons.Filled.Album)
                            SiteButton(inOrder, onPlayAllInOrder, icon = Icons.Filled.PlayArrow)
                            SiteButton(allLyrics, onDownloadAllLyrics, icon = Icons.Filled.Download)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SiteButton(primary, onShuffleAll, Modifier.weight(1f), icon = Icons.Filled.Shuffle, primary = true)
                                SiteButton(shuffleAlbums, onShuffleAlbums, Modifier.weight(1f), icon = Icons.Filled.Album)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SiteButton(inOrder, onPlayAllInOrder, Modifier.weight(1f), icon = Icons.Filled.PlayArrow)
                                SiteButton(allLyrics, onDownloadAllLyrics, Modifier.weight(1f), icon = Icons.Filled.Download)
                            }
                        }
                    }
                    if (!compactLandscape) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            "L’intégralité des paroles de Matoub Lounès en un seul endroit : tous ses albums et leurs chansons, " +
                                "avec les paroles en kabyle et leur synchronisation pour suivre chaque chanson. Tout s’écoute " +
                                "directement dans le lecteur, sans compte ; les paroles s’exportent en fichier ou se consultent hors ligne.",
                            color = p.fg,
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        )
                    }
                    Spacer(Modifier.height(if (compactLandscape) 4.dp else 10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextLink("Découvrir la biographie de Matoub Lounès", onOpenArtist)
                        Text("·", color = p.muted, fontSize = 14.sp)
                        TextLink("Toutes les chansons", onOpenAllSongs)
                        Text("·", color = p.muted, fontSize = 14.sp)
                        TextLink("Ma bibliothèque", onOpenLibrary)
                    }
                }
            }

            item(key = "sortbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 14.dp, top = 18.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeading("Albums")
                    SortDropdown(
                        options = ALBUM_SORTS,
                        selected = albumSort,
                        onSelect = onAlbumSort,
                        compact = !wide,
                    )
                }
            }

            items(sorted.chunked(columns).size, key = { "row-$it" }) { rowIndex ->
                val chunk = sorted.chunked(columns)[rowIndex]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    chunk.forEach { album ->
                        AlbumCard(
                            album = album,
                            library = library,
                            onClick = { onOpenAlbum(album.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - chunk.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit) {
    val p = LocalAppColors.current
    Text(
        text = text,
        color = p.accentText,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(vertical = 2.dp),
    )
}

fun sortAlbums(albums: List<Album>, sort: String): List<Album> = when (sort) {
    "year-desc" -> albums.sortedWith(compareByDescending<Album> { it.year }.thenBy { it.id })
    "title" -> albums.sortedWith(
        compareBy<Album> { Library.songAlphaKey(it.title) }.thenBy { it.title }.thenBy { it.id },
    )
    "songs" -> albums.sortedWith(compareByDescending<Album> { it.songIds.size }.thenBy { it.id })
    else -> albums.sortedWith(compareBy<Album> { it.year }.thenBy { it.id })
}
