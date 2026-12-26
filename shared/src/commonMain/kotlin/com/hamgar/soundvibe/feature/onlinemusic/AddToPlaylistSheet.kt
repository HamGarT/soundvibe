package com.hamgar.soundvibe.feature.onlinemusic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.usecase.playlist.AddSongToPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RemoveSongFromPlaylistUseCase
import com.hamgar.soundvibe.feature.nowplaying.component.PlaylistPickerSheet
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The crate picker for an online track, wherever it was tapped.
 *
 * A thin host around [PlaylistPickerSheet] rather than a copy of it: the sheet, its ticks,
 * its "New playlist" row and its naming dialog are exactly what Now Playing already shows, and
 * the only new thing here is that the track being filed is a search result rather than the
 * playing song. Reusing it means one picker to maintain and one behaviour to learn.
 *
 * Adding is what makes an online track durable: [AddSongToPlaylistUseCase] writes the snapshot
 * the moment the crate id is stored. Removing deletes only the crate reference; the snapshot
 * stays, because it may still be referenced by the play log.
 *
 * [song] being null hides the sheet. The caller keeps one `pendingSong` for the whole screen
 * and sets it from whichever row was tapped, which is simpler than a sheet per row and lets
 * the list stay a plain list.
 */
@Composable
fun AddToPlaylistSheet(
    song: Song?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val observePlaylists: ObservePlaylistsUseCase = koinInject()
    val addSong: AddSongToPlaylistUseCase = koinInject()
    val removeSong: RemoveSongFromPlaylistUseCase = koinInject()
    val createPlaylist: CreatePlaylistUseCase = koinInject()

    val playlists by observePlaylists().collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // Recomputed from what the crates actually hold, not held as screen state: a crate edited
    // elsewhere while the sheet is open still ticks from the truth.
    val checkedIds = remember(song, playlists) {
        val id = song?.id ?: return@remember emptySet()
        playlists.filter { it.id != LIKED_SONGS_ID && id in it.songIds }.mapTo(mutableSetOf()) { it.id }
    }

    PlaylistPickerSheet(
        visible = song != null,
        playlists = playlists.filterNot { it.id == LIKED_SONGS_ID },
        checkedPlaylistIds = checkedIds,
        onDismiss = onDismiss,
        onTogglePlaylist = { playlistId ->
            val target = song ?: return@PlaylistPickerSheet
            scope.launch {
                if (playlistId in checkedIds) removeSong(playlistId, target.id)
                else addSong(playlistId, target)
            }
        },
        onCreatePlaylist = { name ->
            val target = song ?: return@PlaylistPickerSheet
            scope.launch {
                val playlist = createPlaylist(name)
                addSong(playlist.id, target)
            }
        },
        modifier = modifier,
    )
}
