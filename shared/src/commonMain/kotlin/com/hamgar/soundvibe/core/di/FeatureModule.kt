package com.hamgar.soundvibe.core.di

import com.hamgar.soundvibe.AppViewModel
import com.hamgar.soundvibe.feature.albums.detail.AlbumDetailViewModel
import com.hamgar.soundvibe.feature.auth.AuthViewModel
import com.hamgar.soundvibe.feature.discovery.DiscoveryCategoryViewModel
import com.hamgar.soundvibe.feature.friends.FriendsViewModel
import com.hamgar.soundvibe.feature.friends.sent.SentRequestsViewModel
import com.hamgar.soundvibe.feature.home.HomeViewModel
import com.hamgar.soundvibe.feature.lyricseditor.LyricsEditorViewModel
import com.hamgar.soundvibe.feature.nowplaying.NowPlayingViewModel
import com.hamgar.soundvibe.feature.nowplaying.library.NowPlayingLibraryViewModel
import com.hamgar.soundvibe.feature.nowplaying.lyrics.LyricsViewModel
import com.hamgar.soundvibe.feature.onlinemusic.OnlineArtistShelfViewModel
import com.hamgar.soundvibe.feature.onlinemusic.OnlineTracksViewModel
import com.hamgar.soundvibe.feature.onlinesearch.OnlineSearchViewModel
import com.hamgar.soundvibe.feature.player.PlayerViewModel
import com.hamgar.soundvibe.feature.playlists.PlaylistsViewModel
import com.hamgar.soundvibe.feature.playlists.detail.PlaylistDetailViewModel
import com.hamgar.soundvibe.feature.insight.DailyInsightViewModel
import com.hamgar.soundvibe.feature.settings.SettingsViewModel
import com.hamgar.soundvibe.feature.settings.advanced.AdvancedAppearanceViewModel
import com.hamgar.soundvibe.feature.songs.SongsViewModel
import com.hamgar.soundvibe.feature.topsongs.TopSongsViewModel
import com.hamgar.soundvibe.feature.topsongs.ListeningRecapViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val featureModule = module {
    viewModel { AppViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { PlayerViewModel(get(), get(), get()) }
    viewModel {
        HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModel { SongsViewModel(get(), get(), get(), get(), get()) }
    viewModel { PlaylistsViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }

    // Scoped to one album, like the crate page above: the key is the grouping key
    // `ObserveAlbumsUseCase` derived, handed in as `parametersOf(albumId)`.
    viewModel { params -> AlbumDetailViewModel(params.get(), get(), get(), get(), get(), get()) }

    // The only view model taking a runtime argument: the crate it is showing, handed in by
    // the screen as `koinViewModel { parametersOf(playlistId) }`.
    viewModel { params ->
        PlaylistDetailViewModel(
            params.get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
        )
    }
    viewModel { TopSongsViewModel(get(), get()) }
    viewModel { ListeningRecapViewModel(get(), get(), get()) }
    viewModel { OnlineSearchViewModel(get(), get(), get(), get(), get(), get(), get()) }

    // Scoped to one category, like the album and crate pages: the catalog id is handed in by
    // the screen as `koinViewModel { parametersOf(categoryId) }`.
    viewModel { params -> DiscoveryCategoryViewModel(params.get(), get(), get(), get()) }

    // One view model for both internet pages. The argument is which kind (an album id or a
    // channel id), handed in by `koinViewModel { parametersOf(source) }`; the resolved name,
    // byline and cover come from navigation, so dedup keying on the argument also separates
    // e.g. two cooked albums that share a title.
    viewModel { params -> OnlineTracksViewModel(params.get(), get(), get(), get(), get()) }

    // Scoped to one artist shelf: the browse id and params are handed in by the See-all screen
    // as `koinViewModel { parametersOf(source) }`.
    viewModel { params -> OnlineArtistShelfViewModel(params.get(), get()) }
    viewModel {
        FriendsViewModel(
            get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(),
            get(), get(),
        )
    }
    viewModel { SentRequestsViewModel(get(), get(), get()) }
    viewModel { AuthViewModel(get(), get()) }
    viewModel {
        NowPlayingViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(),
        )
    }
    viewModel { NowPlayingLibraryViewModel(get(), get()) }
    viewModel { LyricsViewModel(get(), get(), get(), get()) }
    viewModel { LyricsEditorViewModel(get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { AdvancedAppearanceViewModel(get(), get(), get()) }
    viewModel { DailyInsightViewModel(get(), get()) }
}
