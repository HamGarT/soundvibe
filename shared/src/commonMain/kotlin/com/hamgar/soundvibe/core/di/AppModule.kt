package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.data.local.database.DatabaseDriverFactory
import com.hamgar.soundvibe.data.local.database.SoundvibeDatabase
import com.hamgar.soundvibe.data.player.QueueManager
import com.hamgar.soundvibe.data.remote.friends.FriendsRealtimeSource
import com.hamgar.soundvibe.data.repository.FriendsRepositoryImpl
import com.hamgar.soundvibe.data.repository.ListeningStatsRepositoryImpl
import com.hamgar.soundvibe.data.repository.LyricsRepositoryImpl
import com.hamgar.soundvibe.data.repository.MusicLibraryRepositoryImpl
import com.hamgar.soundvibe.data.repository.PlaybackRepositoryImpl
import com.hamgar.soundvibe.data.repository.PlaylistRepositoryImpl
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import com.hamgar.soundvibe.domain.repository.LyricsRepository
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import com.hamgar.soundvibe.domain.repository.PlaylistRepository
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.lyrics.GetLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObserveQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlaySongUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetRepeatModeUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipPreviousUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipToIndexUseCase
import com.hamgar.soundvibe.domain.usecase.playback.TogglePlayPauseUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.AddSongToPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.DeletePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RemoveSongFromPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ReorderPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.social.JoinListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.LeaveListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveActiveSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.RecordPlayUseCase
import org.koin.dsl.module

val appModule = module {
    single { QueueManager() }

    // One driver and one database for the process — see DatabaseDriverFactory.
    single { SoundvibeDatabase(get<DatabaseDriverFactory>().create()) }
    single { get<SoundvibeDatabase>().playEventQueries }

    single<MusicLibraryRepository> { MusicLibraryRepositoryImpl(get()) }
    single<PlaybackRepository> { PlaybackRepositoryImpl(get(), get()) }
    single<PlaylistRepository> { PlaylistRepositoryImpl() }
    single<ListeningStatsRepository> { ListeningStatsRepositoryImpl(get(), get()) }
    single<LyricsRepository> { LyricsRepositoryImpl() }
    single { FriendsRealtimeSource() }
    single<FriendsRepository> { FriendsRepositoryImpl(get()) }

    factory { ObserveSongsUseCase(get()) }
    factory { ObserveAlbumsUseCase(get()) }
    factory { ScanLibraryUseCase(get()) }

    factory { PlaySongUseCase(get()) }
    factory { PlayQueueUseCase(get()) }
    factory { TogglePlayPauseUseCase(get()) }
    factory { SeekToUseCase(get()) }
    factory { ObservePlaybackStateUseCase(get()) }
    factory { ObserveQueueUseCase(get()) }
    factory { SkipNextUseCase(get()) }
    factory { SkipPreviousUseCase(get()) }
    factory { SkipToIndexUseCase(get()) }
    factory { SetShuffleUseCase(get()) }
    factory { SetRepeatModeUseCase(get()) }

    factory { ObservePlaylistsUseCase(get()) }
    factory { CreatePlaylistUseCase(get()) }
    factory { DeletePlaylistUseCase(get()) }
    factory { AddSongToPlaylistUseCase(get()) }
    factory { RemoveSongFromPlaylistUseCase(get()) }
    factory { ReorderPlaylistUseCase(get()) }

    factory { ObserveFriendsUseCase(get()) }
    factory { ObserveActiveSessionUseCase(get()) }
    factory { JoinListeningSessionUseCase(get()) }
    factory { LeaveListeningSessionUseCase(get()) }

    factory { ObserveListeningStatsUseCase(get()) }
    factory { RecordPlayUseCase(get()) }

    factory { GetLyricsUseCase(get()) }
}

/** All Koin modules shared across platforms. iOS loads only these; Android additionally
 *  loads a PermissionController module from MainActivity once it has an Activity. */
val sharedModules = listOf(appModule, featureModule, platformModule)
