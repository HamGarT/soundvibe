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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LOG = "PlaybackRepositoryImpl"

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

    /**
     * The in-flight resolution of an online track, cancelled by whatever plays next.
     *
     * Resolving means a network round trip before anything is audible, and a second tap while
     * one is out is a decision, not a queue: the later tap wins, the earlier answer is
     * discarded before it can reach the player. Without this, two resolves racing would play
     * whichever googlevideo host answered first — not the song that was pressed.
     */
    private var startJob: Job? = null

    init {
        // Auto-advance. The player knows a track finished but nothing about what follows it;
        // the queue knows the order but not when to move. This is the seam between them.
        //
        // Routing it through [skipNext] rather than a special end-of-track path is what makes
        // repeat work: QueueManager.next() returns the *same* index under RepeatMode.ONE, the
        // next one under OFF, and wraps under ALL. One rule, and the end of a track behaves
        // exactly like pressing next.
        audioPlayer.onTrackEnded = { skipNext() }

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
        start(song)
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        queueManager.set(songs, startIndex)?.let(::start)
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
        queueManager.setShuffle(shuffle)
        queueManager.setRepeatMode(repeatMode)
        // prepare, not start: a restore loads the track paused and must not count as a play.
        audioPlayer.prepare(song, positionMs)
    }

    override fun togglePlayPause() = audioPlayer.togglePlayPause()
    override fun seekTo(positionMs: Long) = audioPlayer.seekTo(positionMs)
    override fun setSpeed(speed: PlaybackSpeed) = audioPlayer.setSpeed(speed)
    override fun skipNext() { queueManager.next()?.let(::start) }
    override fun skipPrevious() { queueManager.previous()?.let(::start) }
    override fun skipToIndex(index: Int) { queueManager.jumpTo(index)?.let(::start) }
    override fun setShuffle(enabled: Boolean) = queueManager.setShuffle(enabled)
    override fun setRepeatMode(mode: RepeatMode) = queueManager.setRepeatMode(mode)

    override fun stop() {
        // Stop means stop, including for a track that has not finished resolving yet.
        startJob?.cancel()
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
     * Local files still play synchronously, exactly as they always did: the [Song] they
     * arrive in is already playable. An online track is not — its [Song.uri] is a `ytmusic:`
     * marker until [OnlineMusicRepository.resolveStream] swaps in a live URL, which is a
     * network round trip and so runs on [startJob], off the calling thread, with the player
     * handed the result on the main dispatcher where ExoPlayer expects to be touched.
     */
    private fun start(song: Song) {
        startJob?.cancel()
        if (!song.isOnline) {
            audioPlayer.play(song)
            scope.launch { listeningStats.recordPlay(song.id, currentTimeMillis()) }
            return
        }

        startJob = scope.launch {
            val playable = try {
                online.resolveStream(song)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                // No stream, no play: the queue and whatever was playing before stay put, and
                // the log says why. The screen that offered the track has no channel back to
                // here, and inventing an error state in the player for one failed tap would
                // be a bigger surface than the failure deserves.
                logDebug(LOG, "resolve failed for ${song.id}: ${failure.message}")
                return@launch
            }
            withContext(Dispatchers.Main) { audioPlayer.play(playable) }
            listeningStats.recordPlay(song.id, currentTimeMillis())
        }
    }
}
