package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.core.navigation.PendingDeepLink
import com.hamgar.soundvibe.core.network.Server
import com.hamgar.soundvibe.core.network.soundvibeHttpClient
import com.hamgar.soundvibe.data.local.database.DatabaseDriverFactory
import com.hamgar.soundvibe.data.push.PushRegistrar
import com.hamgar.soundvibe.data.push.PushTokens
import com.hamgar.soundvibe.data.remote.auth.AuthApi
import com.hamgar.soundvibe.data.remote.ai.GeminiInsightService
import com.hamgar.soundvibe.data.remote.lyrics.LrclibProvider
import com.hamgar.soundvibe.data.remote.lyrics.LyricsProvider
import com.hamgar.soundvibe.data.remote.lyrics.RemoteLyricsFetcher
import com.hamgar.soundvibe.data.remote.lyrics.SimpmusicProvider
import com.hamgar.soundvibe.data.remote.onlinemusic.OnlineStreamResolver
import com.hamgar.soundvibe.data.remote.onlinemusic.YtMusicApi
import com.hamgar.soundvibe.data.remote.push.DevicesApi
import com.hamgar.soundvibe.data.repository.AuthRepositoryImpl
import com.hamgar.soundvibe.data.streaming.BroadcastClient
import com.hamgar.soundvibe.data.streaming.PresenceAnnouncer
import com.hamgar.soundvibe.data.streaming.PresenceClient
import com.hamgar.soundvibe.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.hamgar.soundvibe.data.local.database.SoundvibeDatabase
import com.hamgar.soundvibe.data.player.PlaybackSessionRecorder
import com.hamgar.soundvibe.data.player.QueueManager
import com.hamgar.soundvibe.data.remote.friends.ActiveHostsApi
import com.hamgar.soundvibe.data.remote.friends.ActiveHostsSocket
import com.hamgar.soundvibe.data.remote.friends.ShareSettingsApi
import com.hamgar.soundvibe.data.repository.ShareSettingsRepositoryImpl
import com.hamgar.soundvibe.domain.repository.ShareSettingsRepository
import com.hamgar.soundvibe.data.remote.friends.FriendsApi
import com.hamgar.soundvibe.data.repository.BroadcastRepositoryImpl
import com.hamgar.soundvibe.data.repository.FriendsRepositoryImpl
import com.hamgar.soundvibe.data.repository.ListeningStatsRepositoryImpl
import com.hamgar.soundvibe.data.repository.LyricsRepositoryImpl
import com.hamgar.soundvibe.data.repository.MusicLibraryRepositoryImpl
import com.hamgar.soundvibe.data.repository.OnlineMusicRepositoryImpl
import com.hamgar.soundvibe.data.repository.OnlineTrackRepositoryImpl
import com.hamgar.soundvibe.data.repository.PlaybackRepositoryImpl
import com.hamgar.soundvibe.data.repository.PlaybackSessionRepositoryImpl
import com.hamgar.soundvibe.data.repository.PlaylistRepositoryImpl
import com.hamgar.soundvibe.data.repository.SearchHistoryRepositoryImpl
import com.hamgar.soundvibe.data.repository.SettingsRepositoryImpl
import com.hamgar.soundvibe.domain.repository.BroadcastRepository
import com.hamgar.soundvibe.domain.repository.FriendsRepository
import com.hamgar.soundvibe.domain.repository.ListeningStatsRepository
import com.hamgar.soundvibe.domain.repository.LyricsRepository
import com.hamgar.soundvibe.domain.repository.MusicLibraryRepository
import com.hamgar.soundvibe.domain.repository.OnlineMusicRepository
import com.hamgar.soundvibe.domain.repository.OnlineTrackRepository
import com.hamgar.soundvibe.domain.repository.PlaybackRepository
import com.hamgar.soundvibe.domain.repository.PlaybackSessionRepository
import com.hamgar.soundvibe.domain.repository.PlaylistRepository
import com.hamgar.soundvibe.domain.repository.PushDeviceRegistry
import com.hamgar.soundvibe.domain.repository.SearchHistoryRepository
import com.hamgar.soundvibe.domain.repository.SettingsRepository
import com.hamgar.soundvibe.domain.usecase.auth.AccessTokenUseCase
import com.hamgar.soundvibe.domain.usecase.auth.LoginUseCase
import com.hamgar.soundvibe.domain.usecase.auth.LogoutUseCase
import com.hamgar.soundvibe.domain.usecase.auth.ObserveAuthStateUseCase
import com.hamgar.soundvibe.domain.usecase.auth.RegisterUseCase
import com.hamgar.soundvibe.domain.usecase.auth.RestoreSessionUseCase
import com.hamgar.soundvibe.domain.usecase.auth.RetryRestoreSessionUseCase
import com.hamgar.soundvibe.domain.usecase.ai.GenerateDailyInsightUseCase
import com.hamgar.soundvibe.domain.usecase.discovery.ClearRecentSearchesUseCase
import com.hamgar.soundvibe.domain.usecase.discovery.ObserveRecentSearchesUseCase
import com.hamgar.soundvibe.domain.usecase.discovery.RecordSearchUseCase
import com.hamgar.soundvibe.domain.usecase.library.DeleteSongUseCase
import com.hamgar.soundvibe.domain.usecase.library.DeleteSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ObserveAlbumsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ObserveSongsUseCase
import com.hamgar.soundvibe.domain.usecase.library.ScanLibraryUseCase
import com.hamgar.soundvibe.domain.usecase.library.UpdateAlbumMetadataUseCase
import com.hamgar.soundvibe.domain.usecase.library.UpdateSongMetadataUseCase
import com.hamgar.soundvibe.domain.usecase.lyrics.GetLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.lyrics.ObserveLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.lyrics.SaveLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadGlobalArtistsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadGlobalSongsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineArtistSectionUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineArtistTracksUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.LoadOnlineCollectionUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.ObserveOnlineTracksUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SaveOnlineTrackUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.playback.AddToQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackNoticesUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObservePlaybackStateUseCase
import com.hamgar.soundvibe.domain.usecase.playback.ObserveQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlayQueueUseCase
import com.hamgar.soundvibe.domain.usecase.playback.PlaySongUseCase
import com.hamgar.soundvibe.domain.usecase.playback.RestorePlaybackSessionUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SeekToUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetPlaybackSpeedUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetRepeatModeUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SetShuffleUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipNextUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipPreviousUseCase
import com.hamgar.soundvibe.domain.usecase.playback.SkipToIndexUseCase
import com.hamgar.soundvibe.domain.usecase.playback.StopPlaybackUseCase
import com.hamgar.soundvibe.domain.usecase.playback.TogglePlayPauseUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.AddSongToPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.CreatePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.DeletePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ObservePlaylistsUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RemoveSongFromPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.RenamePlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.playlist.ReorderPlaylistUseCase
import com.hamgar.soundvibe.domain.usecase.social.AcceptFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.CanBroadcastUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveBroadcastErrorUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveBroadcastStateUseCase
import com.hamgar.soundvibe.domain.usecase.social.StartBroadcastUseCase
import com.hamgar.soundvibe.domain.usecase.social.StopBroadcastUseCase
import com.hamgar.soundvibe.domain.usecase.social.AddFriendByHandleUseCase
import com.hamgar.soundvibe.domain.usecase.social.JoinListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.CancelFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObservePendingRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveSentRequestsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshPresenceUseCase
import com.hamgar.soundvibe.domain.usecase.social.RejectFriendRequestUseCase
import com.hamgar.soundvibe.domain.usecase.social.RemoveFriendUseCase
import com.hamgar.soundvibe.domain.usecase.social.LeaveListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveActiveSessionUseCase
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.settings.UpdateSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.CanFriendListenUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveAudienceExceptionsUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveAudienceUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveListenersUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshAudienceUseCase
import com.hamgar.soundvibe.domain.usecase.social.SetAudienceUseCase
import com.hamgar.soundvibe.domain.usecase.social.SetFriendCanListenUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveSharingUseCase
import com.hamgar.soundvibe.domain.usecase.social.SetSharingUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveLiveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveAllTimeListeningUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveListeningStatsUseCase
import com.hamgar.soundvibe.domain.usecase.stats.ObserveRecentlyPlayedUseCase
import com.hamgar.soundvibe.domain.usecase.stats.RecordPlayUseCase
import org.koin.dsl.module

val appModule = module {
    single { QueueManager() }

    // One driver and one database for the process — see DatabaseDriverFactory.
    single { SoundvibeDatabase(get<DatabaseDriverFactory>().create()) }
    single { get<SoundvibeDatabase>().playEventQueries }
    single { get<SoundvibeDatabase>().songSkipEventQueries }
    single { get<SoundvibeDatabase>().lifetimeListeningQueries }
    single { get<SoundvibeDatabase>().preferenceQueries }
    single { get<SoundvibeDatabase>().playbackSessionQueries }
    single { get<SoundvibeDatabase>().onlineTrackQueries }

    single<MusicLibraryRepository> { MusicLibraryRepositoryImpl(get(), get(), get(), get()) }
    single<PlaybackRepository> { PlaybackRepositoryImpl(get(), get(), get(), get(), get()) }
    single { get<SoundvibeDatabase>().playlistQueries }
    single<PlaylistRepository> { PlaylistRepositoryImpl(get(), get()) }
    // The snapshots of internet tracks the user kept. A single instance: its flow is read by
    // the crate screen, the stats screens and the player's duration lookup at once.
    single<OnlineTrackRepository> { OnlineTrackRepositoryImpl(get()) }
    single<ListeningStatsRepository> { ListeningStatsRepositoryImpl(get(), get(), get(), get(), get()) }
    single { get<SoundvibeDatabase>().lyricLineQueries }
    single { get<SoundvibeDatabase>().lyricDocumentQueries }
    // The two lyric catalogues and the resolver that asks them in the configured order —
    // which is read from settings at call time, not fixed here, so swapping the order needs
    // no new graph. One binding per type rather than a bound list, to keep the graph
    // checkable one entry at a time.
    single { LrclibProvider(get()) }
    single { SimpmusicProvider(get()) }
    single {
        RemoteLyricsFetcher(
            get(),
            listOf<LyricsProvider>(get<LrclibProvider>(), get<SimpmusicProvider>()),
        )
    }
    single<LyricsRepository> { LyricsRepositoryImpl(get(), get(), get(), get()) }
    // A single instance for the process: Settings writes preferences that Now Playing reads.
    single<SettingsRepository> { SettingsRepositoryImpl(get()) }
    // The recent-search strip. Kept in the preference table, but owned by its own repository so
    // the list has one writer and one reader rather than sharing Settings' snapshot.
    single<SearchHistoryRepository> { SearchHistoryRepositoryImpl(get()) }
    single<PlaybackSessionRepository> { PlaybackSessionRepositoryImpl(get()) }
    // Holds a collector for the life of the process, so it must not be a factory.
    single { PlaybackSessionRecorder(get(), get()) }
    // The access token is fetched per call rather than held: they last ~15 minutes and a
    // friends screen stays open longer than that.
    single { FriendsApi(get(), Server.CORE_BASE_URL, get()) }
    single { ActiveHostsApi(get(), get()) }
    single { ActiveHostsSocket(get(), get()) }
    single { ShareSettingsApi(get(), Server.CORE_BASE_URL, get()) }
    single<ShareSettingsRepository> { ShareSettingsRepositoryImpl(get()) }
    single<FriendsRepository> { FriendsRepositoryImpl(get(), get(), get(), get()) }
    single<BroadcastRepository> { BroadcastRepositoryImpl(get(), get()) }

    // Auth is only reached for by the social features; the rest of the app works signed out.
    single { soundvibeHttpClient() }
    single { GeminiInsightService(get()) }
    // Internet music over YouTube Music's InnerTube API. Shares the process-wide client
    // above — the same engine, timeout and JSON config — because there is nothing about a
    // search request that needs its own.
    single { YtMusicApi(get()) }
    single { OnlineStreamResolver() }
    single<OnlineMusicRepository> { OnlineMusicRepositoryImpl(get(), get()) }
    single { AuthApi(get(), Server.CORE_BASE_URL) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
    single { BroadcastClient(get(), CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
    single { PresenceClient(get(), CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
    // Like PlaybackSessionRecorder, holds a collector for the life of the process; AppViewModel
    // resolves it purely to start it.
    single { PresenceAnnouncer(get(), get(), get(), get()) }

    // Push notifications: which device to reach this account on, and where a tap lands.
    single { DevicesApi(get(), Server.CORE_BASE_URL, get()) }
    single { PushTokens() }
    // Another process-long collector, this one watching auth — see PushRegistrar.
    single { PushRegistrar(get(), get(), get()) }
    // The same object under its domain-facing name, so LogoutUseCase can depend on the
    // interface rather than on `data`.
    single<PushDeviceRegistry> { get<PushRegistrar>() }
    single { PendingDeepLink() }

    factory { ObserveSongsUseCase(get()) }
    factory { ObserveAlbumsUseCase(get()) }
    factory { ScanLibraryUseCase(get()) }
    factory { DeleteSongUseCase(get()) }
    factory { DeleteSongsUseCase(get()) }
    factory { UpdateSongMetadataUseCase(get(), get(), get()) }
    factory { UpdateAlbumMetadataUseCase(get(), get(), get()) }

    factory { PlaySongUseCase(get()) }
    factory { PlayQueueUseCase(get()) }
    factory { PlayNextUseCase(get()) }
    factory { AddToQueueUseCase(get()) }
    factory { TogglePlayPauseUseCase(get()) }
    factory { SeekToUseCase(get()) }
    factory { ObservePlaybackStateUseCase(get()) }
    factory { ObservePlaybackNoticesUseCase(get()) }
    factory { ObserveQueueUseCase(get()) }
    factory { SkipNextUseCase(get()) }
    factory { SkipPreviousUseCase(get()) }
    factory { SkipToIndexUseCase(get()) }
    factory { SetShuffleUseCase(get()) }
    factory { SetRepeatModeUseCase(get()) }
    factory { SetPlaybackSpeedUseCase(get()) }
    factory { StopPlaybackUseCase(get()) }
    factory { RestorePlaybackSessionUseCase(get(), get(), get()) }

    factory { ObservePlaylistsUseCase(get()) }
    factory { CreatePlaylistUseCase(get()) }
    factory { RenamePlaylistUseCase(get()) }
    factory { DeletePlaylistUseCase(get()) }
    factory { AddSongToPlaylistUseCase(get(), get()) }
    factory { RemoveSongFromPlaylistUseCase(get()) }
    factory { ReorderPlaylistUseCase(get()) }

    factory { ObserveBroadcastStateUseCase(get()) }
    factory { ObserveBroadcastErrorUseCase(get()) }
    factory { StartBroadcastUseCase(get()) }
    factory { StopBroadcastUseCase(get()) }
    factory { CanBroadcastUseCase(get()) }

    factory { ObserveFriendsUseCase(get()) }
    factory { ObserveLiveFriendsUseCase(get()) }
    factory { ObserveSharingUseCase(get()) }
    factory { ObserveListenersUseCase(get()) }
    factory { ObserveAudienceUseCase(get()) }
    factory { ObserveAudienceExceptionsUseCase(get()) }
    factory { RefreshAudienceUseCase(get()) }
    factory { CanFriendListenUseCase(get()) }
    factory { SetAudienceUseCase(get()) }
    factory { SetFriendCanListenUseCase(get()) }
    factory { SetSharingUseCase(get()) }
    factory { ObservePendingRequestsUseCase(get()) }
    factory { ObserveSentRequestsUseCase(get()) }
    factory { CancelFriendRequestUseCase(get()) }
    factory { RefreshFriendsUseCase(get()) }
    factory { RefreshPresenceUseCase(get()) }
    factory { AddFriendByHandleUseCase(get()) }
    factory { AcceptFriendRequestUseCase(get()) }
    factory { RejectFriendRequestUseCase(get()) }
    factory { RemoveFriendUseCase(get()) }
    factory { ObserveActiveSessionUseCase(get()) }
    factory { JoinListeningSessionUseCase(get()) }
    factory { LeaveListeningSessionUseCase(get()) }

    factory { ObserveListeningStatsUseCase(get()) }
    factory { ObserveAllTimeListeningUseCase(get()) }
    factory { ObserveRecentlyPlayedUseCase(get()) }
    factory { RecordPlayUseCase(get()) }

    factory { ObserveRecentSearchesUseCase(get()) }
    factory { RecordSearchUseCase(get()) }
    factory { ClearRecentSearchesUseCase(get()) }

    factory { GetLyricsUseCase(get()) }
    factory { SaveLyricsUseCase(get()) }
    factory { ObserveLyricsUseCase(get()) }

    factory { ObserveAuthStateUseCase(get()) }
    factory { RestoreSessionUseCase(get()) }
    factory { RetryRestoreSessionUseCase(get()) }
    factory { LoginUseCase(get()) }
    factory { RegisterUseCase(get()) }
    factory { LogoutUseCase(get(), get()) }
    factory { AccessTokenUseCase(get()) }

    factory { ObserveSettingsUseCase(get()) }
    factory { UpdateSettingsUseCase(get()) }
    single { GenerateDailyInsightUseCase(get(), get(), get(), get(), get()) }

    factory { SearchOnlineUseCase(get()) }
    factory { LoadOnlineCollectionUseCase(get()) }
    factory { LoadOnlineArtistTracksUseCase(get()) }
    factory { LoadOnlineArtistSectionUseCase(get()) }
    factory { LoadGlobalArtistsUseCase(get()) }
    factory { LoadGlobalSongsUseCase(get()) }
    factory { ObserveOnlineTracksUseCase(get()) }
    factory { SaveOnlineTrackUseCase(get()) }
}

/** All Koin modules shared across platforms. iOS loads only these; Android additionally
 *  loads a PermissionController module from MainActivity once it has an Activity. */
val sharedModules = listOf(appModule, featureModule, platformModule)
