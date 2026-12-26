package com.hamgar.soundvibe.feature.nowplaying

import com.hamgar.soundvibe.core.navigation.NowPlayingTab
import com.hamgar.soundvibe.domain.model.AudioFormat
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import com.hamgar.soundvibe.domain.model.Friend
import com.hamgar.soundvibe.domain.model.ShareAudience
import com.hamgar.soundvibe.domain.model.PlaybackState
import com.hamgar.soundvibe.domain.model.Playlist
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.model.Queue
import com.hamgar.soundvibe.domain.model.SleepTimer

data class NowPlayingUiState(
    val playback: PlaybackState = PlaybackState.Idle,
    val queue: Queue = Queue.Empty,
    val selectedTab: NowPlayingTab = NowPlayingTab.SONG,
    val isQueueSheetVisible: Boolean = false,
    val isMoreSheetVisible: Boolean = false,
    val isEditInfoSheetVisible: Boolean = false,
    /** True once the tag editor holds a picture waiting to be saved with the fields. */
    val hasPickedCover: Boolean = false,
    val isPlaylistPickerVisible: Boolean = false,
    /** The equaliser panel, opened from the mark in the utility row. */
    val isEqualizerVisible: Boolean = false,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    /** Every crate, for the picker to list. */
    val playlists: List<Playlist> = emptyList(),
    /** True while a tag write is in flight, including the Android consent dialog. */
    val isSavingMetadata: Boolean = false,
    /** Set when a save failed; cleared on the next attempt or when the editor closes. */
    val metadataError: String? = null,
    val sleepTimer: SleepTimer = SleepTimer.OFF,
    /** Playback appearance preferences from [com.hamgar.soundvibe.domain.model.AppSettings]. */
    val spinRecord: Boolean = true,
    val turntablePlayer: Boolean = false,
    /** The app's chosen background image, shared by the Song and Lyrics views. */
    val backgroundImagePath: String? = null,
    val backgroundScrim: Int = 30,
    val backgroundFrostedStrength: Int = 0,
    /** True while audio is actually leaving the phone, which happens only once a friend tunes in. */
    val isBroadcasting: Boolean = false,
    /**
     * True when the user has chosen to let friends see this and join.
     *
     * Separate from [isBroadcasting] because being visible is cheap and being heard is not: the
     * phone stays quiet until somebody is actually listening.
     */
    val isSharing: Boolean = false,
    /**
     * Who is listening right now, as user ids, reported by signaling.
     *
     * The phone never joins its own room — it only pushes audio at it — so it cannot count
     * this for itself; the server says so over the presence socket.
     */
    val listeners: List<String> = emptyList(),
    /** Who may hear this user, as chosen in the audience sheet. */
    val audience: ShareAudience = ShareAudience.Everyone,
    val isAudienceSheetVisible: Boolean = false,
    /** The friend list the audience sheet toggles, and who is currently allowed. */
    val audienceFriends: List<Friend> = emptyList(),
    val audienceAllowed: Set<String> = emptySet(),
    /** False when the device has no Opus encoder — the share control hides entirely. */
    val canBroadcast: Boolean = false,
    /** Why sharing could not start. Null while nothing is wrong. */
    val broadcastMessage: String? = null,
    val showUtilityRow: Boolean = true,
) {
    val isCurrentSongLiked: Boolean
        get() = playback.currentSong?.id?.let { songId ->
            playlists.any { it.id == LIKED_SONGS_ID && songId in it.songIds }
        } ?: false

    /** What the "Who can listen" row shows without opening the sheet. */
    val audienceLabel: String
        get() = when (audience) {
            ShareAudience.Everyone -> if (audienceAllowed.size < audienceFriends.size) {
                // Naming the count matters: "Everyone" on a row where somebody is blocked
                // would be a quiet lie, and this is the setting where that costs most.
                "Everyone but ${audienceFriends.size - audienceAllowed.size}"
            } else {
                "Everyone"
            }
            ShareAudience.Chosen -> when (audienceAllowed.size) {
                0 -> "No one chosen"
                1 -> "1 person"
                else -> "${audienceAllowed.size} people"
            }
            ShareAudience.NoOne -> "Only me"
        }

    val isHiRes: Boolean
        get() = playback.currentSong?.format.let { it == AudioFormat.FLAC || it == AudioFormat.WAV }

    /** The crates the playing track is already in — the picker's ticked rows. */
    val playlistIdsContainingSong: Set<String>
        get() = playback.currentSong?.id?.let { songId ->
            playlists.filter { !it.isLikedSongs && songId in it.songIds }.mapTo(mutableSetOf()) { it.id }
        } ?: emptySet()

    /**
     * The overflow row's trailing value: the crate's name when there is exactly one, a count
     * past that. Naming every crate would ellipsise into uselessness on a track filed in four.
     */
    val playlistLabel: String
        get() {
            val songId = playback.currentSong?.id ?: return "None"
            val containing = playlists.filter { !it.isLikedSongs && songId in it.songIds }
            return when (containing.size) {
                0 -> "None"
                1 -> containing.single().name
                else -> "${containing.size} playlists"
            }
        }
}
