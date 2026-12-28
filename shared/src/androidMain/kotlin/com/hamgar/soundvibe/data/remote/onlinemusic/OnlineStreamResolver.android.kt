package com.hamgar.soundvibe.data.remote.onlinemusic

import com.hamgar.soundvibe.domain.model.AudioFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal const val YOUTUBE_STREAM_USER_AGENT =
    "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"

actual open class OnlineStreamResolver actual constructor() {

    actual open suspend fun resolve(videoId: String): ResolvedOnlineStream = withContext(Dispatchers.IO) {
        ensureInitialized()
        val url = "https://www.youtube.com/watch?v=$videoId"
        val info = try {
            StreamInfo.getInfo(ServiceList.YouTube, url)
        } catch (e: ExtractionException) {
            throw YtMusicException(e.message ?: "Could not extract stream")
        } catch (e: IOException) {
            throw YtMusicException(e.message ?: "Could not extract stream")
        }

        val stream = pickReachableAudio(info.audioStreams)
            ?: throw YtMusicException("No playable audio stream found")
        val resolvedUrl = stream.content.orEmpty().ifBlank { stream.url.orEmpty() }
        if (resolvedUrl.isBlank()) throw YtMusicException("No playable audio stream found")

        ResolvedOnlineStream(
            url = resolvedUrl,
            durationMs = info.duration.coerceAtLeast(0L) * 1000L,
            format = stream.toAudioFormat(),
            userAgent = YOUTUBE_STREAM_USER_AGENT,
        )
    }

    private fun pickReachableAudio(streams: List<AudioStream>): AudioStream? {
        if (streams.isEmpty()) return null
        val mp4 = streams.filter { it.format?.name?.contains("M4A", true) == true || it.format?.mimeType?.contains("audio/mp4", true) == true }
        val webm = streams.filter { it.format?.name?.contains("WEBMA", true) == true || it.format?.mimeType?.contains("audio/webm", true) == true }
        val ordered = (mp4.sortedByDescending { it.averageBitrate } +
            webm.sortedByDescending { it.averageBitrate } +
            streams.sortedByDescending { it.averageBitrate }).distinctBy { stream ->
                stream.content.orEmpty().ifBlank { stream.url.orEmpty() }
            }
        var unverified: AudioStream? = null
        for (stream in ordered) {
            val url = stream.content.orEmpty().ifBlank { stream.url.orEmpty() }
            if (url.isBlank()) continue
            when (probe(url)) {
                ProbeResult.REACHABLE -> return stream
                ProbeResult.UNKNOWN -> if (unverified == null) unverified = stream
                ProbeResult.REFUSED -> Unit
            }
        }
        return unverified
    }

    private enum class ProbeResult { REACHABLE, REFUSED, UNKNOWN }

    private fun probe(url: String): ProbeResult = try {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
            instanceFollowRedirects = true
            setRequestProperty("Range", "bytes=0-0")
            setRequestProperty("User-Agent", YOUTUBE_STREAM_USER_AGENT)
            setRequestProperty("Referer", "https://www.youtube.com/")
        }
        try {
            if (connection.responseCode in 200..299) ProbeResult.REACHABLE else ProbeResult.REFUSED
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        ProbeResult.UNKNOWN
    }

    private fun AudioStream.toAudioFormat(): AudioFormat {
        val mime = format?.mimeType.orEmpty().lowercase()
        val name = format?.name.orEmpty().lowercase()
        return when {
            "webm" in mime || "webm" in name || "opus" in mime -> AudioFormat.OPUS
            "mp4" in mime || "m4a" in name || "aac" in mime -> AudioFormat.M4A
            else -> AudioFormat.OTHER
        }
    }

    private companion object {
        @Volatile private var initialized = false

        fun ensureInitialized() {
            if (initialized) return
            synchronized(this) {
                if (initialized) return
                NewPipe.init(SimpleDownloader(), Localization.DEFAULT)
                initialized = true
            }
        }
    }
}

private class SimpleDownloader : Downloader() {
    override fun execute(request: Request): Response {
        val method = request.httpMethod()
        val url = URL(request.url())
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", YOUTUBE_STREAM_USER_AGENT)
            request.headers().forEach { (name, values) ->
                values.firstOrNull()?.let { setRequestProperty(name, it) }
                values.drop(1).forEach { value -> addRequestProperty(name, value) }
            }
        }

        val body = request.dataToSend()
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body) }
        }

        val status = connection.responseCode
        val stream = runCatching { connection.inputStream }.getOrNull() ?: connection.errorStream
        val responseBody = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val headers = connection.headerFields
            .filterKeys { it != null }
            .mapValues { (_, values) -> values.filterNotNull() }

        return Response(status, connection.responseMessage.orEmpty(), headers, responseBody, request.url())
    }
}
