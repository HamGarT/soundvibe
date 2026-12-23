package com.hamgar.soundvibe.data.remote.onlinemusic

actual open class OnlineStreamResolver actual constructor() {
    actual open suspend fun resolve(videoId: String): ResolvedOnlineStream {
        throw YtMusicException("Online playback is not supported on iOS yet")
    }
}
