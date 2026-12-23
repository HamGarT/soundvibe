package com.hamgar.soundvibe.data.remote.onlinemusic

import com.hamgar.soundvibe.domain.model.AudioFormat

data class ResolvedOnlineStream(
    val url: String,
    val durationMs: Long,
    val format: AudioFormat,
    val userAgent: String? = null,
)

expect open class OnlineStreamResolver() {
    open suspend fun resolve(videoId: String): ResolvedOnlineStream
}
