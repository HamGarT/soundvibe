package com.hamgar.soundvibe.feature.nowplaying

import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.SleepTimer

data class NowPlayingUiState(
    val playback: PlaybackState = PlaybackState.Idle,
    val queue: Queue = Queue.Empty,
    val selectedTab: NowPlayingTab = NowPlayingTab.SONG,
    val isQueueSheetVisible: Boolean = false,
    val isMoreSheetVisible: Boolean = false,
    val isEditInfoSheetVisible: Boolean = false,
    val isPlaylistPickerVisible: Boolean = false,
    /** Every crate, for the picker to list. */
    val playlists: List<Playlist> = emptyList(),
    /** True while a tag write is in flight, including the Android consent dialog. */
    val isSavingMetadata: Boolean = false,
    /** Set when a save failed; cleared on the next attempt or when the editor closes. */
    val metadataError: String? = null,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
    /** From [com.hamgar.soundvibe.domain.model.AppSettings] — the two preferences this
     *  screen honours. */
    val spinRecord: Boolean = true,
    /** True while this phone is sharing its audio for friends to tune into. */
    val isBroadcasting: Boolean = false,
    /** False when the device has no Opus encoder — the share control hides entirely. */
    val canBroadcast: Boolean = false,
    /** Why sharing could not start. Null while nothing is wrong. */
    val broadcastMessage: String? = null,
    val showUtilityRow: Boolean = true,
) {
    val isHiRes: Boolean
        get() = playback.currentSong?.format.let { it == AudioFormat.FLAC || it == AudioFormat.WAV }

    /** The crates the playing track is already in — the picker's ticked rows. */
    val playlistIdsContainingSong: Set<String>
        get() = playback.currentSong?.id?.let { songId ->
            playlists.filter { songId in it.songIds }.mapTo(mutableSetOf()) { it.id }
        } ?: emptySet()

    /**
     * The overflow row's trailing value: the crate's name when there is exactly one, a count
     * past that. Naming every crate would ellipsise into uselessness on a track filed in four.
     */
    val playlistLabel: String
        get() {
            val songId = playback.currentSong?.id ?: return "None"
            val containing = playlists.filter { songId in it.songIds }
            return when (containing.size) {
                0 -> "None"
                1 -> containing.single().name
                else -> "${containing.size} playlists"
            }
        }
}
