package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.MatoubApplication
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.Playlist
import io.github.rayanekch.matoub.play.AudioCache
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun SheetHeader(
    title: String,
    icon: ImageVector,
    subtitle: String?,
    onClose: () -> Unit,
) {
    val p = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = p.fg,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = p.muted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = p.muted, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Theme picker, matching the site's palette menu: each option shows the palette's colours and
 * applies immediately. The default theme uses the empty id, exactly like the site's data-theme="".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    themeId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.panel,
        contentColor = p.fg,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            SheetHeader(
                title = "Thème",
                icon = Icons.Filled.Palette,
                subtitle = "Choisissez une palette ; elle s’applique tout de suite.",
                onClose = onDismiss,
            )
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 470.dp)) {
                items(SitePalettes, key = { it.id.ifBlank { "default" } }) { palette ->
                    val selected = palette.id == themeId
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(shape)
                            .background(if (selected) p.elev else Color.Transparent)
                            .border(1.dp, if (selected) p.accent else p.line, shape)
                            .clickable(role = Role.Button) { onSelect(palette.id) }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(palette.bg, palette.panel, palette.elev, palette.accent).forEach { color ->
                                Box(
                                    Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(1.dp, p.fg.copy(alpha = 0.24f), CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = palette.label,
                                color = p.fg,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (palette.id.isNotBlank()) {
                                Text(
                                    text = palette.id,
                                    color = p.muted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "Thème actuel",
                                tint = p.accentText,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The queue panel: tap a row to jump, reorder with the arrows, remove, save as playlist, clear. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    library: Library,
    queue: List<Int>,
    currentSongId: Int?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onClear: () -> Unit,
    onSaveAsPlaylist: (String) -> Unit,
) {
    val p = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var savePrompt by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val defaultName = remember {
        "File d’attente · " + DateFormat.getDateInstance(DateFormat.SHORT, Locale.FRANCE).format(Date())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.panel,
        contentColor = p.fg,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            SheetHeader(
                title = "File d’attente",
                icon = Icons.Filled.QueueMusic,
                subtitle = if (queue.isEmpty()) {
                    "La lecture s’arrête ici pour l’instant."
                } else {
                    "${songCountLabelSite(queue.size)} · ${if (isPlaying) "en lecture" else "en pause"}"
                },
                onClose = onDismiss,
            )
            if (queue.isEmpty()) {
                Text(
                    text = "La file d’attente est vide. Lancez un album, une playlist ou une chanson pour la remplir.",
                    color = p.muted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallToolButton(
                        text = "Enregistrer en playlist",
                        onClick = { savePrompt = true },
                        icon = Icons.Filled.PlaylistAdd,
                    )
                    SmallToolButton(
                        text = "Vider",
                        onClick = { confirmClear = true },
                        icon = Icons.Filled.Delete,
                        danger = true,
                    )
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 410.dp)) {
                    itemsIndexed(queue, key = { _, id -> "q-$id" }) { index, id ->
                        val song = library.songById[id]
                        if (song != null) {
                            val album = library.albumById[song.albumId]
                            val current = id == currentSongId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (current) p.activeLineBg else Color.Transparent)
                                    .clickable(role = Role.Button) { onJump(index) }
                                    .padding(start = 6.dp, end = 2.dp, top = 3.dp, bottom = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.width(26.dp), contentAlignment = Alignment.CenterStart) {
                                    if (current) {
                                        if (isPlaying) {
                                            EqualizerBars(true, Modifier.size(15.dp))
                                        } else {
                                            Icon(
                                                Icons.Filled.PlayArrow,
                                                contentDescription = "En cours",
                                                tint = p.accentText,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "${index + 1}",
                                            color = p.muted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f).padding(end = 4.dp)) {
                                    Text(
                                        text = song.title,
                                        color = if (current) p.accentText else p.fg,
                                        fontSize = 14.sp,
                                        fontWeight = if (current) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            album?.title?.takeIf { it.isNotBlank() }?.let { append(it) }
                                            if (album != null && album.year > 0) append(" · ${album.year}")
                                            append(" · ${fmtTimeSec(song.durationSec)}")
                                        },
                                        color = p.muted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                RoundIconButton(
                                    icon = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Monter dans la file",
                                    onClick = { onMove(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(32.dp),
                                    iconSize = 19.dp,
                                )
                                RoundIconButton(
                                    icon = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Descendre dans la file",
                                    onClick = { onMove(index, index + 1) },
                                    enabled = index < queue.lastIndex,
                                    modifier = Modifier.size(32.dp),
                                    iconSize = 19.dp,
                                )
                                RoundIconButton(
                                    icon = Icons.Filled.Close,
                                    contentDescription = "Retirer de la file",
                                    onClick = { onRemove(index) },
                                    enabled = !current,
                                    modifier = Modifier.size(32.dp),
                                    iconSize = 17.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (savePrompt) {
        NamePromptDialog(
            title = "Enregistrer la file d’attente",
            initial = defaultName,
            confirmLabel = "Enregistrer",
            placeholder = "Nom de la playlist",
            onConfirm = onSaveAsPlaylist,
            onDismiss = { savePrompt = false },
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = "Vider la file d’attente",
            message = "Toutes les chansons seront retirées de la file d’attente et la lecture s’arrêtera.",
            confirmLabel = "Vider",
            onConfirm = onClear,
            onDismiss = { confirmClear = false },
        )
    }
}

/** "Ajouter à une playlist": toggle membership or create a playlist and add the song. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistPickerSheet(
    library: Library,
    playlists: List<Playlist>,
    songId: Int,
    onDismiss: () -> Unit,
    onTogglePlaylist: (Playlist) -> Unit,
    onCreateAndAdd: (String) -> Unit,
) {
    val song = library.songById[songId] ?: return
    val p = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newName by rememberSaveable(songId) { mutableStateOf("") }
    val submit: () -> Unit = {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            onCreateAndAdd(clean)
            newName = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.panel,
        contentColor = p.fg,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            SheetHeader(
                title = "Ajouter à une playlist",
                icon = Icons.Filled.PlaylistAdd,
                subtitle = null,
                onClose = onDismiss,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.elev)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Lyrics, contentDescription = null, tint = p.accentText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = song.title,
                    color = p.fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            if (playlists.isEmpty()) {
                Text(
                    text = "Aucune playlist pour l’instant. Créez-en une ci-dessous.",
                    color = p.muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 270.dp)) {
                    items(playlists, key = { "pk-${it.id}" }) { pl ->
                        val has = songId in pl.songIds
                        val shape = RoundedCornerShape(8.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(shape)
                                .background(if (has) p.activeLineBg else Color.Transparent)
                                .clickable(role = Role.Button) { onTogglePlaylist(pl) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (has) p.accent else p.elev)
                                    .border(1.dp, if (has) p.accent else p.fg.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (has) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = if (has) p.onAccent else p.muted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = pl.name,
                                color = p.fg,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = songCountLabelSite(pl.songIds.size),
                                color = p.muted,
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SiteTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "Nouvelle playlist…",
                    modifier = Modifier.weight(1f),
                    onSubmit = submit,
                )
                SiteButton(
                    text = "Créer et ajouter",
                    onClick = submit,
                    primary = true,
                    enabled = newName.trim().isNotEmpty(),
                )
            }
        }
    }
}

private fun fmtCacheBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f Go", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.0f Mo", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.0f Ko", bytes / 1024.0)
    else -> "$bytes o"
}

@Composable
private fun CacheRow(
    icon: ImageVector,
    title: String,
    detail: String,
    enabled: Boolean,
    onClear: () -> Unit,
) {
    val p = LocalAppColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(p.elev)
            .border(1.dp, p.line, shape)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(p.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = p.accentText, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = p.fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                color = p.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        SiteButton(
            text = "Vider",
            onClick = onClear,
            enabled = enabled,
        )
    }
}

/**
 * Offline cache manager: audio streamed once is kept on disk (LRU, 1.5 GB) and
 * every album cover is stored in the artwork disk cache so both work offline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineCacheSheet(
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalAppColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var audioBytes by remember { mutableLongStateOf(AudioCache.sizeBytes(context)) }
    var artworkBytes by remember { mutableLongStateOf(MatoubApplication.artworkCacheSize(context)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.panel,
        contentColor = p.fg,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 22.dp)) {
            SheetHeader(
                title = "Cache hors ligne",
                icon = Icons.Filled.CloudDownload,
                subtitle = "Les chansons écoutées et les pochettes sont conservées sur l’appareil pour être disponibles sans connexion.",
                onClose = onDismiss,
            )
            Spacer(Modifier.height(4.dp))
            CacheRow(
                icon = Icons.Filled.MusicNote,
                title = "Audio",
                detail = "${fmtCacheBytes(audioBytes)} utilisés · jusqu’à 1,5 Go",
                enabled = audioBytes > 0,
            ) {
                val freed = AudioCache.clear(context)
                audioBytes = AudioCache.sizeBytes(context)
                onToast(
                    if (freed > 0) "Cache audio vidé (${fmtCacheBytes(freed)})."
                    else "Cache audio vidé.",
                )
            }
            CacheRow(
                icon = Icons.Filled.Palette,
                title = "Pochettes",
                detail = "${fmtCacheBytes(artworkBytes)} utilisés · jusqu’à 256 Mo",
                enabled = artworkBytes > 0,
            ) {
                val freed = MatoubApplication.clearArtworkCache(context)
                artworkBytes = MatoubApplication.artworkCacheSize(context)
                onToast(
                    if (freed > 0) "Cache des pochettes vidé (${fmtCacheBytes(freed)})."
                    else "Cache des pochettes vidé.",
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Le morceau en cours de lecture n’est pas supprimé. Les pochettes se rechargent automatiquement dès qu’une connexion est disponible.",
                color = p.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}
