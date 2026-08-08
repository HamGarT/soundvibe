package com.hamgar.soundvibe.domain.model

data class Playlist(
    val id: String,
    val name: String,
    val songIds: List<String> = emptyList(),
    val coverUri: String? = null,
) {
    val trackCount: Int get() = songIds.size
}
