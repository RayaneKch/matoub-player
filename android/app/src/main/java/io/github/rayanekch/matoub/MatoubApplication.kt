package io.github.rayanekch.matoub

import android.app.Application
import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.github.rayanekch.matoub.play.AudioCache
import java.io.File

/**
 * Application entry point: configures the persistent artwork disk cache and
 * warms the audio cache directory, so covers and played songs stay available
 * offline.
 */
class MatoubApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(File(filesDir, ARTWORK_CACHE_DIR))
                    .maxSizeBytes(ARTWORK_CACHE_MAX_BYTES)
                    .build()
            }
            // Album covers never change at these URLs, so cached copies are always
            // reused, even when the server sends no cache headers or we are offline.
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()

    override fun onCreate() {
        super.onCreate()
        AudioCache.dir(this)
    }

    companion object {
        const val ARTWORK_CACHE_DIR = "artwork_cache"
        const val ARTWORK_CACHE_MAX_BYTES = 256L * 1024L * 1024L

        fun artworkCacheSize(context: Context): Long =
            runCatching { Coil.imageLoader(context).diskCache?.size }.getOrNull()
                ?: runCatching {
                    File(context.filesDir, ARTWORK_CACHE_DIR)
                        .walkBottomUp()
                        .filter { it.isFile }
                        .sumOf { it.length() }
                }.getOrDefault(0L)

        fun clearArtworkCache(context: Context): Long {
            val before = artworkCacheSize(context)
            runCatching { Coil.imageLoader(context).diskCache?.clear() }
            runCatching {
                File(context.filesDir, ARTWORK_CACHE_DIR)
                    .listFiles()
                    ?.forEach { f -> runCatching { f.deleteRecursively() } }
            }
            val after = artworkCacheSize(context)
            return (before - after).coerceAtLeast(0L)
        }

        /**
         * Warms every album cover into the disk cache once the library is loaded.
         * Requests run one at a time in the background so the cover currently on
         * screen never competes with 28 parallel downloads.
         */
        fun prefetchArtwork(context: Context, urls: List<String>) {
            val app = context.applicationContext
            val pending = urls.filter { it.isNotBlank() }.distinct()
            if (pending.isEmpty()) return
            val loader = runCatching { Coil.imageLoader(app) }.getOrNull() ?: return
            CoroutineScope(Dispatchers.IO).launch {
                for (url in pending) {
                    runCatching {
                        loader.execute(
                            ImageRequest.Builder(app)
                                .data(url)
                                .size(256)
                                .build(),
                        )
                    }
                }
            }
        }
    }
}
