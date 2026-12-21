package io.github.rayanekch.matoub.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.rayanekch.matoub.data.Album
import io.github.rayanekch.matoub.data.Exports
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.LyricLine
import io.github.rayanekch.matoub.data.Song
import io.github.rayanekch.matoub.play.PlayerViewModel
import java.util.Locale
import kotlin.math.abs
import androidx.media3.common.Player

private fun fmtOffset(sec: Float): String =
    (if (sec > 0f) "+" else "") + String.format(Locale.US, "%.2f", sec) + "s"

private fun lyricAlignment(align: String): TextAlign = when (align) {
    "center" -> TextAlign.Center
    "right" -> TextAlign.End
    else -> TextAlign.Start
}

@Composable
fun NowPlayingScreen(
    vm: PlayerViewModel,
    library: Library,
    songId: Int,
    startWithLyrics: Boolean = false,
    onBack: () -> Unit,
    onOpenAlbum: (Int) -> Unit,
    onOpenPlaylistPicker: (Int) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCache: () -> Unit,
    onSaveFile: (SaveFile) -> Unit,
    onToast: (String) -> Unit,
) {
    val song = library.songById[songId] ?: return
    val album = library.albumById[song.albumId]
    val palette = LocalAppColors.current
    val context = LocalContext.current

    val currentSongId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val shuffle by vm.shuffle.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val queue by vm.queue.collectAsState()
    val syncedPref by vm.syncedLyrics.collectAsState()
    val lyricsScale by vm.lyricsScale.collectAsState()
    val lyricAlign by vm.lyricAlign.collectAsState()
    val lyricOffsetSec by vm.lyricOffsetSec.collectAsState()
    val autoScroll by vm.autoScroll.collectAsState()

    val isCurrent = currentSongId == song.id
    val hasSync = song.synced.isNotEmpty()
    val hasLyrics = song.hasLyrics
    val isFavorite = song.id in favorites
    val viewMode = if (hasSync && syncedPref) "synced" else "plain"
    val slug = Exports.slugNameFor(song.slug.ifBlank { song.title })
    val albumTitle = album?.title ?: ""
    val albumYear = album?.year ?: 0

    // Two pages, like Retro Music / Namida: the player, and the lyrics page.
    var page by rememberSaveable(songId) { mutableStateOf(if (startWithLyrics) 1 else 0) }
    var quoting by remember(songId) { mutableStateOf(false) }
    val selected = remember(songId) { mutableStateListOf<Int>() }
    var quoteOpen by remember(songId) { mutableStateOf(false) }
    var fullscreen by remember(songId) { mutableStateOf(false) }
    var showSettings by rememberSaveable(songId) { mutableStateOf(false) }
    var menuOpen by remember(songId) { mutableStateOf(false) }
    var lyricsMenuOpen by remember(songId) { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    val setQuoting: (Boolean) -> Unit = { on ->
        quoting = on
        if (!on) selected.clear()
    }

    BackHandler(enabled = page == 1) {
        if (quoting) setQuoting(false) else page = 0
    }

    val durMs = if (isCurrent && durationMs > 0) durationMs else song.durationSec * 1000L
    val effPos = positionMs + (lyricOffsetSec * 1000).toLong()
    val activeIndex: Int = if (!isCurrent || !hasSync) -1 else {
        if (viewMode == "synced" || fullscreen) {
            song.synced.indexOfLast { it.timeMs <= effPos }
        } else -1
    }
    val shownPos = if (isCurrent) positionMs else 0L
    val shownDur = if (isCurrent && durationMs > 0) durationMs else song.durationSec * 1000L
    val progress = if (shownDur > 0) (shownPos.toFloat() / shownDur.toFloat()).coerceIn(0f, 1f) else 0f

    val playSong = {
        if (isCurrent) vm.togglePlayPause()
        else vm.playSong(song.id, album?.songIds ?: listOf(song.id))
    }

    val share = {
        val t = if (isCurrent && positionMs > 2000) positionMs / 1000 else 0
        val url = Exports.siteUrl(song) + (if (t > 0) "?t=$t" else "")
        val title = song.title + (if (albumTitle.isNotBlank()) " · $albumTitle" else "")
        shareUrl(context, "Partager la chanson", url, title)
    }

    val copyLyrics = {
        val body = Exports.plainLyrics(song)
        val text = buildString {
            append(song.title)
            if (albumTitle.isNotBlank()) append(" · ").append(albumTitle)
            if (albumYear > 0) append(" · ").append(albumYear)
            append("\n\n").append(body)
        }
        copyToClipboard(context, "Paroles de ${song.title}", text)
        onToast("Paroles copiées.")
    }

    val saveTxt = {
        onSaveFile(
            SaveFile(
                filename = "$slug.txt",
                mime = "text/plain",
                bytes = Exports.lyricsTextFor(song, album).toByteArray(Charsets.UTF_8),
                successMessage = "Paroles enregistrées ($slug.txt).",
            ),
        )
    }

    val saveLrc = {
        onSaveFile(
            SaveFile(
                filename = "$slug.lrc",
                mime = "text/plain",
                bytes = Exports.lrc(song, album).toByteArray(Charsets.UTF_8),
                successMessage = "Paroles synchronisées enregistrées ($slug.lrc).",
            ),
        )
    }

    val statusLabel = when {
        isCurrent && isPlaying -> "EN LECTURE"
        isCurrent -> "EN PAUSE"
        else -> "LECTEUR"
    }

    val anchorPx = with(LocalDensity.current) { 68.dp.roundToPx() }
    val dismissPx = with(LocalDensity.current) { 110.dp.toPx() }
    val swipePx = with(LocalDensity.current) { 90.dp.toPx() }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.panel, palette.bg, palette.bg)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.29f),
                        radius = size.width * 0.80f,
                    ),
                )
            },
    ) {
        val wide = maxWidth >= 700.dp
        val compactLandscape = maxHeight < 500.dp && maxWidth > maxHeight
        val coverSize = (if (compactLandscape) {
            (maxHeight * 0.58f).coerceIn(108.dp, 240.dp)
        } else {
            minOf(
                maxWidth - if (wide) 260.dp else 48.dp,
                maxHeight * (if (maxHeight < 700.dp) 0.34f else 0.42f),
            ).coerceAtLeast(140.dp)
        })
        val lineSize: TextUnit = ((if (wide) 26f else 21f) * lyricsScale).sp
        val listState = rememberLazyListState()

        // ---- blurred cover backdrop ------------------------------------------
        // API 31+ uses a real Gaussian blur; older devices upscale a tiny
        // request (128 px) with bilinear filtering, which reads as a soft blur.
        // Both requests hit Coil's disk cache, so the backdrop works offline.
        val backdropUrl = album?.cover
        if (!backdropUrl.isNullOrBlank()) {
            val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(backdropUrl)
                    .size(128)
                    .crossfade(350)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier
                    .matchParentSize()
                    .then(if (canBlur) Modifier.blur(58.dp, BlurredEdgeTreatment.Unbounded) else Modifier)
                    .alpha(if (canBlur) 0.78f else 0.5f),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to palette.bg.copy(alpha = 0.42f),
                            0.38f to palette.bg.copy(alpha = 0.62f),
                            0.70f to palette.bg.copy(alpha = 0.86f),
                            1.0f to palette.bg.copy(alpha = 0.97f),
                        ),
                    ),
            )
        }

        // Karaoke-style auto-scroll keeps the active line around the middle.
        LaunchedEffect(activeIndex, autoScroll, isPlaying, viewMode, showSettings, page, quoting, fullscreen) {
            if (page != 1 || fullscreen || quoting || !isCurrent || !isPlaying || !autoScroll) return@LaunchedEffect
            if (viewMode != "synced" || activeIndex < 0) return@LaunchedEffect
            val viewport = listState.layoutInfo.viewportSize.height
            if (viewport > 0) listState.animateScrollToItem(activeIndex, -(viewport / 2) + anchorPx)
        }

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(200))) togetherWith
                        fadeOut(tween(160))
                } else {
                    fadeIn(tween(200)) togetherWith
                        (slideOutVertically(tween(260)) { it / 2 } + fadeOut(tween(160)))
                }
            },
            label = "np-pages",
            modifier = Modifier.fillMaxSize(),
        ) { currentPage ->
            if (currentPage == 0) {
                // ================= PLAYER PAGE =====================================
                Column(
                    Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .graphicsLayer {
                            translationX = dragX
                            translationY = dragY
                            alpha = if (dragging) {
                                (1f - (abs(dragX) + abs(dragY)) / 1800f).coerceIn(0.55f, 1f)
                            } else {
                                1f
                            }
                        }
                        .pointerInput(songId, hasLyrics) {
                            detectDragGestures(
                                onDragStart = { dragging = true },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragX += amount.x
                                    dragY += amount.y
                                },
                                onDragEnd = {
                                    val dx = dragX
                                    val dy = dragY
                                    dragX = 0f
                                    dragY = 0f
                                    dragging = false
                                    val horizontal = abs(dx) > abs(dy) * 1.15f && abs(dx) > swipePx
                                    when {
                                        horizontal -> if (dx < 0f) vm.next() else vm.previous()
                                        dy > dismissPx && abs(dy) >= abs(dx) -> onBack()
                                        dy < -dismissPx && abs(dy) >= abs(dx) && hasLyrics -> page = 1
                                    }
                                },
                                onDragCancel = {
                                    dragX = 0f
                                    dragY = 0f
                                    dragging = false
                                },
                            )
                        },
                ) {
                    // ---- top bar --------------------------------------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Réduire le lecteur",
                                tint = palette.fg,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = statusLabel,
                                color = palette.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                            )
                            Text(
                                text = albumTitle.ifBlank { "Matoub Lounès" },
                                color = palette.fg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Plus d’options",
                                    tint = palette.fg,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = palette.elev) {
                                SiteMenuItem("File d’attente", Icons.Filled.QueueMusic) {
                                    menuOpen = false
                                    onOpenQueue()
                                }
                                SiteMenuItem("Ajouter à une playlist", Icons.Filled.PlaylistAdd) {
                                    menuOpen = false
                                    onOpenPlaylistPicker(song.id)
                                }
                                SiteMenuItem("Partager", Icons.Filled.Share) {
                                    menuOpen = false
                                    share()
                                }
                                if (hasSync) {
                                    SiteMenuItem("Citer des lignes", Icons.Filled.FormatQuote) {
                                        menuOpen = false
                                        quoting = true
                                        page = 1
                                    }
                                }
                                if (hasLyrics) {
                                    SiteMenuItem("Copier les paroles", Icons.Filled.ContentCopy) {
                                        menuOpen = false
                                        copyLyrics()
                                    }
                                    SiteMenuItem("Paroles (.txt)", Icons.Filled.Download) {
                                        menuOpen = false
                                        saveTxt()
                                    }
                                }
                                if (hasSync) {
                                    SiteMenuItem("Paroles synchronisées (.lrc)", Icons.Filled.Download) {
                                        menuOpen = false
                                        saveLrc()
                                    }
                                }
                                if (album != null && album.archive.isNotBlank()) {
                                    SiteMenuItem("Internet Archive", Icons.Filled.OpenInNew) {
                                        menuOpen = false
                                        openUrl(context, album.archive)
                                    }
                                }
                            }
                        }
                    }

                    // ---- center block: portrait stack / landscape two-pane --------
                    val coverShape = RoundedCornerShape(22.dp)
                    val coverBlock: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .size(coverSize)
                                .shadow(if (palette.isLight) 12.dp else 22.dp, coverShape, clip = false)
                                .clip(coverShape)
                                .background(palette.elev)
                                .border(1.dp, palette.fg.copy(alpha = 0.07f), coverShape)
                                .then(
                                    if (album != null) {
                                        Modifier.clickable(role = Role.Button) { onOpenAlbum(album.id) }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Cover(
                                url = album?.cover,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 22.dp,
                                contentDescription = if (album != null) "Pochette de l’album ${album.title}" else null,
                                glyphSize = 56.sp,
                            )
                        }
                    }
                    val metaLine = buildList {
                        add("Matoub Lounès")
                        if (albumTitle.isNotBlank()) add(albumTitle)
                        if (albumYear > 0) add(albumYear.toString())
                    }.joinToString(" · ")
                    val controlsBlock: @Composable (Modifier) -> Unit = { mod ->
                        Column(modifier = mod, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = song.title,
                                color = palette.fg,
                                fontSize = if (compactLandscape) 20.sp else if (wide) 30.sp else 23.sp,
                                lineHeight = if (compactLandscape) 24.sp else if (wide) 34.sp else 27.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.4).sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = metaLine,
                                color = palette.muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(if (compactLandscape) 6.dp else if (wide) 18.dp else 10.dp))

                            // ---- seek bar with elapsed / total underneath --------
                            SiteSlider(
                                value = progress,
                                onValueChange = { fraction ->
                                    if (isCurrent && durMs > 0) vm.seekTo((fraction * durMs).toLong())
                                },
                                enabled = isCurrent && durMs > 0,
                                thumbColor = palette.accent,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                                Text(
                                    text = fmtTime(shownPos),
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = fmtTime(shownDur),
                                    color = palette.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Spacer(Modifier.height(if (compactLandscape) 2.dp else if (wide) 14.dp else 4.dp))

                            // ---- transport row -----------------------------------
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(contentAlignment = Alignment.BottomCenter) {
                                    RoundIconButton(
                                        icon = Icons.Filled.Shuffle,
                                        contentDescription = "Aléatoire",
                                        onClick = { vm.toggleShuffle() },
                                        tint = if (shuffle) palette.accentText else palette.muted,
                                        modifier = Modifier.size(46.dp),
                                        iconSize = 22.dp,
                                    )
                                    if (shuffle) {
                                        Box(Modifier.padding(bottom = 4.dp).size(4.dp).clip(CircleShape).background(palette.accent))
                                    }
                                }
                                RoundIconButton(
                                    icon = Icons.Filled.SkipPrevious,
                                    contentDescription = "Précédent",
                                    onClick = { vm.previous() },
                                    tint = palette.fg,
                                    modifier = Modifier.size(if (compactLandscape) 48.dp else 54.dp),
                                    iconSize = if (compactLandscape) 30.dp else 34.dp,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(if (compactLandscape) 60.dp else if (wide) 80.dp else 72.dp)
                                        .shadow(if (palette.isLight) 8.dp else 14.dp, CircleShape, clip = false)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                        .clickable(role = Role.Button, onClick = playSong),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isCurrent && isBuffering) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = palette.onAccent,
                                            strokeWidth = 2.5.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isCurrent && isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isCurrent && isPlaying) "Pause" else "Lecture",
                                            tint = palette.onAccent,
                                            modifier = Modifier.size(if (compactLandscape) 32.dp else if (wide) 42.dp else 38.dp),
                                        )
                                    }
                                }
                                RoundIconButton(
                                    icon = Icons.Filled.SkipNext,
                                    contentDescription = "Suivant",
                                    onClick = { vm.next() },
                                    tint = palette.fg,
                                    modifier = Modifier.size(if (compactLandscape) 48.dp else 54.dp),
                                    iconSize = if (compactLandscape) 30.dp else 34.dp,
                                )
                                Box(contentAlignment = Alignment.BottomCenter) {
                                    RoundIconButton(
                                        icon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                        contentDescription = "Répétition",
                                        onClick = { vm.cycleRepeatMode() },
                                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) palette.accentText else palette.muted,
                                        modifier = Modifier.size(46.dp),
                                        iconSize = 22.dp,
                                    )
                                    if (repeatMode != Player.REPEAT_MODE_OFF) {
                                        Box(Modifier.padding(bottom = 4.dp).size(4.dp).clip(CircleShape).background(palette.accent))
                                    }
                                }
                            }
                        }
                    }
                    if (compactLandscape) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            coverBlock()
                            Spacer(Modifier.width(28.dp))
                            controlsBlock(Modifier.weight(1f))
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = if (wide) 44.dp else 22.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            coverBlock()
                            Spacer(Modifier.height(if (wide) 24.dp else 18.dp))
                            controlsBlock(Modifier.fillMaxWidth())
                        }
                    }

                    // ---- bottom action bar (Retro Music style) ---------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerAction(
                            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            label = "Favori",
                            tint = if (isFavorite) palette.accent else palette.fg.copy(alpha = 0.8f),
                            active = isFavorite,
                            onClick = { vm.toggleFavorite(song.id) },
                            modifier = Modifier.weight(1f),
                        )
                        PlayerAction(
                            icon = Icons.Filled.Lyrics,
                            label = "Paroles",
                            tint = palette.accentText,
                            emphasized = true,
                            onClick = { page = 1 },
                            modifier = Modifier.weight(1f),
                        )
                        PlayerAction(
                            icon = Icons.Filled.QueueMusic,
                            label = "File",
                            tint = palette.fg.copy(alpha = 0.8f),
                            badge = queue.size,
                            onClick = onOpenQueue,
                            modifier = Modifier.weight(1f),
                        )
                        PlayerAction(
                            icon = Icons.Filled.PlaylistAdd,
                            label = "Playlist",
                            tint = palette.fg.copy(alpha = 0.8f),
                            onClick = { onOpenPlaylistPicker(song.id) },
                            modifier = Modifier.weight(1f),
                        )
                        PlayerAction(
                            icon = Icons.Filled.Share,
                            label = "Partager",
                            tint = palette.fg.copy(alpha = 0.8f),
                            onClick = share,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                // ================= LYRICS PAGE =====================================
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                setQuoting(false)
                                page = 0
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retour au lecteur",
                                tint = palette.fg,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "PAROLES",
                                color = palette.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                            )
                            Text(
                                text = song.title,
                                color = palette.fg,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box {
                            IconButton(onClick = { lyricsMenuOpen = true }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Plus d’options",
                                    tint = palette.fg,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            DropdownMenu(expanded = lyricsMenuOpen, onDismissRequest = { lyricsMenuOpen = false }, containerColor = palette.elev) {
                                if (hasLyrics) {
                                    SiteMenuItem("Copier les paroles", Icons.Filled.ContentCopy) {
                                        lyricsMenuOpen = false
                                        copyLyrics()
                                    }
                                    SiteMenuItem("Paroles (.txt)", Icons.Filled.Download) {
                                        lyricsMenuOpen = false
                                        saveTxt()
                                    }
                                }
                                if (hasSync) {
                                    SiteMenuItem("Paroles synchronisées (.lrc)", Icons.Filled.Download) {
                                        lyricsMenuOpen = false
                                        saveLrc()
                                    }
                                    SiteMenuItem("Citer des lignes", Icons.Filled.FormatQuote) {
                                        lyricsMenuOpen = false
                                        quoting = true
                                    }
                                }
                                SiteMenuItem("Partager", Icons.Filled.Share) {
                                    lyricsMenuOpen = false
                                    share()
                                }
                                if (album != null && album.archive.isNotBlank()) {
                                    SiteMenuItem("Internet Archive", Icons.Filled.OpenInNew) {
                                        lyricsMenuOpen = false
                                        openUrl(context, album.archive)
                                    }
                                }
                            }
                        }
                    }

                    // ---- tabs + lyric tools --------------------------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasSync) {
                            PillTab("Synchronisées", viewMode == "synced", { vm.setSyncedLyrics(true) })
                            Spacer(Modifier.width(6.dp))
                            PillTab("Texte", viewMode == "plain", { vm.setSyncedLyrics(false) })
                            Spacer(Modifier.weight(1f))
                            if (viewMode == "synced") {
                                RoundIconButton(
                                    icon = Icons.Filled.Tune,
                                    contentDescription = "Réglages des paroles",
                                    onClick = { showSettings = !showSettings },
                                    active = showSettings,
                                    modifier = Modifier.size(42.dp),
                                    iconSize = 20.dp,
                                )
                                RoundIconButton(
                                    icon = Icons.Filled.FormatQuote,
                                    contentDescription = "Citer des lignes",
                                    onClick = { setQuoting(!quoting) },
                                    active = quoting,
                                    modifier = Modifier.size(42.dp),
                                    iconSize = 20.dp,
                                )
                                RoundIconButton(
                                    icon = Icons.Filled.Fullscreen,
                                    contentDescription = "Paroles en plein écran",
                                    onClick = { fullscreen = true },
                                    modifier = Modifier.size(42.dp),
                                    iconSize = 20.dp,
                                )
                            }
                        } else {
                            Text(
                                text = "Paroles",
                                color = palette.fg,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (hasSync && viewMode == "synced" && showSettings) {
                        LyricsTools(
                            offsetSec = lyricOffsetSec,
                            autoScroll = autoScroll,
                            align = lyricAlign,
                            onNudge = { vm.nudgeLyrics(it) },
                            onAutoScroll = { vm.setAutoScroll(it) },
                            onSmaller = { vm.setLyricsScale(lyricsScale - 0.1f) },
                            onLarger = { vm.setLyricsScale(lyricsScale + 0.1f) },
                            onAlign = { vm.setLyricAlign(it) },
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                        )
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = if (quoting) 120.dp else 32.dp),
                    ) {
                        if (hasSync && viewMode == "synced") {
                            itemsIndexed(song.synced, key = { k, _ -> "line-$k" }) { k, line ->
                                val active = k == activeIndex && isCurrent
                                val past = isCurrent && k < activeIndex
                                val selectedLine = quoting && k in selected
                                val nextTime = song.synced.getOrNull(k + 1)?.timeMs ?: durMs
                                val span = (nextTime - line.timeMs).coerceAtLeast(1L)
                                val lineProgress = ((effPos - line.timeMs).toFloat() / span).coerceIn(0f, 1f)
                                val remaining = (((nextTime - effPos).coerceAtLeast(0L)) + 999L) / 1000L
                                SyncedLineRow(
                                    line = line,
                                    active = active,
                                    past = past,
                                    mine = isCurrent,
                                    selected = selectedLine,
                                    quoting = quoting,
                                    align = lyricAlign,
                                    fontSize = lineSize,
                                    gapFill = 1f - lineProgress,
                                    gapRemainSec = if (remaining > 0) remaining.toInt() else null,
                                    showGap = active,
                                    onClick = {
                                        if (quoting) {
                                            if (line.text.isNotBlank()) {
                                                if (k in selected) selected.remove(k) else selected.add(k)
                                            }
                                        } else {
                                            vm.playSongAt(
                                                song.id,
                                                album?.songIds ?: listOf(song.id),
                                                line.timeMs,
                                            )
                                        }
                                    },
                                    onLongClick = if (quoting) null else ({
                                        if (line.text.isNotBlank()) {
                                            quoting = true
                                            if (k !in selected) selected.add(k)
                                        }
                                    }),
                                )
                            }
                        } else {
                            item(key = "plain") {
                                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.TopCenter) {
                                    val align = lyricAlignment(lyricAlign)
                                    if (hasLyrics) {
                                        Text(
                                            text = song.lyrics.trim(),
                                            color = palette.fg,
                                            fontSize = ((if (wide) 21f else 20f) * lyricsScale).sp,
                                            lineHeight = ((if (wide) 21f else 20f) * lyricsScale * 1.65f).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = align,
                                            modifier = Modifier
                                                .widthIn(max = 820.dp)
                                                .fillMaxWidth()
                                                .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                                        )
                                    } else {
                                        Text(
                                            text = "Instrumental · sans paroles",
                                            color = palette.muted,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "footer") {
                            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)) {
                                if (hasSync && viewMode == "synced" && song.lrcBy.isNotBlank()) {
                                    Text(
                                        text = "Synchronisation par ${song.lrcBy}.",
                                        color = palette.dim,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quote selection bar floats above the lyrics page.
        if (page == 1 && quoting && hasSync && viewMode == "synced") {
            val n = selected.size
            val selMsg = when (n) {
                0 -> "Cliquez ou faites glisser sur une ou plusieurs lignes"
                1 -> "1 ligne sélectionnée"
                else -> "$n lignes sélectionnées"
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.elev)
                    .border(1.dp, palette.line, RoundedCornerShape(14.dp))
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selMsg,
                        color = palette.muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { setQuoting(false) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Fermer la barre de citation", tint = palette.fg, modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (n > 0) {
                        ToolChip("Effacer", { selected.clear() })
                        Spacer(Modifier.width(8.dp))
                    }
                    ToolChip(
                        text = "Citer",
                        onClick = { if (n > 0) quoteOpen = true },
                        icon = Icons.Filled.FormatQuote,
                        active = n > 0,
                        enabled = n > 0,
                    )
                }
            }
        }
    }

    if (fullscreen) {
        FullscreenLyrics(
            song = song,
            activeIndex = activeIndex,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            autoScroll = autoScroll,
            align = lyricAlign,
            scale = lyricsScale,
            onSeekLine = { line ->
                vm.playSongAt(song.id, album?.songIds ?: listOf(song.id), line.timeMs)
            },
            onDismiss = { fullscreen = false },
        )
    }

    if (quoteOpen) {
        val picks = selected.sorted().mapNotNull { idx ->
            song.synced.getOrNull(idx)?.takeIf { it.text.isNotBlank() }
        }
        if (picks.isNotEmpty()) {
            QuoteDialog(
                song = song,
                album = album,
                picks = picks,
                quoteUrl = Exports.siteUrl(song),
                palette = palette,
                onDismiss = { quoteOpen = false },
                onSaveFile = onSaveFile,
                onToast = onToast,
            )
        } else {
            quoteOpen = false
        }
    }
}

/** One labeled icon in the player's bottom action bar (Retro Music style). */
@Composable
private fun PlayerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    emphasized: Boolean = false,
    badge: Int = 0,
) {
    val p = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(CircleShape)
                        .background(p.accent)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (badge > 99) "99+" else "$badge",
                        color = p.onAccent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active || emphasized) p.accentText else p.muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------
// Lyrics tools (site's #tools)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsTools(
    offsetSec: Float,
    autoScroll: Boolean,
    align: String,
    onNudge: (Float) -> Unit,
    onAutoScroll: (Boolean) -> Unit,
    onSmaller: () -> Unit,
    onLarger: () -> Unit,
    onAlign: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalAppColors.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Décalage", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            RoundTextButton("−", "Afficher les paroles plus tard", { onNudge(-0.25f) })
            Text(
                text = fmtOffset(offsetSec),
                color = p.fg,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 52.dp).padding(horizontal = 4.dp),
            )
            RoundTextButton("+", "Afficher les paroles plus tôt", { onNudge(0.25f) })
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(role = Role.Checkbox) { onAutoScroll(!autoScroll) }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (autoScroll) p.accent else p.elev)
                    .border(1.dp, if (autoScroll) p.accent else p.fg.copy(alpha = 0.4f), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (autoScroll) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = p.onAccent, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(6.dp))
            Text("Défilement auto", color = p.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Texte", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            RoundTextButton("A−", "Texte plus petit", onSmaller)
            Spacer(Modifier.width(4.dp))
            RoundTextButton("A+", "Texte plus grand", onLarger)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Alignement", color = p.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            AlignButton(Icons.Filled.FormatAlignLeft, "Ancrer les paroles à gauche", align == "left") { onAlign("left") }
            Spacer(Modifier.width(4.dp))
            AlignButton(Icons.Filled.FormatAlignCenter, "Ancrer les paroles au centre", align == "center") { onAlign("center") }
            Spacer(Modifier.width(4.dp))
            AlignButton(Icons.Filled.FormatAlignRight, "Ancrer les paroles à droite", align == "right") { onAlign("right") }
        }
    }
}

@Composable
private fun RoundTextButton(text: String, description: String, onClick: () -> Unit) {
    val p = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(p.elev)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = p.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AlignButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (selected) p.fg else p.elev)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) p.bg else p.fg, modifier = Modifier.size(19.dp))
    }
}

// ---------------------------------------------------------------------------
// Synced lyric line (site's .line / .line.gap)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SyncedLineRow(
    line: LyricLine,
    active: Boolean,
    past: Boolean,
    mine: Boolean,
    selected: Boolean,
    quoting: Boolean,
    align: String,
    fontSize: TextUnit,
    gapFill: Float,
    gapRemainSec: Int?,
    showGap: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val p = LocalAppColors.current
    val outer = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 1.dp)

    if (line.text.isBlank()) {
        Box(
            modifier = outer.height(28.dp).padding(horizontal = 13.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (showGap) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.Canvas(Modifier.weight(1f).height(4.dp)) {
                        val r = size.height / 2f
                        drawRoundRect(
                            color = p.fg.copy(alpha = 0.18f),
                            cornerRadius = CornerRadius(r, r),
                        )
                        val w = size.width * gapFill.coerceIn(0f, 1f)
                        if (w > 0f) {
                            drawRoundRect(
                                color = p.accent.copy(alpha = 0.7f),
                                size = Size(w, size.height),
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                    }
                    if (gapRemainSec != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = fmtTimeSec(gapRemainSec),
                            color = p.fg.copy(alpha = 0.7f),
                            fontSize = (fontSize.value * 0.45f).coerceAtLeast(11f).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        return
    }

    val shape = RoundedCornerShape(10.dp)
    val color = when {
        selected -> p.fg
        active -> p.accentText
        mine && past -> p.fg.copy(alpha = 0.55f)
        mine -> p.fg.copy(alpha = 0.38f)
        else -> p.fg.copy(alpha = 0.55f)
    }
    val bg = when {
        selected -> p.accent.copy(alpha = 0.28f)
        active -> p.activeLineBg
        else -> Color.Transparent
    }
    val clickModifier = if (quoting) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.combinedClickable(
            role = Role.Button,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }
    Box(
        modifier = outer
            .clip(shape)
            .background(bg)
            .then(
                if (active || selected) {
                    Modifier.drawBehind {
                        drawRect(
                            color = if (selected) p.accent.copy(alpha = 0.4f) else p.accent,
                            topLeft = Offset.Zero,
                            size = Size(4.dp.toPx(), size.height),
                        )
                    }
                } else Modifier,
            )
            .then(clickModifier)
            .padding(horizontal = 13.dp, vertical = 5.dp),
    ) {
        Text(
            text = line.text.trim(),
            color = color,
            fontSize = fontSize,
            lineHeight = fontSize * 1.35f,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.2).sp,
            textAlign = lyricAlignment(align),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------
// Fullscreen lyrics (site's body.lyrics-full)
// ---------------------------------------------------------------------------

@Composable
private fun FullscreenLyrics(
    song: Song,
    activeIndex: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    autoScroll: Boolean,
    align: String,
    scale: Float,
    onSeekLine: (LyricLine) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalAppColors.current
    val view = LocalView.current
    val state = rememberLazyListState()
    val baseSize = 27f
    val size = (baseSize * scale).sp

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val fsAnchorPx = with(LocalDensity.current) { 78.dp.roundToPx() }
    LaunchedEffect(activeIndex, autoScroll, isPlaying) {
        if (!isCurrent || !autoScroll || activeIndex < 0) return@LaunchedEffect
        val viewport = state.layoutInfo.viewportSize.height
        state.animateScrollToItem(activeIndex, if (viewport > 0) -(viewport / 2) + fsAnchorPx else 0)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = song.title,
                        color = p.muted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(p.elev)
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.FullscreenExit, contentDescription = "Quitter le plein écran", tint = p.fg, modifier = Modifier.size(22.dp))
                    }
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        state = state,
                        modifier = Modifier.widthIn(max = 1100.dp).fillMaxWidth().fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 48.dp, top = 8.dp),
                    ) {
                        itemsIndexed(song.synced, key = { k, _ -> "fs-$k" }) { k, line ->
                            SyncedLineRow(
                                line = line,
                                active = k == activeIndex && isCurrent,
                                past = isCurrent && k < activeIndex,
                                mine = isCurrent,
                                selected = false,
                                quoting = false,
                                align = align,
                                fontSize = size,
                                gapFill = 1f,
                                gapRemainSec = null,
                                showGap = false,
                                onClick = { onSeekLine(line) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Quote dialog (copy, link at moment, PNG, share)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuoteDialog(
    song: Song,
    album: Album?,
    picks: List<LyricLine>,
    quoteUrl: String,
    palette: AppColors,
    onDismiss: () -> Unit,
    onSaveFile: (SaveFile) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val quoteText = picks.joinToString("\n") { it.text.trim() }
    val tMs = picks.minOf { it.timeMs }
    val tSec = (tMs / 1000L).toInt()
    val url = quoteUrl + (if (tSec > 0) "?t=$tSec" else "")
    val albumTitle = album?.title ?: ""
    val albumYear = album?.year ?: 0
    val plain = quotePlainText(song.title, albumTitle, albumYear, quoteText, url)
    val slug = Exports.slugNameFor(song.slug.ifBlank { song.title })
    val filename = "matoub-lounes-$slug" + (if (tSec > 0) "-${tSec}s" else "") + ".png"
    val heading = if (picks.size > 1) "Citer ${picks.size} lignes" else "Citer cette ligne"
    val hint = if (tSec > 0) "Le lien ouvre la chanson à ${fmtTimeSec(tSec)}." else "Le lien ouvre la chanson."

    val bitmap: ImageBitmap? = remember(quoteText, tSec, palette.id, song.id) {
        runCatching {
            renderQuoteBitmap(
                songTitle = song.title,
                albumTitle = albumTitle,
                albumYear = albumYear,
                text = quoteText,
                timeSec = tSec,
                palette = palette,
            ).asImageBitmap()
        }.getOrNull()
    }
    val pngBytes: ByteArray? = remember(bitmap) {
        bitmap?.let { runCatching { it.asAndroidBitmap().toPngBytes() }.getOrNull() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = heading,
                    color = palette.fg,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = palette.fg, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Carte citation",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Text(
                    text = "« $quoteText »\n${song.title} · $albumTitle",
                    color = palette.fg,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.elev)
                        .padding(14.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToolChip(
                    text = "Copier la citation",
                    onClick = {
                        copyToClipboard(context, "Citation", plain)
                        onToast("Citation copiée.")
                    },
                    icon = Icons.Filled.ContentCopy,
                )
                ToolChip(
                    text = "Lien au moment",
                    onClick = {
                        copyToClipboard(context, "Lien", url)
                        val msg = if (tSec > 0) "Lien copié, s’ouvre à ${fmtTimeSec(tSec)}." else "Lien copié."
                        onToast(msg)
                    },
                    icon = Icons.Filled.Link,
                )
                ToolChip(
                    text = "Image PNG",
                    onClick = {
                        if (pngBytes != null) {
                            onSaveFile(SaveFile(filename, "image/png", pngBytes, "Image PNG enregistrée."))
                        } else {
                            onToast("Impossible de créer l’image.")
                        }
                    },
                    icon = Icons.Filled.Download,
                    enabled = pngBytes != null,
                )
                ToolChip(
                    text = "Partager",
                    onClick = {
                        val ok = if (pngBytes != null) {
                            shareBytesFile(
                                context = context,
                                chooserTitle = "Partager la citation",
                                filename = filename,
                                mime = "image/png",
                                bytes = pngBytes,
                                text = plain,
                                subject = "Matoub Lounès — ${song.title}",
                            )
                        } else false
                        if (!ok) {
                            shareText(context, "Partager la citation", plain, "Matoub Lounès — ${song.title}")
                        }
                    },
                    icon = Icons.Filled.Share,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = hint,
                color = palette.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
