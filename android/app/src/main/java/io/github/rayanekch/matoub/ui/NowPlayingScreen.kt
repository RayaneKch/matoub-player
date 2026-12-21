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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.Song
import io.github.rayanekch.matoub.play.PlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    vm: PlayerViewModel,
    onBack: () -> Unit,
    onOpenAlbum: (Int) -> Unit,
) {
    val library = vm.library.collectAsState().value ?: return
    val songId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val shuffle by vm.shuffle.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val queue by vm.queue.collectAsState()
    val sleepLabel by vm.sleepLabel.collectAsState()
    val sleepRemaining by vm.sleepRemainingMs.collectAsState()
    val sleepAtEnd by vm.sleepAtTrackEnd.collectAsState()

    var syncedMode by rememberSaveable { mutableStateOf(vm.syncedLyrics) }
    var lyricsScale by rememberSaveable { mutableFloatStateOf(vm.lyricsScale) }
    var showQueue by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<Float?>(null) }

    val song = songId?.let { library.songById[it] }
    val album = song?.let { library.albumById[it.albumId] }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        val coverSize = minOf(maxWidth * 0.56f, maxHeight * 0.27f, 232.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Réduire",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "EN LECTURE",
                        color = Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = album?.title ?: "",
                        color = TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showTimer = true }) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = "Minuteur de sommeil",
                        tint = if (sleepLabel != null) Accent else Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                }
                IconButton(onClick = { showQueue = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "File de lecture",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            if (song == null || album == null) {
                EmptyState(
                    title = "Aucune lecture en cours",
                    subtitle = "Choisissez un titre dans la discographie pour commencer.",
                )
                return@Column
            }

            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Cover(
                    url = album.cover,
                    modifier = Modifier.size(coverSize),
                    cornerRadius = 14.dp,
                    contentDescription = "Pochette de ${album.title}",
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(album.title)
                            append(" · ")
                            append(album.year)
                            if (song.volume.isNotBlank()) {
                                append(" · ")
                                append(song.volume)
                            }
                        },
                        color = TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenAlbum(album.id) },
                    )
                }
                IconButton(onClick = { vm.toggleFavorite(song.id) }) {
                    Icon(
                        imageVector = if (song.id in favorites) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (song.id in favorites) "Retirer des favoris" else "Ajouter aux favoris",
                        tint = if (song.id in favorites) Accent else Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            val durationForSlider = durationMs.coerceAtLeast(1L)
            val dragValue = dragging
            val fraction = ((dragValue?.let { it * durationForSlider } ?: positionMs.toFloat()) / durationForSlider)
                .coerceIn(0f, 1f)
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Slider(
                    value = fraction,
                    onValueChange = { dragging = it },
                    onValueChangeFinished = {
                        val target = dragging
                        if (target != null && durationMs > 0) vm.seekTo((target.coerceIn(0f, 1f) * durationMs).toLong())
                        dragging = null
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Accent,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Color(0xFF3A3A3A),
                    ),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = fmtTime(if (dragValue != null) (dragValue * durationMs).toLong() else positionMs),
                        color = TextMuted,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = fmtTime(durationMs),
                        color = TextMuted,
                        fontSize = 11.sp,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(onClick = { vm.toggleShuffle() }) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = if (shuffle) "Désactiver l'aléatoire" else "Activer l'aléatoire",
                        tint = if (shuffle) Accent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp),
                    )
                }
                IconButton(onClick = { vm.previous() }, modifier = Modifier.size(52.dp)) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Titre précédent",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Accent)
                        .clickable { vm.togglePlayPause() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Color.Black,
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Lecture",
                            tint = Color.Black,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                IconButton(onClick = { vm.next() }, modifier = Modifier.size(52.dp)) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Titre suivant",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = { vm.cycleRepeatMode() }) {
                    Icon(
                        imageVector = if (repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = when (repeatMode) {
                            androidx.media3.common.Player.REPEAT_MODE_ALL -> "Répéter la file"
                            androidx.media3.common.Player.REPEAT_MODE_ONE -> "Répéter le titre"
                            else -> "Répétition désactivée"
                        },
                        tint = if (repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) Accent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Paroles",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                if (!song.instrumental && song.lyricLines.isNotEmpty()) {
                    if (song.synced.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurfaceRaised)
                                .clickable {
                                    syncedMode = !syncedMode
                                    vm.syncedLyrics = syncedMode
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (syncedMode) "Synchro" else "Texte",
                                color = Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    IconButton(
                        onClick = {
                            lyricsScale = (lyricsScale - 0.1f).coerceIn(0.85f, 1.35f)
                            vm.lyricsScale = lyricsScale
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Text("A−", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = {
                            lyricsScale = (lyricsScale + 0.1f).coerceIn(0.85f, 1.35f)
                            vm.lyricsScale = lyricsScale
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Text("A+", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    song.instrumental || song.lyricLines.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = Accent,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (song.instrumental) "Instrumental" else "Paroles indisponibles",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (song.instrumental) "Pas de paroles pour ce titre." else "Ce titre n'a pas encore de paroles.",
                                color = TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    syncedMode && song.synced.isNotEmpty() -> {
                        SyncedLyrics(
                            song = song,
                            positionMs = positionMs,
                            scale = lyricsScale,
                            onSeek = { vm.seekTo(it) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    else -> {
                        PlainLyrics(
                            song = song,
                            scale = lyricsScale,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            containerColor = SurfaceRaised,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            QueueSheet(
                library = library,
                queue = queue,
                currentSongId = songId,
                onJump = { index ->
                    vm.jumpToQueue(index)
                    showQueue = false
                },
                onRemove = { index -> vm.removeFromQueue(index) },
            )
        }
    }

    if (showTimer) {
        AlertDialog(
            onDismissRequest = { showTimer = false },
            containerColor = SurfaceRaised,
            title = {
                Text("Minuteur de sommeil", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    val activeLabel = sleepLabel
                    Text(
                        text = when {
                            activeLabel == null -> "Arrêter la lecture automatiquement."
                            sleepAtEnd -> "Actif : fin du morceau en cours."
                            else -> "Actif : $activeLabel (${fmtTime(sleepRemaining)} restantes)."
                        },
                        color = TextMuted,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        TimerOption("$minutes minutes") {
                            vm.setSleepTimer(minutes)
                            showTimer = false
                        }
                    }
                    TimerOption("Fin du morceau") {
                        vm.setSleepAtTrackEnd()
                        showTimer = false
                    }
                    if (activeLabel != null) {
                        TimerOption("Désactiver le minuteur", accent = true) {
                            vm.cancelSleepTimer()
                            showTimer = false
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimer = false }) {
                    Text("Fermer", color = Accent)
                }
            },
        )
    }
}

@Composable
private fun TimerOption(label: String, accent: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Timer,
            contentDescription = null,
            tint = if (accent) Accent else TextMuted,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = if (accent) Accent else Color.White,
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun SyncedLyrics(
    song: Song,
    positionMs: Long,
    scale: Float,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = song.synced
    val currentIndex = remember(song.id, positionMs) {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        idx
    }
    val listState = remember(song.id) { LazyListState() }
    LaunchedEffect(currentIndex, song.id) {
        if (currentIndex >= 0) {
            listState.animateScrollToItem((currentIndex - 2).coerceAtLeast(0))
        } else {
            listState.scrollToItem(0)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(lines, key = { idx, line -> "$idx-${line.timeMs}" }) { i, line ->
            val active = i == currentIndex
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = line.text.ifBlank { "♪" },
                    color = if (active) Accent else Color.White.copy(alpha = 0.62f),
                    fontSize = (if (active) 20.sp else 16.sp) * scale,
                    lineHeight = (if (active) 26.sp else 22.sp) * scale,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSeek(line.timeMs) }
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                )
                val next = lines.getOrNull(i + 1)
                if (active && next != null && next.timeMs - line.timeMs >= 8000L) {
                    val gap = next.timeMs - line.timeMs
                    val elapsed = (positionMs - line.timeMs).coerceIn(0L, gap)
                    val fraction = if (gap > 0) elapsed.toFloat() / gap.toFloat() else 0f
                    val remaining = ((gap - elapsed) / 1000L).coerceAtLeast(0L)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF2E2E2E)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(Accent.copy(alpha = 0.8f)),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(text = "${remaining}s", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlainLyrics(song: Song, scale: Float, modifier: Modifier = Modifier) {
    val scroll = remember(song.id) { androidx.compose.foundation.ScrollState(0) }
    Column(
        modifier = modifier
            .verticalScroll(scroll)
            .padding(horizontal = 26.dp, vertical = 12.dp),
    ) {
        Text(
            text = song.lyrics.trim(),
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 16.sp * scale,
            lineHeight = 25.sp * scale,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QueueSheet(
    library: Library,
    queue: List<Int>,
    currentSongId: Int?,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "File de lecture",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = songCountLabel(queue.size),
                color = TextMuted,
                fontSize = 12.sp,
            )
        }
        if (queue.isEmpty()) {
            Text(
                text = "La file est vide.",
                color = TextMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                itemsIndexed(queue, key = { idx, id -> "$idx-$id" }) { index, id ->
                    val song = library.songById[id] ?: return@itemsIndexed
                    val album = library.albumById[song.albumId]
                    val current = id == currentSongId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJump(index) }
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Cover(url = album?.cover, modifier = Modifier.size(42.dp), cornerRadius = 6.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = if (current) Accent else Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = album?.title ?: "",
                                color = TextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (current) {
                            Text(
                                text = "En cours",
                                color = Accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                        } else {
                            IconButton(onClick = { onRemove(index) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Retirer de la file",
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
