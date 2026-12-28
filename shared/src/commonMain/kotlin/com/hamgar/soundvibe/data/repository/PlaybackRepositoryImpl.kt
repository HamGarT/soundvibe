package com.hamgar.soundvibe.data.repository

import com.hamgar.soundvibe.core.common.currentTimeMillis
import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.data.player.QueueManager
import com.hamgar.soundvibe.domain.model.PlaybackSpeed
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.RepeatMode
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.isOnline
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LOG = "PlaybackRepositoryImpl"

internal fun PlaybackState.earlySkippedSong(queuedSongId: String?): Song? {
    val song = currentSong?.takeIf { it.id == queuedSongId } ?: return null
    val duration = durationMs.takeIf { it > 0 } ?: song.durationMs
    return song.takeIf { duration > 0 && positionMs >= 0 && positionMs < duration * 0.30 }
}

class PlaybackRepositoryImpl(
    private val audioPlayer: AudioPlayer,
    private val queueManager: QueueManager,
    private val listeningStats: ListeningStatsRepository,
    private val settings: SettingsRepository,
    private val online: OnlineMusicRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : PlaybackRepository {

    override val playbackState: StateFlow<PlaybackState> = audioPlayer.state
    override val queue: StateFlow<Queue> = queueManager.queue
    private val activePlay = MutableStateFlow<Pair<String, Long>?>(null)

    override fun startedAtEpochMs(songId: String): Long? =
        activePlay.value?.takeIf { it.first == songId }?.second

    /**
     * One-shot notices for the UI — see [PlaybackRepository.notices].
     *
     * A shared flow with room for one undelivered notice and no replay: a snackbar draws what
     * is there as soon as it can, a burst of failures behind it collapses to the latest, and
     * nothing reappears on a rotation.
     */
    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 1)
    override val notices: Flow<String> = _notices.asSharedFlow()

    /**
     * The in-flight resolution of an online track, cancelled by whatever plays next.
     *
     * Resolving means a network round trip before anything is audible, and a second tap while
     * one is out is a decision, not a queue: the later tap wins, the earlier answer is
     * discarded before it can reach the player. Without this, two resolves racing would play
     * whichever googlevideo host answered first — not the song that was pressed.
     */
    private var startJob: Job? = null

    /**
     * How many online tracks in a row have failed to resolve.
     *
     * A query built from a mixed crate can hold a result whose video has since been taken
     * down; one dead track should skip to the next rather than end the listening session. The
     * count is what stops a queue of only-dead tracks from spinning through itself forever:
     * once every item has failed, playback stops. Reset the moment anything actually plays.
     */
    private var consecutiveResolveFailures = 0

    /**
     * Whether the current stretch of unplayable tracks has already been reported.
     *
     * Reset the moment anything actually plays. What it guards: a queue of dead online tracks
     * failing one after another must not queue one snackbar per track.
     */
    private var notifiedUnplayable = false

    /** A refused stream gets the extractor, then one fresh player URL. Never retry forever. */
    private enum class StreamAttempt { PRIMARY, EXTRACTOR, FRESH_PRIMARY }
    private var streamAttempt = StreamAttempt.PRIMARY
    private var retryPositionMs = 0L

    init {
        audioPlayer.onTrackEnded = {
            val finished = audioPlayer.state.value.currentSong
            queueManager.next()?.let { next ->
                if (finished != null && finished.isOnline && next.id == finished.id) {
                    // Keep the media item that just played, including its resolved stream.
                    streamAttempt = StreamAttempt.PRIMARY
                    retryPositionMs = 0L
                    audioPlayer.replay()
                    recordPlayFor(finished, markPlaybackStarted(finished))
                } else {
                    start(next)
                }
            }
        }
        audioPlayer.onPlaybackError = onPlaybackError@{ error ->
            val song = audioPlayer.state.value.currentSong ?: return@onPlaybackError
            if (song.isOnline && error.startsWith("HTTP 403")) {
                val nextAttempt = when (streamAttempt) {
                    StreamAttempt.PRIMARY -> StreamAttempt.EXTRACTOR
                    StreamAttempt.EXTRACTOR -> StreamAttempt.FRESH_PRIMARY
                    StreamAttempt.FRESH_PRIMARY -> null
                }
                if (nextAttempt != null) {
                    retryPositionMs = maxOf(retryPositionMs, audioPlayer.state.value.positionMs)
                    logDebug(LOG, "stream URL refused for ${song.id}; retrying with $nextAttempt")
                    start(song, attempt = nextAttempt, resumePositionMs = retryPositionMs)
                    return@onPlaybackError
                }
            }
            resolveFailed(song, RuntimeException(error))
        }

        // The equaliser is a preference the *player* has to hear about, and this is the one
        // place that already holds both. Pushing it from the screen instead would leave the
        // curve unapplied for anyone who never opened the equaliser — including on a cold
        // start, where the stored curve has to reach the engine before the first track does.
        //
        // Collected for the life of the process rather than while a screen is subscribed:
        // playback outlives every screen, and so must the curve it is playing through.
        scope.launch {
            settings.settings
                .map { it.equalizer }
                .distinctUntilChanged()
                .collect(audioPlayer::setEqualizer)
        }

        // The sleep timer, which until now was a number the UI showed and nothing acted on.
        //
        // Restarted from zero every time the setting changes, including when the same length
        // is chosen again — picking "30m" an hour into the evening means half an hour from
        // *now*, not half an hour from whenever it was first set.
        scope.launch {
            settings.settings
                .map { it.sleepTimer }
                .distinctUntilChanged()
                .collectLatest { timer -> runSleepTimer(timer) }
        }
    }

    /**
     * Waits out one sleep timer and pauses.
     *
     * `collectLatest` above cancels this the moment the setting changes, which is what makes
     * "off" and "a different length" both work without any bookkeeping here.
     *
     * The clock runs whether or not anything is playing. A timer that only counted while audio
     * was running would keep the phone awake through a paused track and fire at an hour the
     * user never asked for; "in 30 minutes, stop" is a promise about the room, not about the
     * queue.
     *
     * Pausing rather than stopping is deliberate: the queue, the track and the position all
     * survive, so the morning's first tap is play rather than finding the album again.
     */
    private suspend fun runSleepTimer(timer: SleepTimer) {
        val minutes = timer.minutes ?: return
        delay(minutes * 60_000L)
        audioPlayer.pause()
        // Cleared once spent, so the row does not keep claiming a countdown that has already
        // happened — and so choosing the same length again restarts it.
        settings.update { it.copy(sleepTimer = SleepTimer.OFF) }
    }

    override fun play(song: Song) {
        queueManager.set(listOf(song), 0)
        streamAttempt = StreamAttempt.PRIMARY
        start(song)
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        queueManager.set(songs, startIndex)?.let(::start)
    }

    override fun playNext(song: Song) {
        queueManager.insertNext(song)
        start(song)
        _notices.tryEmit("Playing next")
    }

    override fun addToQueue(song: Song) {
        // Queuing onto nothing is starting a play, not scheduling one — a queue that sat
        // silently as a list until the user pressed play would be a second concept to learn.
        val startsNow = queueManager.add(song) != null
        if (startsNow) start(song)
        _notices.tryEmit("Added to queue")
    }

    override fun restore(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
    ) {
        // A restore arriving while an online resolve is still out would be played over the
        // moment the answer lands — and the resolve's caller believed it had been superseded.
        startJob?.cancel()
        val song = queueManager.set(songs, startIndex) ?: return
        activePlay.value = null
        queueManager.setShuffle(shuffle)
        queueManager.setRepeatMode(repeatMode)
        // prepare, not start: a restore loads the track paused and must not count as a play.
        audioPlayer.prepare(song, positionMs)
    }

    override fun togglePlayPause() {
        val state = playbackState.value
        val song = state.currentSong
        if (!state.isPlaying && song != null && startedAtEpochMs(song.id) == null) markPlaybackStarted(song)
        audioPlayer.togglePlayPause()
    }
    override fun seekTo(positionMs: Long) = audioPlayer.seekTo(positionMs)
    override fun setSpeed(speed: PlaybackSpeed) = audioPlayer.setSpeed(speed)
    override fun skipNext(recordSkip: Boolean) {
        val skipped = if (recordSkip) playbackState.value.earlySkippedSong(queue.value.currentSong?.id) else null
        val next = queueManager.next() ?: return
        if (skipped != null) {
            val skippedAt = currentTimeMillis()
            scope.launch {
                try {
                    listeningStats.recordSkip(skipped, skippedAt)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    logDebug(LOG, "Could not record early skip")
                }
            }
        }
        start(next)
    }
    override fun skipPrevious() { queueManager.previous()?.let(::start) }
    override fun skipToIndex(index: Int) { queueManager.jumpTo(index)?.let(::start) }
    override fun setShuffle(enabled: Boolean) = queueManager.setShuffle(enabled)
    override fun setRepeatMode(mode: RepeatMode) = queueManager.setRepeatMode(mode)

    override fun stop() {
        // Stop means stop, including for a track that has not finished resolving yet.
        startJob?.cancel()
        activePlay.value = null
        audioPlayer.stop()
    }

    override fun refreshSongMetadata(song: Song) {
        queueManager.replaceSong(song)
        audioPlayer.refreshMetadata(song)
    }

    /**
     * The single point at which a track actually begins, and therefore the only place a play
     * is counted.
     *
     * Counting here rather than at the call sites is what makes the figure mean "listens"
     * instead of "taps". Every route in — a tap, auto-advance, a repeat replaying the same
     * track, skipping forward or back — arrives here and counts once. Equally, the skips
     * above only reach it when the queue actually yielded a track, so pressing next at the
     * end of a queue with repeat off counts nothing, because nothing plays.
     *
     * Both branches run on [startJob], and both touch the player on the main dispatcher,
     * where ExoPlayer insists on being reached. That insistence is why a local file — which
     * needs no resolving — still takes the coroutine rather than playing on the caller's
     * thread: a resolve failure skips forward from the resolve coroutine's own (Default)
     * thread, and playing the next track there would throw "Player is accessed on the wrong
     * thread". Routing every play through [Dispatchers.Main] makes the caller's thread
     * irrelevant. An online track is also handed its live URL on [startJob], off the calling
     * thread, because resolving is a network round trip.
     */
    private fun start(
        song: Song,
        attempt: StreamAttempt = StreamAttempt.PRIMARY,
        resumePositionMs: Long = 0L,
    ) {
        streamAttempt = attempt
        if (attempt == StreamAttempt.PRIMARY) retryPositionMs = 0L
        startJob?.cancel()
        startJob = scope.launch {
            if (!song.isOnline) {
                consecutiveResolveFailures = 0
                val playedAt = withContext(Dispatchers.Main) {
                    audioPlayer.play(song)
                    markPlaybackStarted(song)
                }
                recordPlayFor(song, playedAt)
                return@launch
            }

            val playable = try {
                // A second immediate request can hit the same temporarily refused endpoint.
                if (attempt == StreamAttempt.FRESH_PRIMARY) delay(750)
                if (attempt == StreamAttempt.EXTRACTOR) online.resolveStreamFallback(song)
                else online.resolveStream(song)
            } catch (cancellation: CancellationException) {
                // Only a genuine cancel of *this* job — a newer play overriding it — should
                // end the coroutine silently. Any other CancellationException (a timeout the
                // network stack surfaced as one) is a failure like any other and falls through
                // to the handling below: this scope has no uncaught-exception handler, so a
                // stray rethrow would close the app.
                if (!isActive) return@launch
                if (attempt != StreamAttempt.FRESH_PRIMARY) {
                    start(song, StreamAttempt.FRESH_PRIMARY, resumePositionMs)
                } else {
                    resolveFailed(song, cancellation)
                }
                return@launch
            } catch (failure: Throwable) {
                // `Exception` would cover the IOExceptions a dead or slow connection raises;
                // `Throwable` also keeps an Error from taking the process down over a tap on
                // a play row.
                if (attempt != StreamAttempt.FRESH_PRIMARY) {
                    logDebug(LOG, "stream lookup failed for ${song.id}: ${failure.message}; refreshing player URL")
                    start(song, StreamAttempt.FRESH_PRIMARY, resumePositionMs)
                } else {
                    resolveFailed(song, failure)
                }
                return@launch
            }
            consecutiveResolveFailures = 0
            notifiedUnplayable = false
            val playedAt = withContext(Dispatchers.Main) {
                audioPlayer.play(playable)
                if (resumePositionMs > 0) audioPlayer.seekTo(resumePositionMs)
                if (attempt == StreamAttempt.PRIMARY || startedAtEpochMs(playable.id) == null) {
                    markPlaybackStarted(playable)
                } else null
            }
            logDebug(LOG, "resolved ${playable.uri}")
            if (attempt == StreamAttempt.PRIMARY && playedAt != null) recordPlayFor(playable, playedAt)
        }
    }

    /**
     * Files the play so it counts towards the stats.
     *
     * On its own coroutine rather than inline in [start]: a play is fire-and-forget, and a
     * rapid skip ahead would otherwise cancel it along with the [startJob] it rode in on,
     * under-recording a listening session.
     */
    private fun recordPlayFor(song: Song, playedAt: Long) {
        scope.launch { listeningStats.recordPlay(song, playedAt) }
    }

    private fun markPlaybackStarted(song: Song): Long {
        val startedAt = currentTimeMillis()
        activePlay.value = song.id to startedAt
        return startedAt
    }

    /**
     * A track that never became playable: reported once per frustrated stretch, and skipped —
     * bounded by the queue's own length — so a queue holding only dead results stops instead
     * of cycling through itself forever.
     */
    private fun resolveFailed(song: Song, failure: Throwable) {
        logDebug(LOG, "resolve/play failed for ${song.id}: ${failure.message}")
        consecutiveResolveFailures += 1

        if (!notifiedUnplayable) {
            notifiedUnplayable = true
            val reason = failure.message?.takeIf { it.isNotBlank() } ?: "check your connection"
            _notices.tryEmit("Couldn't play \"${song.title}\" — $reason")
        }

        // The screen that offered the track has no channel back to here, and inventing an
        // error state in the player for one failed tap would be a bigger surface than the
        // failure deserves.
        if (consecutiveResolveFailures < queueManager.queue.value.items.size) {
            skipNext(recordSkip = false)
        }
    }
}
