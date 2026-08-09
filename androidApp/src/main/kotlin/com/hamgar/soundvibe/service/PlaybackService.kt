package com.hamgar.soundvibe.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.hamgar.soundvibe.MainActivity
import com.hamgar.soundvibe.data.player.AudioPlayer
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import org.koin.android.ext.android.inject

/**
 * Teaches the session that a queue exists.
 *
 * The ExoPlayer underneath only ever holds the *one* track being played — the running order
 * lives in `QueueManager`, which the player knows nothing about. So the system's next and
 * previous buttons, which call `seekToNextMediaItem` on the player, would find a single-item
 * playlist and sit there greyed out.
 *
 * This forwards those calls to the repository instead, which is the same path the in-app
 * transport uses, so both surfaces move through the queue identically — including repeat and
 * shuffle, and including counting the play.
 */
private class QueueBackedPlayer(
    player: Player,
    private val playback: PlaybackRepository,
) : ForwardingPlayer(player) {

    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon().addAll(*SkipCommands).build()

    override fun isCommandAvailable(command: Int): Boolean =
        command in SkipCommands || super.isCommandAvailable(command)

    // Drives whether the system draws the buttons as enabled. Read from the queue rather than
    // hardcoded, so the last track of a queue with repeat off correctly shows no next.
    override fun hasNextMediaItem(): Boolean = playback.queue.value.hasNext
    override fun hasPreviousMediaItem(): Boolean = playback.queue.value.hasPrevious

    override fun seekToNext() = playback.skipNext()
    override fun seekToNextMediaItem() = playback.skipNext()
    override fun seekToPrevious() = playback.skipPrevious()
    override fun seekToPreviousMediaItem() = playback.skipPrevious()

    private companion object {
        val SkipCommands = intArrayOf(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        )
    }
}

/**
 * Keeps playback alive outside the app and publishes it to the system.
 *
 * Two jobs in one, and they are usually confused with each other:
 *
 * 1. **Foreground service.** Android stops a backgrounded process from holding audio; running
 *    as a `mediaPlayback` foreground service is what buys the exemption. Without it, playback
 *    dies shortly after the app leaves the screen.
 * 2. **[MediaSession].** The strip in the notification shade and on the lock screen is drawn
 *    by the *system*, from the metadata and playback state this session publishes — see
 *    `Song.toMediaItem` in `AudioPlayer.android.kt`, which is where the title, artist and
 *    artwork come from. Media3 posts and updates the notification for us, so there is no
 *    notification-building code here.
 *
 * The session wraps the [AudioPlayer] the rest of the app already drives, rather than owning
 * a player of its own. The alternative shape — service owns the player, UI talks to it
 * through a `MediaController` — is the one the Media3 samples use, and it is the better fit
 * once playback needs to outlive the process entirely. It would mean rewriting every call
 * site against an async controller, so this keeps the existing direct-drive player and treats
 * the session as a view onto it.
 */
class PlaybackService : MediaSessionService() {

    private val audioPlayer: AudioPlayer by inject()
    private val playbackRepository: PlaybackRepository by inject()

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val mediaSession = MediaSession.Builder(this, QueueBackedPlayer(audioPlayer.mediaPlayer, playbackRepository))
            // Tapping the notification reopens the app rather than launching a fresh task.
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()
        session = mediaSession

        // Registering the session is what makes any of this work, and it is easy to miss.
        //
        // A MediaSessionService only calls onGetSession() when a MediaController *connects*
        // to it, and this app has none — the UI drives AudioPlayer directly. So a session
        // merely built here is never handed to the service's notification manager: nothing
        // watches the player, no media notification is posted, the service therefore never
        // promotes itself to the foreground, and Android kills the process as soon as the app
        // is closed. Playback stops with nothing left running.
        //
        // addSession() registers it up front, so the notification appears and the foreground
        // promotion happens the moment playback starts, controller or no controller.
        addSession(mediaSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * Swiping the app away stops playback only if it was already paused. A paused service with
     * a lingering notification is the thing users report as "it won't go away"; music that is
     * actually playing should survive the task being dismissed, which is the whole point.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // Only the session is released. The player belongs to the DI graph and outlives this
        // service — releasing it here would leave the app holding a dead ExoPlayer.
        session?.let {
            removeSession(it)
            it.release()
        }
        session = null
        super.onDestroy()
    }
}
