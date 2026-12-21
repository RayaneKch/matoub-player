package io.github.rayanekch.matoub.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.rayanekch.matoub.play.PlayerViewModel

sealed interface Screen {
    data object Home : Screen
    data class Album(val albumId: Int) : Screen
    data object NowPlaying : Screen
}

@Composable
fun MatoubApp(vm: PlayerViewModel) {
    val library by vm.library.collectAsState()
    val currentSongId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val error by vm.error.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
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
            snackbarHostState.showSnackbar(it)
            vm.clearError()
        }
    }

    val backStack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val screen = backStack.last()
    val pop = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    BackHandler(enabled = backStack.size > 1) { pop() }

    val currentSong = currentSongId?.let { library?.songById?.get(it) }
    val currentAlbum = currentSong?.let { library?.albumById?.get(it.albumId) }
    val showMini = screen !is Screen.NowPlaying && currentSong != null && currentAlbum != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
            ) {
                val loaded = library
                when {
                    loaded == null -> Unit
                    screen is Screen.Home -> HomeScreen(
                        library = loaded,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        favorites = favorites,
                        onOpenAlbum = { backStack.add(Screen.Album(it)) },
                        onPlayAlbum = { vm.playAlbum(it, false) },
                        onSongClick = { songId, queue -> vm.playSong(songId, queue) },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onPlayNext = { vm.playNext(it) },
                        onAddToQueue = { vm.addToQueue(it) },
                        onShuffleAll = { vm.shuffleAll() },
                    )
                    screen is Screen.Album -> {
                        val album = loaded.albumById[screen.albumId]
                        if (album != null) {
                            AlbumScreen(
                                album = album,
                                library = loaded,
                                currentSongId = currentSongId,
                                favorites = favorites,
                                onBack = pop,
                                onPlayAlbum = { id, shuffle -> vm.playAlbum(id, shuffle) },
                                onSongClick = { songId, queue -> vm.playSong(songId, queue) },
                                onToggleFavorite = { vm.toggleFavorite(it) },
                                onPlayNext = { vm.playNext(it) },
                                onAddToQueue = { vm.addToQueue(it) },
                            )
                        }
                    }
                    screen is Screen.NowPlaying -> NowPlayingScreen(
                        vm = vm,
                        onBack = pop,
                        onOpenAlbum = { backStack.add(Screen.Album(it)) },
                    )
                }
            }
            if (screen !is Screen.NowPlaying) {
                if (currentSong != null && currentAlbum != null) {
                    MiniPlayer(
                        title = currentSong.title,
                        subtitle = currentAlbum.title,
                        coverUrl = currentAlbum.cover,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        progress = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                        onOpen = { backStack.add(Screen.NowPlaying) },
                        onTogglePlay = { vm.togglePlayPause() },
                        onNext = { vm.next() },
                    )
                } else {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = if (showMini) 70.dp else 12.dp),
        )
    }
}
