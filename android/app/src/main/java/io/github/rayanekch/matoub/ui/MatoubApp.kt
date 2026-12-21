package io.github.rayanekch.matoub.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.rayanekch.matoub.MatoubApplication
import io.github.rayanekch.matoub.data.Exports
import io.github.rayanekch.matoub.data.Song
import io.github.rayanekch.matoub.play.PlayerViewModel
import kotlinx.coroutines.launch

private sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data object Library : Screen
    data object AllSongs : Screen
    data object Artist : Screen
    data object About : Screen
    data class Album(val albumId: Int) : Screen
    data class Song(val songId: Int) : Screen
}

private enum class Tab(val token: String, val label: String, val icon: ImageVector) {
    Home("home", "Accueil", Icons.Filled.Home),
    Search("search", "Recherche", Icons.Filled.Search),
    Index("allsongs", "Index", Icons.AutoMirrored.Filled.List),
    Library("library", "Bibliothèque", Icons.Filled.Favorite),
}

private sealed interface Overlay {
    data object Themes : Overlay
    data object Queue : Overlay
    data object Cache : Overlay
    data class Playlist(val songId: Int) : Overlay
}

private fun songToken(id: Int): String = "song:$id"
private fun albumToken(id: Int): String = "album:$id"

private fun screenFromToken(token: String): Screen = when {
    token == "search" -> Screen.Search
    token == "library" -> Screen.Library
    token == "allsongs" -> Screen.AllSongs
    token == "artist" -> Screen.Artist
    token == "about" -> Screen.About
    token.startsWith("album:") -> token.removePrefix("album:").toIntOrNull()?.let { Screen.Album(it) } ?: Screen.Home
    token.startsWith("song:") -> token.removePrefix("song:").toIntOrNull()?.let { Screen.Song(it) } ?: Screen.Home
    else -> Screen.Home
}

@Composable
fun MatoubApp(vm: PlayerViewModel) {
    val library by vm.library.collectAsState()
    val currentSongId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val queue by vm.queue.collectAsState()
    val shuffle by vm.shuffle.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val recent by vm.recent.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val error by vm.error.collectAsState()
    val themeId by vm.theme.collectAsState()
    val albumSort by vm.albumSort.collectAsState()
    val songSort by vm.songSort.collectAsState()
    val lyricsOnPlay by vm.lyricsOnPlay.collectAsState()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val palette = LocalAppColors.current

    val toast: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    val fileSaver = rememberFileSaver(
        onSaved = { toast(it) },
        onError = { toast(it) },
        onCancelled = { toast("Enregistrement annulé.") },
    )

    // ---- Notification permission (first playback) ------------------------------
    var askedNotifications by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(isPlaying) {
        if (isPlaying && !askedNotifications && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askedNotifications = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(error) {
        error?.let {
            toast(it)
            vm.clearError()
        }
    }

    // ---- Navigation: bottom tabs with a pushed-screen stack --------------------
    var query by rememberSaveable { mutableStateOf("") }
    var navStack by rememberSaveable { mutableStateOf(listOf(Tab.Home.token)) }
    // When the song route is opened by "Paroles à la lecture", it starts on the
    // lyrics page instead of the player page.
    var lyricsStartFor by rememberSaveable { mutableStateOf<Int?>(null) }
    val screen = screenFromToken(navStack.last())
    val currentTab = Tab.values().firstOrNull { it.token == navStack.last() }
    val hasBack = navStack.size > 1

    val push: (String) -> Unit = { token ->
        focusManager.clearFocus()
        if (!token.startsWith("song:")) lyricsStartFor = null
        if (navStack.lastOrNull() != token) navStack = navStack + token
    }
    val openSong: (Int) -> Unit = { id ->
        lyricsStartFor = null
        push(songToken(id))
    }
    val pop: () -> Unit = {
        if (navStack.size > 1) {
            val next = navStack.dropLast(1)
            navStack = next
            if (next.lastOrNull()?.startsWith("song:") != true) lyricsStartFor = null
        }
    }
    val selectTab: (Tab) -> Unit = { tab ->
        if (tab != Tab.Search) query = ""
        lyricsStartFor = null
        focusManager.clearFocus()
        navStack = listOf(tab.token)
    }
    val handleBack: () -> Unit = {
        if (screen is Screen.Search && query.isNotEmpty()) {
            query = ""
            focusManager.clearFocus()
        } else {
            pop()
        }
    }
    BackHandler(enabled = hasBack || (screen is Screen.Search && query.isNotEmpty())) { handleBack() }

    // ---- The Now Playing page follows the current track ------------------------
    // Pressing next/previous (or auto-advance) while the player is open swaps
    // the top song route so the screen shows what is actually playing.
    var lastCurrentSongId by remember { mutableStateOf(currentSongId) }
    LaunchedEffect(currentSongId) {
        val cur = currentSongId
        val prev = lastCurrentSongId
        lastCurrentSongId = cur
        if (cur != null && cur != prev && navStack.lastOrNull()?.startsWith("song:") == true) {
            if (vm.library.value?.songById?.containsKey(cur) == true && navStack.last() != songToken(cur)) {
                navStack = navStack.dropLast(1) + songToken(cur)
            }
            if (!lyricsOnPlay) lyricsStartFor = null
        }
    }

    // ---- "Paroles à la lecture": open the song whenever playback starts --------
    var autoOpenedFor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(currentSongId, isPlaying, lyricsOnPlay) {
        val id = currentSongId
        if (id == null) {
            autoOpenedFor = null
            return@LaunchedEffect
        }
        if (lyricsOnPlay && isPlaying && autoOpenedFor != id) {
            autoOpenedFor = id
            lyricsStartFor = id
            val stack = navStack
            navStack = if (stack.lastOrNull()?.startsWith("song:") == true) {
                stack.dropLast(1) + songToken(id)
            } else {
                stack + songToken(id)
            }
        }
    }

    // ---- Resume offer from the previous session --------------------------------
    var resumeOffer by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    var resumeDismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(library) {
        val loaded = library
        if (loaded != null && !resumeDismissed) {
            vm.resumeOffer?.let { offer ->
                if (loaded.songById.containsKey(offer.first)) resumeOffer = offer
            }
        }
    }

    // ---- Offline artwork: warm every album cover into Coil's disk cache --------
    LaunchedEffect(library) {
        library?.let { loaded ->
            MatoubApplication.prefetchArtwork(context, loaded.albums.map { it.cover })
        }
    }

    // ---- File exports / imports -------------------------------------------------
    val saveSongLyrics: (io.github.rayanekch.matoub.data.Library, Song) -> Unit = { lib, song ->
        if (!song.hasLyrics) {
            toast("Cette chanson n’a pas de paroles.")
        } else {
            val album = lib.albumById[song.albumId]
            val slug = Exports.slugNameFor(song.slug.ifBlank { song.title })
            fileSaver(
                SaveFile(
                    filename = "$slug.txt",
                    mime = "text/plain",
                    bytes = Exports.lyricsTextFor(song, album).toByteArray(Charsets.UTF_8),
                    successMessage = "Paroles enregistrées ($slug.txt).",
                ),
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val loaded = vm.library.value
        if (uri != null && loaded != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                val ids = Exports.songIdsFromImport(text, loaded)
                if (ids.isEmpty()) {
                    toast("Aucune chanson reconnue dans ce fichier.")
                } else {
                    val name = Exports.importedPlaylistName(text, uri.lastPathSegment)
                    val playlist = vm.createPlaylist(name, ids)
                    toast("Playlist « ${playlist.name} » importée (${songCountLabelSite(playlist.songIds.size)}).")
                }
            } catch (_: Exception) {
                toast("Impossible de lire ce fichier.")
            }
        }
    }

    var sheet by remember { mutableStateOf<Overlay?>(null) }

    val loaded = library
    val screenTitle: String = when (val s = screen) {
        Screen.Home -> "Matoub Lounès"
        Screen.Search -> "Recherche"
        Screen.AllSongs -> "Index"
        Screen.Library -> "Bibliothèque"
        Screen.Artist -> "L’artiste"
        Screen.About -> "À propos"
        is Screen.Album -> loaded?.albumById?.get(s.albumId)?.title ?: "Album"
        is Screen.Song -> loaded?.songById?.get(s.songId)?.title ?: "Lecture"
    }

    val toggleLyricsOnPlay: () -> Unit = {
        val next = !lyricsOnPlay
        vm.setLyricsOnPlay(next)
        toast(
            if (next) "Les paroles s’ouvriront dès qu’une chanson démarre."
            else "Affichage des paroles à la lecture désactivé.",
        )
        if (next) {
            currentSongId?.let { id ->
                autoOpenedFor = id
                lyricsStartFor = id
                val stack = navStack
                navStack = if (stack.lastOrNull()?.startsWith("song:") == true) {
                    stack.dropLast(1) + songToken(id)
                } else {
                    stack + songToken(id)
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(palette.bg)) {
        Column(Modifier.fillMaxSize().background(palette.bg)) {
            if (screen is Screen.Song) {
                // ---- full-screen, bespoke Now Playing --------------------------
                val songId = screen.songId
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (loaded != null && loaded.songById.containsKey(songId)) {
                        val startsOnLyrics = lyricsStartFor == songId
                        key(songId, startsOnLyrics) {
                            NowPlayingScreen(
                                vm = vm,
                                library = loaded,
                                songId = songId,
                                startWithLyrics = startsOnLyrics,
                                onBack = pop,
                                onOpenAlbum = { push(albumToken(it)) },
                                onOpenPlaylistPicker = { sheet = Overlay.Playlist(it) },
                                onOpenQueue = { sheet = Overlay.Queue },
                                onOpenCache = { sheet = Overlay.Cache },
                                onSaveFile = fileSaver,
                                onToast = toast,
                            )
                        }
                    } else {
                        LaunchedEffect(songId) { pop() }
                    }
                }
            } else {
                // ---- compact per-screen top bar --------------------------------
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(palette.bg)
                        .statusBarsPadding(),
                ) {
                    AppTopBar(
                        title = screenTitle,
                        onBack = if (hasBack) handleBack else null,
                        lyricsOnPlay = lyricsOnPlay,
                        onToggleLyricsOnPlay = toggleLyricsOnPlay,
                        onOpenThemes = { sheet = Overlay.Themes },
                        onOpenQueue = { sheet = Overlay.Queue },
                        onOpenCache = { sheet = Overlay.Cache },
                        onOpenArtist = { push("artist") },
                        onOpenAbout = { push("about") },
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                }

                // ---- page content ---------------------------------------------
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .imePadding(),
                ) {
                    when {
                        loaded == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                            }
                        }
                        screen is Screen.Home -> {
                            val offer = resumeOffer
                            val offerSong = offer?.let { loaded.songById[it.first] }
                            Column(Modifier.fillMaxSize()) {
                                if (offer != null && offerSong != null) {
                                    ResumeBanner(
                                        song = offerSong,
                                        album = loaded.albumById[offerSong.albumId],
                                        positionMs = offer.second,
                                        onResume = {
                                            vm.resumePlayback()
                                            resumeOffer = null
                                        },
                                        onDismiss = {
                                            vm.dismissResume()
                                            resumeOffer = null
                                            resumeDismissed = true
                                        },
                                    )
                                }
                                Box(Modifier.weight(1f)) {
                                    HomeScreen(
                                        library = loaded,
                                        albumSort = albumSort,
                                        onAlbumSort = { vm.setAlbumSort(it) },
                                        onOpenAlbum = { push(albumToken(it)) },
                                        onOpenArtist = { push("artist") },
                                        onOpenAllSongs = { push("allsongs") },
                                        onOpenLibrary = { push("library") },
                                        onShuffleAll = { vm.shuffleAll() },
                                        onShuffleAlbums = { vm.shuffleAlbums() },
                                        onPlayAllInOrder = { vm.playAllInOrder() },
                                        onDownloadAllLyrics = {
                                            fileSaver(
                                                SaveFile(
                                                    filename = "matoub-lounes-lyrics.zip",
                                                    mime = "application/zip",
                                                    bytes = Exports.allLyricsZipBytes(loaded),
                                                    successMessage = "Toutes les paroles enregistrées (matoub-lounes-lyrics.zip).",
                                                ),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        screen is Screen.Search -> SearchScreen(
                            library = loaded,
                            query = query,
                            onQueryChange = { query = it },
                            currentSongId = currentSongId,
                            onOpenSong = { openSong(it) },
                            onOpenAlbum = { push(albumToken(it)) },
                            onPlayHit = { songId, ids -> vm.playCollection(ids, songId, false) },
                        )
                        screen is Screen.Library -> LibraryScreen(
                            library = loaded,
                            favorites = favorites,
                            recent = recent,
                            playlists = playlists,
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            onPlayQueue = { ids, startId, shuffle ->
                                if (ids.isNotEmpty()) vm.playCollection(ids, startId, shuffle)
                            },
                            onClearRecent = {
                                vm.clearRecent()
                                toast("Écoutes récentes effacées.")
                            },
                            onOpenSong = { openSong(it) },
                            onToggleFavorite = { vm.toggleFavorite(it) },
                            onPlayNext = { vm.playNext(it) },
                            onAddToQueue = { vm.addToQueue(it) },
                            onAddToPlaylist = { sheet = Overlay.Playlist(it) },
                            onCreatePlaylist = { name ->
                                val pl = vm.createPlaylist(name)
                                toast("Playlist « ${pl.name} » créée.")
                            },
                            onRenamePlaylist = { id, name ->
                                vm.renamePlaylist(id, name)
                                toast("Playlist renommée.")
                            },
                            onDeletePlaylist = { id ->
                                vm.deletePlaylist(id)
                                toast("Playlist supprimée.")
                            },
                            onRemoveFromPlaylist = { plId, songId -> vm.removeSongFromPlaylist(plId, songId) },
                            onExportM3U = { pl ->
                                if (pl.songIds.isEmpty()) {
                                    toast("Cette playlist est vide.")
                                } else {
                                    val base = Exports.slugNameFor(pl.name)
                                    fileSaver(
                                        SaveFile(
                                            filename = "$base.m3u",
                                            mime = "audio/x-mpegurl",
                                            bytes = Exports.playlistM3U(loaded, pl).toByteArray(Charsets.UTF_8),
                                            successMessage = "Playlist exportée en M3U ($base.m3u).",
                                        ),
                                    )
                                }
                            },
                            onExportJson = { pl ->
                                if (pl.songIds.isEmpty()) {
                                    toast("Cette playlist est vide.")
                                } else {
                                    val base = Exports.slugNameFor(pl.name)
                                    fileSaver(
                                        SaveFile(
                                            filename = "$base.json",
                                            mime = "application/json",
                                            bytes = Exports.playlistJson(loaded, pl).toByteArray(Charsets.UTF_8),
                                            successMessage = "Playlist exportée en JSON ($base.json).",
                                        ),
                                    )
                                }
                            },
                            onSharePlaylist = { pl ->
                                if (pl.songIds.isEmpty()) {
                                    toast("Cette playlist est vide.")
                                } else {
                                    shareUrl(
                                        context,
                                        "Partager la playlist",
                                        Exports.playlistShareUrl(loaded, pl),
                                        pl.name,
                                    )
                                }
                            },
                            onImport = { importLauncher.launch(arrayOf("*/*")) },
                            onDownloadSongLyrics = { saveSongLyrics(loaded, it) },
                        )
                        screen is Screen.AllSongs -> AllSongsScreen(
                            library = loaded,
                            songSort = songSort,
                            onSongSort = { vm.setSongSort(it) },
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            favorites = favorites,
                            onPlaySong = { id ->
                                val song = loaded.songById[id]
                                val album = song?.let { loaded.albumById[it.albumId] }
                                vm.playSong(id, album?.songIds ?: listOf(id))
                            },
                            onOpenSong = { openSong(it) },
                            onToggleFavorite = { vm.toggleFavorite(it) },
                            onPlayNext = { vm.playNext(it) },
                            onAddToQueue = { vm.addToQueue(it) },
                            onAddToPlaylist = { sheet = Overlay.Playlist(it) },
                            onDownloadSongLyrics = { saveSongLyrics(loaded, it) },
                        )
                        screen is Screen.Album -> {
                            val album = loaded.albumById[screen.albumId]
                            if (album != null) {
                                AlbumScreen(
                                    album = album,
                                    library = loaded,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    favorites = favorites,
                                    onPlayAlbum = { shuffle -> vm.playAlbum(album.id, shuffle) },
                                    onPlaySong = { id -> vm.playSong(id, album.songIds) },
                                    onOpenSong = { openSong(it) },
                                    onToggleFavorite = { vm.toggleFavorite(it) },
                                    onPlayNext = { vm.playNext(it) },
                                    onAddToQueue = { vm.addToQueue(it) },
                                    onAddToPlaylist = { sheet = Overlay.Playlist(it) },
                                    onDownloadAlbumZip = { target ->
                                        val base = Exports.slugNameFor(target.slug.ifBlank { target.title })
                                        fileSaver(
                                            SaveFile(
                                                filename = "$base-lyrics.zip",
                                                mime = "application/zip",
                                                bytes = Exports.albumZipBytes(loaded, target),
                                                successMessage = "Paroles de l’album enregistrées ($base-lyrics.zip).",
                                            ),
                                        )
                                    },
                                    onDownloadSongLyrics = { saveSongLyrics(loaded, it) },
                                )
                            } else {
                                LaunchedEffect(screen.albumId) { pop() }
                            }
                        }
                        screen is Screen.Artist -> ArtistScreen(
                            library = loaded,
                            onOpenAlbum = { push(albumToken(it)) },
                        )
                        screen is Screen.About -> AboutScreen(
                            library = loaded,
                            onOpenArtist = { push("artist") },
                        )
                    }
                }

                // ---- docked mini player (only while a track is loaded) --------
                val playingId = currentSongId
                val playingSong = playingId?.let { loaded?.songById?.get(it) }
                if (playingSong != null) {
                    MiniPlayer(
                        song = playingSong,
                        album = loaded?.albumById?.get(playingSong.albumId),
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onOpen = { openSong(playingSong.id) },
                        onTogglePlay = { vm.togglePlayPause() },
                        onNext = { vm.next() },
                        modifier = if (hasBack) Modifier.navigationBarsPadding() else Modifier,
                    )
                }

                // ---- bottom tab bar (tabs only) --------------------------------
                if (!hasBack) {
                    BottomNav(
                        selected = currentTab ?: Tab.Home,
                        onSelect = selectTab,
                    )
                }
            }
        }

        val snackbarBottom = when {
            screen is Screen.Song -> 12.dp
            hasBack -> if (currentSongId != null) 72.dp else 12.dp
            currentSongId != null -> 152.dp
            else -> 92.dp
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = snackbarBottom),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.elev,
                contentColor = palette.fg,
                shape = RoundedCornerShape(10.dp),
            )
        }
    }

    // ---- bottom sheets -----------------------------------------------------------
    when (val current = sheet) {
        null -> Unit
        Overlay.Themes -> ThemePickerSheet(
            themeId = themeId,
            onSelect = { id ->
                vm.setTheme(id)
                sheet = null
                toast("Thème : ${paletteFor(id).label}.")
            },
            onDismiss = { sheet = null },
        )
        Overlay.Cache -> OfflineCacheSheet(
            onToast = toast,
            onDismiss = { sheet = null },
        )
        Overlay.Queue -> {
            val lib = library
            if (lib != null) {
                QueueSheet(
                    library = lib,
                    queue = queue,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    onDismiss = { sheet = null },
                    onJump = { vm.jumpToQueue(it) },
                    onRemove = { vm.removeFromQueue(it) },
                    onMove = { from, to -> vm.moveQueueItem(from, to) },
                    onClear = {
                        vm.clearQueue()
                        toast("File d’attente vidée.")
                    },
                    onSaveAsPlaylist = { name ->
                        val pl = vm.saveQueueAsPlaylist(name)
                        if (pl != null) {
                            toast("Playlist « ${pl.name} » enregistrée dans Ma bibliothèque.")
                        } else {
                            toast("La file d’attente est vide.")
                        }
                    },
                )
            }
        }
        is Overlay.Playlist -> {
            val lib = library
            if (lib != null) {
                if (lib.songById.containsKey(current.songId)) {
                    PlaylistPickerSheet(
                        library = lib,
                        playlists = playlists,
                        songId = current.songId,
                        onDismiss = { sheet = null },
                        onTogglePlaylist = { pl ->
                            val added = vm.toggleSongInPlaylist(pl.id, current.songId)
                            val name = vm.playlists.value.firstOrNull { it.id == pl.id }?.name ?: pl.name
                            toast(if (added) "Ajoutée à « $name »." else "Retirée de « $name ».")
                        },
                        onCreateAndAdd = { name ->
                            val pl = vm.createPlaylist(name, listOf(current.songId))
                            toast("Ajoutée à « ${pl.name} ».")
                        },
                    )
                } else {
                    LaunchedEffect(current.songId) { sheet = null }
                }
            }
        }
    }
}

@Composable
private fun BottomNav(selected: Tab, onSelect: (Tab) -> Unit) {
    val p = LocalAppColors.current
    NavigationBar(containerColor = p.panel, tonalElevation = 0.dp) {
        for (tab in Tab.values()) {
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(23.dp),
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = p.accentText,
                    selectedTextColor = p.accentText,
                    indicatorColor = p.accent.copy(alpha = 0.18f),
                    unselectedIconColor = p.muted,
                    unselectedTextColor = p.muted,
                ),
            )
        }
    }
}
