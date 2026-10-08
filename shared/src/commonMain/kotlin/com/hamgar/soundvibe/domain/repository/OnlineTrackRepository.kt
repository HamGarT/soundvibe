package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

/**
 * The internet tracks this install has decided to keep.
 *
 * Online music is otherwise ephemeral — a search result lives only as long as the screen that
 * found it (see [OnlineMusicRepository]). This is the one place a result becomes durable, and
 * only because something else already needed it to: a crate the user put it in, or a play the
 * stats log recorded. Nothing writes here speculatively.
 *
 * The rows are kept as whole [Song] snapshots rather than ids, because the facts that matter
 * offline — title, artist, duration, artwork — exist nowhere else once the network is gone.
 * The stream URL is deliberately not among them: it expires and is resolved at play time.
 */
interface OnlineTrackRepository {
    /**
     * Every kept online track, as [Song]s.
     *
     * A flow rather than a one-shot read so a crate or a stats screen showing an online track
     * updates the moment the snapshot arrives.
     */
    val tracks: StateFlow<List<Song>>

    /**
     * Keeps [song] if it is an online track, refreshing its snapshot if it was already kept.
     *
     * A local song is ignored: it is already durable on the device, and the library is the
     * place its facts come from.
     */
    suspend fun save(song: Song)
}
