package io.github.rayanekch.matoub.play

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Persistent LRU cache for streamed audio. Songs that were played are kept on
 * disk (up to [MAX_BYTES]) so they can be replayed without a connection.
 */
@OptIn(UnstableApi::class)
object AudioCache {
    const val DIR_NAME = "audio_cache"

    /** 1.5 GB; old songs are evicted least-recently-used first. */
    const val MAX_BYTES = 1536L * 1024L * 1024L

    @Volatile
    private var instance: SimpleCache? = null

    fun dir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    fun get(context: Context): SimpleCache {
        instance?.let { return it }
        synchronized(this) {
            instance?.let { return it }
            val app = context.applicationContext
            val cache = SimpleCache(
                dir(app),
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                StandaloneDatabaseProvider(app),
            )
            instance = cache
            return cache
        }
    }

    fun sizeBytes(context: Context): Long = runCatching { get(context).cacheSpace }.getOrElse { 0L }

    /**
     * Removes cached audio chunks. The song currently being streamed is skipped
     * because its spans are locked, so playback is never interrupted.
     * Returns the number of bytes freed.
     */
    fun clear(context: Context): Long {
        val cache = get(context)
        val before = runCatching { cache.cacheSpace }.getOrElse { 0L }
        val keys = runCatching { cache.keys.toList() }.getOrElse { emptyList() }
        for (key in keys) {
            runCatching { cache.removeResource(key) }
        }
        val after = runCatching { cache.cacheSpace }.getOrElse { 0L }
        return (before - after).coerceAtLeast(0L)
    }
}
