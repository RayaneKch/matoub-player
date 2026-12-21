package io.github.rayanekch.matoub.data

/** A locally stored playlist: an ordered list of song ids. */
data class Playlist(
    val id: String,
    val name: String,
    val songIds: List<Int>,
    val created: Long = 0L,
    val updated: Long = 0L,
)
