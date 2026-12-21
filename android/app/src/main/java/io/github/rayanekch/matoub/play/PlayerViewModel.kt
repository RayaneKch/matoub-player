package io.github.rayanekch.matoub.play

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import io.github.rayanekch.matoub.data.Library
import io.github.rayanekch.matoub.data.Playlist
import io.github.rayanekch.matoub.data.Prefs
import io.github.rayanekch.matoub.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@OptIn(UnstableApi::class)
class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    private val _library = MutableStateFlow<Library?>(null)
    val library: StateFlow<Library?> = _library.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _playbackEnded = MutableStateFlow(false)
    val playbackEnded: StateFlow<Boolean> = _playbackEnded.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _currentSongId = MutableStateFlow<Int?>(null)
    val currentSongId: StateFlow<Int?> = _currentSongId.asStateFlow()

    private val _queue = MutableStateFlow<List<Int>>(emptyList())
    val queue: StateFlow<List<Int>> = _queue.asStateFlow()

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _favorites = MutableStateFlow<Set<Int>>(emptySet())
    val favorites: StateFlow<Set<Int>> = _favorites.asStateFlow()

    private val _recent = MutableStateFlow<List<Int>>(emptyList())
    val recent: StateFlow<List<Int>> = _recent.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // ---- Preferences exposed as state ---------------------------------------

    private val _theme = MutableStateFlow(prefs.theme)
    val theme: StateFlow<String> = _theme.asStateFlow()

    private val _volume = MutableStateFlow(prefs.volume)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _muted = MutableStateFlow(prefs.muted)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private val _albumSort = MutableStateFlow(prefs.albumSort)
    val albumSort: StateFlow<String> = _albumSort.asStateFlow()

    private val _songSort = MutableStateFlow(prefs.songSort)
    val songSort: StateFlow<String> = _songSort.asStateFlow()

    private val _syncedLyrics = MutableStateFlow(prefs.syncedLyrics)
    val syncedLyrics: StateFlow<Boolean> = _syncedLyrics.asStateFlow()

    private val _lyricsScale = MutableStateFlow(prefs.lyricsScale.coerceIn(0.85f, 1.35f))
    val lyricsScale: StateFlow<Float> = _lyricsScale.asStateFlow()

    private val _lyricAlign = MutableStateFlow(prefs.lyricAlign.takeIf { it in ALIGNS } ?: "left")
    val lyricAlign: StateFlow<String> = _lyricAlign.asStateFlow()

    private val _lyricOffsetSec = MutableStateFlow(prefs.lyricOffsetSec.coerceIn(-30f, 30f))
    val lyricOffsetSec: StateFlow<Float> = _lyricOffsetSec.asStateFlow()

    private val _autoScroll = MutableStateFlow(prefs.autoScroll)
    val autoScroll: StateFlow<Boolean> = _autoScroll.asStateFlow()

    private val _lyricsOnPlay = MutableStateFlow(prefs.lyricsOnPlay)
    val lyricsOnPlay: StateFlow<Boolean> = _lyricsOnPlay.asStateFlow()

    private var lib: Library? = null
    private var startupResume: Pair<Int, Long>? = null

    /** A paused song left at a saved position from the previous session (song id to position ms). */
    val resumeOffer: Pair<Int, Long>? get() = startupResume
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var attached = false
    private var cleared = false
    private var pendingRestorePosition = 0L

    private val baseQueue = ArrayList<Int>()
    private val playOrder = ArrayList<Int>()
    private var shuffleOn = false
    private var currentId: Int? = null
    private var lastRecordedId: Int? = null

    private var lastProgressSave = 0L

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncState(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            controller?.let { syncState(it) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _error.value = "Impossible de lire ce morceau. Vérifiez votre connexion Internet."
        }
    }

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { Library.fromAssets(app) }
            lib = loaded
            _library.value = loaded
            restoreLocalLibrary(loaded)
            connectController()
            tick()
        }
    }

    private fun restoreLocalLibrary(loaded: Library) {
        val byAudio = loaded.songs.associateBy { it.audio }
        _favorites.value = prefs.favoriteUrls().mapNotNull { byAudio[it]?.id }.toSet()
        _recent.value = prefs.recentUrls().mapNotNull { byAudio[it]?.id }
        _playlists.value = prefs.loadPlaylists(loaded.songById.keys)
        // Stage the saved queue so the controller can pick it up once connected.
        val savedBase = prefs.savedBaseQueue().filter { loaded.songById.containsKey(it) }
        val savedOrder = prefs.savedPlayOrder().filter { loaded.songById.containsKey(it) }
        baseQueue.clear()
        baseQueue.addAll(savedBase.ifEmpty { savedOrder }.distinct())
        playOrder.clear()
        playOrder.addAll(savedOrder.ifEmpty { baseQueue }.distinct())
        shuffleOn = prefs.shuffle
        _shuffle.value = shuffleOn
        val lastSong = prefs.lastSongId
        val lastPos = prefs.lastPositionMs
        startupResume = if (lastSong >= 0 && lastPos > 5000 && loaded.songById.containsKey(lastSong)) {
            lastSong to lastPos
        } else null
        val current = prefs.lastSongId.takeIf { it >= 0 && loaded.songById.containsKey(it) && it in playOrder }
            ?: playOrder.firstOrNull()
        currentId = current
        pendingRestorePosition = if (current != null && current == prefs.lastSongId) prefs.lastPositionMs else 0L
        _currentSongId.value = current
        _queue.value = playOrder.toList()
    }

    private fun musicItem(song: Song, albumTitle: String, cover: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.audio)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist("Matoub Lounès")
                    .setAlbumTitle(albumTitle)
                    .setArtworkUri(cover.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    .build(),
            )
            .build()

    private fun musicItem(songId: Int): MediaItem? {
        val loaded = lib ?: return null
        val song = loaded.songById[songId] ?: return null
        val album = loaded.albumById[song.albumId]
        return musicItem(song, album?.title ?: "", album?.cover ?: "")
    }

    private fun connectController() {
        val token = SessionToken(getApplication(), ComponentName(getApplication(), PlaybackService::class.java))
        val future = MediaController.Builder(getApplication(), token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val c = future.get()
                if (cleared) {
                    c.release()
                    return@addListener
                }
                onControllerConnected(c)
            } catch (e: Exception) {
                _error.value = "Lecture indisponible : ${e.message ?: "erreur inconnue"}"
            }
        }, MoreExecutors.directExecutor())
    }

    private fun onControllerConnected(c: MediaController) {
        if (attached) return
        attached = true
        controller = c
        c.addListener(listener)
        c.volume = if (_muted.value) 0f else _volume.value
        val loaded = lib
        val savedRepeat = prefs.repeatMode
        c.repeatMode = savedRepeat
        _repeatMode.value = savedRepeat

        if (c.mediaItemCount > 0) {
            // The playback service survived (process kept alive or activity re-created): adopt its state.
            val ids = (0 until c.mediaItemCount).mapNotNull { i ->
                c.getMediaItemAt(i).mediaId.toIntOrNull()
            }.filter { loaded?.songById?.containsKey(it) == true }
            playOrder.clear()
            playOrder.addAll(ids)
            val savedBase = prefs.savedBaseQueue().filter { loaded?.songById?.containsKey(it) == true }
            baseQueue.clear()
            baseQueue.addAll(savedBase.ifEmpty { ids }.distinct())
            shuffleOn = prefs.shuffle
            currentId = c.currentMediaItem?.mediaId?.toIntOrNull()
            syncState(c)
        } else if (loaded != null && baseQueue.isNotEmpty() && playOrder.isNotEmpty()) {
            val startId = currentId?.takeIf { it in playOrder } ?: playOrder.first()
            val startIndex = playOrder.indexOf(startId).coerceAtLeast(0)
            val items = playOrder.mapNotNull { musicItem(it) }
            if (items.size == playOrder.size) {
                currentId = startId
                c.setMediaItems(items, startIndex, pendingRestorePosition.coerceAtLeast(0L))
                c.prepare()
                syncState(c)
            }
        }
        _shuffle.value = shuffleOn
        _queue.value = playOrder.toList()
        _ready.value = true
    }

    private fun resolveDuration(c: Player, id: Int?): Long {
        val playerDuration = c.duration
        if (playerDuration > 0 && playerDuration != androidx.media3.common.C.TIME_UNSET) return playerDuration
        return (id?.let { lib?.songById?.get(it)?.durationSec } ?: 0) * 1000L
    }

    private fun syncState(c: Player) {
        val id = c.currentMediaItem?.mediaId?.toIntOrNull()
        currentId = id
        _currentSongId.value = id
        _isPlaying.value = c.isPlaying
        _isBuffering.value = c.playbackState == Player.STATE_BUFFERING
        _playbackEnded.value = c.playbackState == Player.STATE_ENDED
        if (id != null) {
            _durationMs.value = resolveDuration(c, id)
            _positionMs.value = c.currentPosition.coerceAtLeast(0L)
            if (c.isPlaying && lastRecordedId != id) recordRecent(id)
            if (c.isPlaying) lastRecordedId = id
        } else {
            _durationMs.value = 0L
            _positionMs.value = 0L
        }
    }

    private suspend fun tick() {
        while (viewModelScope.isActive) {
            val c = controller
            val id = currentId
            if (c != null) {
                if (c.isPlaying || c.playbackState == Player.STATE_ENDED) {
                    _positionMs.value = c.currentPosition.coerceAtLeast(0L)
                    if (id != null) _durationMs.value = resolveDuration(c, id)
                }
                val now = System.currentTimeMillis()
                if (c.isPlaying && id != null && now - lastProgressSave > 5000) {
                    prefs.saveProgress(id, c.currentPosition.coerceAtLeast(0L))
                    lastProgressSave = now
                }
            }
            delay(250)
        }
    }

    private fun recordRecent(songId: Int) {
        val loaded = lib ?: return
        val url = loaded.songById[songId]?.audio ?: return
        val urls = prefs.recentUrls().toMutableList()
        urls.remove(url)
        urls.add(0, url)
        while (urls.size > 60) urls.removeAt(urls.size - 1)
        prefs.saveRecentUrls(urls)
        val byAudio = loaded.songs.associateBy { it.audio }
        _recent.value = urls.mapNotNull { byAudio[it]?.id }
    }

    fun clearRecent() {
        prefs.saveRecentUrls(emptyList())
        _recent.value = emptyList()
    }

    // ---- Playback commands -------------------------------------------------

    private fun buildOrder(base: List<Int>, shuffle: Boolean, startId: Int? = null): List<Int> {
        val loaded = lib ?: return emptyList()
        val clean = base.distinct().filter { loaded.songById.containsKey(it) }
        if (!shuffle) return clean
        val first = startId?.takeIf { it in clean }
        val rest = clean.filter { it != first }.shuffled()
        return if (first != null) listOf(first) + rest else rest
    }

    private fun startBase(newBase: List<Int>, startId: Int?, shuffleMode: Boolean, startPositionMs: Long = 0L) {
        val c = controller ?: return
        val loaded = lib ?: return
        val clean = newBase.distinct().filter { loaded.songById.containsKey(it) }
        if (clean.isEmpty()) return
        shuffleOn = shuffleMode
        baseQueue.clear()
        baseQueue.addAll(clean)
        val order = buildOrder(clean, shuffleMode, startId?.takeIf { it in clean })
        if (order.isEmpty()) return
        playOrder.clear()
        playOrder.addAll(order)
        val startIndex = if (startId != null) order.indexOf(startId).takeIf { it >= 0 } ?: 0 else 0
        val items = order.mapNotNull { musicItem(it) }
        if (items.size != order.size) return
        c.setMediaItems(items, startIndex, startPositionMs.coerceAtLeast(0L))
        c.prepare()
        c.play()
        lastRecordedId = null
        _shuffle.value = shuffleMode
        _queue.value = order.toList()
        syncState(c)
        persistState()
    }

    /** Resume the song left paused in the previous session, at its saved position. */
    fun resumePlayback() {
        val c = controller ?: return
        val offer = startupResume ?: return
        startupResume = null
        if (currentId == offer.first && c.currentMediaItem != null) {
            if (c.currentPosition < 1000L && offer.second > 1000L) c.seekTo(offer.second)
            c.play()
        } else if (offer.first in baseQueue) {
            startBase(baseQueue.toList(), offer.first, shuffleOn, offer.second)
        } else {
            startBase(listOf(offer.first), offer.first, false, offer.second)
        }
    }

    fun dismissResume() {
        startupResume = null
    }

    fun playSong(songId: Int, context: List<Int>) {
        val c = controller ?: return
        val loaded = lib ?: return
        if (!loaded.songById.containsKey(songId)) return
        if (currentId == songId && c.currentMediaItem != null) {
            togglePlayPause()
            return
        }
        startBase(context.ifEmpty { listOf(songId) }, songId, shuffleOn)
    }

    fun playCollection(songIds: List<Int>, startId: Int? = null, shuffle: Boolean = false) {
        startBase(songIds, startId, shuffle)
    }

    /** Play a song starting at [positionMs] (tapping a lyric line on its page). */
    fun playSongAt(songId: Int, context: List<Int>, positionMs: Long) {
        val c = controller ?: return
        val loaded = lib ?: return
        if (!loaded.songById.containsKey(songId)) return
        val pos = positionMs.coerceAtLeast(0L)
        if (currentId == songId && c.currentMediaItem != null) {
            seekTo(pos)
            c.play()
            return
        }
        startBase(context.ifEmpty { listOf(songId) }, songId, shuffleOn, pos)
    }

    fun playAlbum(albumId: Int, shuffle: Boolean = false) {
        val album = lib?.albumById?.get(albumId) ?: return
        startBase(album.songIds, null, shuffle)
    }

    /** "Écouter dans l'ordre": the whole discography in album order. */
    fun playAllInOrder() {
        val loaded = lib ?: return
        startBase(loaded.allSongIds, null, false)
    }

    /** "Mélanger les albums": every album in a random album order, tracks in album order. */
    fun shuffleAlbums() {
        val loaded = lib ?: return
        val ids = loaded.albums.shuffled().flatMap { it.songIds }
        startBase(ids, null, false)
    }

    fun shuffleAll() {
        val loaded = lib ?: return
        startBase(loaded.allSongIds, null, true)
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.currentMediaItem == null) {
            val loaded = lib ?: return
            val favs = _favorites.value
            val base = if (favs.isNotEmpty()) loaded.songs.filter { it.id in favs }.map { it.id } else loaded.allSongIds
            startBase(base, null, shuffleOn)
            return
        }
        when {
            c.playbackState == Player.STATE_ENDED -> {
                c.seekTo(0, 0L)
                c.play()
            }
            c.isPlaying -> c.pause()
            else -> c.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        c.seekTo(clamped)
        _positionMs.value = clamped
    }

    fun next() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
            c.play()
        }
    }

    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3000L || !c.hasPreviousMediaItem()) {
            c.seekTo(0L)
        } else {
            c.seekToPreviousMediaItem()
        }
        c.play()
    }

    fun toggleShuffle() = setShuffle(!shuffleOn)

    fun setShuffle(enabled: Boolean) {
        shuffleOn = enabled
        prefs.shuffle = enabled
        _shuffle.value = enabled
        val c = controller
        val current = currentId
        if (c == null || current == null || baseQueue.isEmpty()) {
            persist()
            return
        }
        val order = buildOrder(baseQueue, enabled, startId = current)
        if (order.isEmpty()) return
        val position = c.currentPosition.coerceAtLeast(0L)
        val startIndex = order.indexOf(current).takeIf { it >= 0 } ?: 0
        playOrder.clear()
        playOrder.addAll(order)
        val wasPlaying = c.playWhenReady
        val items = order.mapNotNull { musicItem(it) }
        if (items.size != order.size) return
        c.setMediaItems(items, startIndex, position)
        c.prepare()
        if (wasPlaying) c.play() else c.pause()
        _queue.value = order.toList()
        syncState(c)
        persist()
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        val next = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        c.repeatMode = next
        prefs.repeatMode = next
        _repeatMode.value = next
    }

    fun playNext(songId: Int) {
        val c = controller ?: return
        val loaded = lib ?: return
        if (!loaded.songById.containsKey(songId)) return
        if (currentId == null) {
            startBase(listOf(songId), songId, false)
            return
        }
        if (songId == currentId) return
        val existing = playOrder.indexOf(songId)
        if (existing >= 0) {
            playOrder.removeAt(existing)
            c.removeMediaItem(existing)
        }
        baseQueue.remove(songId)
        val baseCurrent = baseQueue.indexOf(currentId!!)
        baseQueue.add(if (baseCurrent >= 0) baseCurrent + 1 else baseQueue.size, songId)
        val playCurrent = playOrder.indexOf(currentId!!)
        val insertAt = if (playCurrent >= 0) playCurrent + 1 else playOrder.size
        playOrder.add(insertAt, songId)
        val ctrlIndex = (c.currentMediaItemIndex + 1).coerceIn(0, c.mediaItemCount)
        musicItem(songId)?.let { c.addMediaItem(ctrlIndex, it) }
        _queue.value = playOrder.toList()
        persist()
    }

    fun addToQueue(songId: Int) {
        val c = controller ?: return
        val loaded = lib ?: return
        if (!loaded.songById.containsKey(songId)) return
        if (currentId == null) {
            startBase(listOf(songId), songId, false)
            return
        }
        if (songId in baseQueue) return
        baseQueue.add(songId)
        playOrder.add(songId)
        musicItem(songId)?.let { c.addMediaItem(it) }
        _queue.value = playOrder.toList()
        persist()
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        val id = playOrder.getOrNull(index) ?: return
        if (id == currentId) return
        playOrder.removeAt(index)
        baseQueue.remove(id)
        c.removeMediaItem(index)
        _queue.value = playOrder.toList()
        persist()
    }

    fun moveQueueItem(from: Int, to: Int) {
        val c = controller ?: return
        if (from !in playOrder.indices) return
        val dest = to.coerceIn(0, playOrder.lastIndex)
        if (from == dest) return
        val id = playOrder.removeAt(from)
        playOrder.add(dest, id)
        c.moveMediaItem(from, dest)
        if (!shuffleOn) {
            baseQueue.clear()
            baseQueue.addAll(playOrder)
        }
        _queue.value = playOrder.toList()
        persist()
    }

    fun clearQueue() {
        val c = controller ?: return
        c.stop()
        c.clearMediaItems()
        baseQueue.clear()
        playOrder.clear()
        currentId = null
        lastRecordedId = null
        _currentSongId.value = null
        _queue.value = emptyList()
        _isPlaying.value = false
        _positionMs.value = 0L
        _durationMs.value = 0L
        prefs.saveQueue(emptyList(), emptyList(), shuffleOn)
    }

    fun jumpToQueue(index: Int) {
        val c = controller ?: return
        if (index !in playOrder.indices) return
        c.seekTo(index, 0L)
        c.play()
    }

    fun toggleFavorite(songId: Int) {
        val loaded = lib ?: return
        val song = loaded.songById[songId] ?: return
        val urls = prefs.favoriteUrls().toMutableSet()
        if (song.audio in urls) urls.remove(song.audio) else urls.add(song.audio)
        prefs.saveFavoriteUrls(urls)
        _favorites.value = urls.mapNotNull { url -> loaded.songs.firstOrNull { it.audio == url }?.id }.toSet()
    }

    // ---- Volume -------------------------------------------------------------

    fun setVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        _volume.value = v
        prefs.volume = v
        if (_muted.value && v > 0f) {
            _muted.value = false
            prefs.muted = false
        }
        controller?.volume = if (_muted.value) 0f else v
    }

    fun toggleMute() = setMuted(!_muted.value)

    fun setMuted(value: Boolean) {
        _muted.value = value
        prefs.muted = value
        controller?.volume = if (value) 0f else _volume.value
    }

    // ---- Playlists ----------------------------------------------------------

    private fun updatePlaylists(list: List<Playlist>) {
        _playlists.value = list
        prefs.savePlaylists(list)
    }

    fun createPlaylist(name: String, songIds: List<Int> = emptyList()): Playlist {
        val loaded = lib
        val clean = songIds.distinct().filter { loaded?.songById?.containsKey(it) == true }
        val cleanName = name.trim().take(60).ifBlank { "Ma playlist ${_playlists.value.size + 1}" }
        val now = System.currentTimeMillis()
        val pl = Playlist(
            id = "p" + UUID.randomUUID().toString().replace("-", "").take(10),
            name = cleanName,
            songIds = clean,
            created = now,
            updated = now,
        )
        updatePlaylists(listOf(pl) + _playlists.value)
        return pl
    }

    fun renamePlaylist(playlistId: String, name: String) {
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return
        val now = System.currentTimeMillis()
        updatePlaylists(
            _playlists.value.map {
                if (it.id == playlistId) it.copy(name = cleanName, updated = now) else it
            },
        )
    }

    fun deletePlaylist(playlistId: String) {
        updatePlaylists(_playlists.value.filterNot { it.id == playlistId })
    }

    fun addSongToPlaylist(playlistId: String, songId: Int) {
        val loaded = lib ?: return
        if (!loaded.songById.containsKey(songId)) return
        val now = System.currentTimeMillis()
        updatePlaylists(
            _playlists.value.map {
                if (it.id == playlistId && songId !in it.songIds) {
                    it.copy(songIds = it.songIds + songId, updated = now)
                } else {
                    it
                }
            },
        )
    }

    fun toggleSongInPlaylist(playlistId: String, songId: Int): Boolean {
        val loaded = lib ?: return false
        if (!loaded.songById.containsKey(songId)) return false
        var added = false
        val now = System.currentTimeMillis()
        updatePlaylists(
            _playlists.value.map { pl ->
                if (pl.id != playlistId) return@map pl
                if (songId in pl.songIds) {
                    pl.copy(songIds = pl.songIds - songId, updated = now)
                } else {
                    added = true
                    pl.copy(songIds = pl.songIds + songId, updated = now)
                }
            },
        )
        return added
    }

    fun removeSongFromPlaylist(playlistId: String, songId: Int) {
        val now = System.currentTimeMillis()
        updatePlaylists(
            _playlists.value.map {
                if (it.id == playlistId) it.copy(songIds = it.songIds - songId, updated = now) else it
            },
        )
    }

    fun playPlaylist(playlistId: String, shuffle: Boolean = false, startSongId: Int? = null) {
        val pl = _playlists.value.firstOrNull { it.id == playlistId } ?: return
        startBase(pl.songIds, startSongId, shuffle)
    }

    fun saveQueueAsPlaylist(name: String): Playlist? {
        if (playOrder.isEmpty()) return null
        return createPlaylist(name, playOrder.toList())
    }

    fun importPlaylist(name: String, m3uText: String): Playlist? {
        val loaded = lib ?: return null
        val ids = Library.songIdsFromM3U(m3uText, loaded.songs)
        if (ids.isEmpty()) return null
        return createPlaylist(name.ifBlank { "Playlist importée" }, ids)
    }

    // ---- View / lyrics preferences -----------------------------------------

    fun setTheme(themeId: String) {
        prefs.theme = themeId
        _theme.value = themeId
    }

    fun setAlbumSort(value: String) {
        prefs.albumSort = value
        _albumSort.value = value
    }

    fun setSongSort(value: String) {
        prefs.songSort = value
        _songSort.value = value
    }

    fun setSyncedLyrics(enabled: Boolean) {
        prefs.syncedLyrics = enabled
        _syncedLyrics.value = enabled
    }

    fun setLyricsScale(value: Float) {
        val v = value.coerceIn(0.85f, 1.35f)
        prefs.lyricsScale = v
        _lyricsScale.value = v
    }

    fun setLyricAlign(align: String) {
        if (align !in ALIGNS) return
        prefs.lyricAlign = align
        _lyricAlign.value = align
    }

    fun nudgeLyrics(deltaSec: Float) {
        val v = (_lyricOffsetSec.value + deltaSec).coerceIn(-30f, 30f)
        prefs.lyricOffsetSec = v
        _lyricOffsetSec.value = v
    }

    fun setAutoScroll(enabled: Boolean) {
        prefs.autoScroll = enabled
        _autoScroll.value = enabled
    }

    fun setLyricsOnPlay(enabled: Boolean) {
        prefs.lyricsOnPlay = enabled
        _lyricsOnPlay.value = enabled
    }

    fun clearError() {
        _error.value = null
    }

    fun persistState() {
        val c = controller
        if (c != null) {
            val id = currentId
            if (id != null) prefs.saveProgress(id, c.currentPosition.coerceAtLeast(0L))
        }
        persist()
    }

    private fun persist() {
        prefs.saveQueue(baseQueue, playOrder, shuffleOn)
    }

    override fun onCleared() {
        cleared = true
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        val ALIGNS = setOf("left", "center", "right")
    }
}
