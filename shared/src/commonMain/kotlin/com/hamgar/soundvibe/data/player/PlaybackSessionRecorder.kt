package com.hamgar.soundvibe.data.player

import com.hamgar.soundvibe.domain.model.PlaybackSession
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import com.hamgar.soundvibe.domain.repository.PlaybackSessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * How far playback may advance between writes. The player reports position every 500ms, and
 * persisting each tick would be ~120 writes a minute for a value nobody reads until the next
 * launch.
 */
private const val POSITION_WRITE_INTERVAL_MS = 5_000L

/**
 * Keeps the stored [PlaybackSession] in step with what is playing.
 *
 * Records **continuously** rather than on an app-closing callback, because there is no
 * reliable one: a process killed in the background never gets to run shutdown code, on either
 * platform. The cost is that a kill can lose up to [POSITION_WRITE_INTERVAL_MS] of progress —
 * a few seconds off the resume point, which is well inside what "where I left off" means.
 *
 * A track change, a pause, or a resume writes immediately; only position drift is throttled,
 * since that is the only part that changes on its own.
 */
class PlaybackSessionRecorder(
    playbackRepository: PlaybackRepository,
    private val sessionRepository: PlaybackSessionRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

    private var lastSavedSongId: String? = null
    private var lastSavedPositionMs = 0L
    private var lastSavedIsPlaying = false

    init {
        scope.launch {
            combine(
                playbackRepository.playbackState,
                playbackRepository.queue,
            ) { state, queue -> state to queue }
                .collect { (state, queue) ->
                    val song = state.currentSong
                    // Nothing loaded yet. Deliberately not clearing the stored session: an
                    // idle player on a cold start is the state *before* a restore, and
                    // wiping here would delete the very thing about to be read.
                    if (song == null || queue.items.isEmpty()) return@collect

                    val songChanged = song.id != lastSavedSongId
                    val playingChanged = state.isPlaying != lastSavedIsPlaying
                    val drifted = abs(state.positionMs - lastSavedPositionMs) >= POSITION_WRITE_INTERVAL_MS
                    if (!songChanged && !playingChanged && !drifted) return@collect

                    lastSavedSongId = song.id
                    lastSavedPositionMs = state.positionMs
                    lastSavedIsPlaying = state.isPlaying

                    sessionRepository.save(
                        PlaybackSession(
                            songIds = queue.items.map { it.id },
                            currentIndex = queue.currentIndex,
                            positionMs = state.positionMs,
                            shuffle = queue.shuffle,
                            repeatMode = queue.repeatMode,
                        ),
                    )
                }
        }
    }
}
