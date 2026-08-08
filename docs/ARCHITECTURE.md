# Soundvibe — Architecture & Folder Structure

Target: Android + iOS, Kotlin Multiplatform with Compose Multiplatform UI.
All UI, state, and business logic live in `shared`. `androidApp` and `iosApp` stay
thin entry points that host the shared Compose root and nothing else.

## 0. Screen → module map

The nine screens in the design spec ("SoundVibe — Screen Summary") map onto `feature/`
folders like this:

| Screen | Feature folder | Notes |
|---|---|---|
| 1. Home | `feature/home` | Composes shortcuts from data every other feature already owns; no state of its own. |
| 2. Now Playing (turntable) | `feature/nowplaying` | Hosts the Library · Song · Lyrics tabs (below) plus shared transport/seek/queue state. |
| 3. Lyrics | `feature/nowplaying/lyrics` | A tab inside Now Playing, not a standalone route. |
| 4. Library (in-player) | `feature/nowplaying/library` | 2-up album grid tab, distinct from the flat `feature/songs` list. |
| 5. Songs | `feature/songs` | Every file on the device; format filter chips, sort, rescan. |
| 6. Playlists | `feature/playlists` | The "Crates" grid. |
| 7. Top songs | `feature/topsongs` | Period toggle over `ListeningStatsRepository`. |
| 8. Friends | `feature/friends` | Real-time presence; backed by a stub `FriendsRealtimeSource` (no server yet). |
| 9. Queue (sheet) | `feature/queue` | A modal overlay owned by `NowPlayingViewModel`'s state, not a `Route` — see §3 `core/navigation`. |

`Route` (`core/navigation/Route.kt`) covers destinations 1, 2, 5, 6, 7, 8 — a small
hand-rolled back stack (`var route by remember { mutableStateOf<Route>(Route.Home) }`
in `App.kt`) rather than Compose Multiplatform Navigation, since six flat destinations
plus one sheet don't justify the dependency yet. Revisit once deep links or a real back
stack (not just "back to Home") are needed.

## 1. Layering

Three layers, dependencies point inward only:

```
feature (UI + ViewModel)  ->  domain (models, use cases, repo interfaces)  <-  data (repo impls, db, platform)
```

- **domain** is pure `commonMain` Kotlin. No Compose, no Android/iOS types, no
  database types. It is the layer that never needs `expect`/`actual`.
- **data** implements the domain repository interfaces. Everything platform-specific
  (MediaStore vs. `MPMediaQuery`, Media3 vs. `AVPlayer`) is hidden behind an
  `expect`/`actual` seam declared here.
- **feature** holds one folder per user-facing screen area: Compose screens,
  a ViewModel, and its UI state. Features never talk to `data` directly.

Rule of thumb: if a file imports both `androidx.media3` and a Compose `@Composable`,
it is in the wrong place.

## 2. Gradle modules

Start with the current three modules — `:shared`, `:androidApp`, `:iosApp`.
The package structure below is designed so features can be lifted into their own
Gradle modules later without moving code between layers. Split only when build
times or team boundaries demand it; on KMP, extra modules also mean extra work
wiring the iOS framework, so the single `:shared` module is the right default
until it hurts.

When you do split, the seam is already cut:

```
:core:common   :core:designsystem   :core:database   :core:player
:domain
:feature:library   :feature:player   :feature:playlists   ...
:shared          # umbrella: DI graph + navigation graph + iOS framework export
```

## 3. Folder structure

```
soundvibe/
├── androidApp/
│   └── src/main/
│       ├── AndroidManifest.xml          # READ_MEDIA_AUDIO, FOREGROUND_SERVICE_MEDIA_PLAYBACK
│       ├── kotlin/com/hamgar/soundvibe/
│       │   ├── MainActivity.kt          # hosts App()
│       │   ├── SoundvibeApplication.kt  # DI init
│       │   └── service/
│       │       └── PlaybackService.kt   # MediaSessionService (Android-only lifecycle)
│       └── res/                         # launcher icons, notification icons only
│
├── iosApp/
│   └── iosApp/
│       ├── iOSApp.swift
│       ├── ContentView.swift            # wraps MainViewController()
│       ├── AudioSessionBridge.swift     # AVAudioSession category/interruptions
│       └── Info.plist                   # NSAppleMusicUsageDescription, background audio mode
│
├── shared/src/
│   ├── commonMain/
│   │   ├── composeResources/
│   │   │   ├── drawable/                # placeholder artwork, tab icons
│   │   │   ├── values/strings.xml       # + values-xx/ for localization
│   │   │   └── font/
│   │   └── kotlin/com/hamgar/soundvibe/
│   │       ├── App.kt                   # Compose root: theme + nav host
│   │       │
│   │       ├── core/
│   │       │   ├── di/                  # AppModule (repos + use cases), FeatureModule (viewModels),
│   │       │   │                        # PlatformModule (expect/actual: scanner + player)
│   │       │   ├── common/              # currentTimeMillis expect/actual, formatDuration,
│   │       │   │                        # formatStorageSize, formatRelativeTime
│   │       │   ├── permissions/         # expect PermissionController (audio library access)
│   │       │   ├── navigation/          # Route.kt: sealed destinations + NowPlayingTab enum
│   │       │   └── designsystem/
│   │       │       ├── theme/           # SoundvibeTheme.kt (Color/Type/Shape still to extract)
│   │       │       └── component/       # SongRow, MiniPlayerBar — shared across features
│   │       │
│   │       ├── domain/                  # unchanged shape — model/, repository/, usecase/{library,
│   │       │                            # playback, playlist, lyrics, social, stats}/
│   │       │
│   │       ├── data/
│   │       │   ├── repository/          # *RepositoryImpl for every domain repository interface —
│   │       │   │                        # Music/Playback/Playlist/ListeningStats/Lyrics/Friends.
│   │       │   │                        # Playlist/Lyrics/Friends impls are still in-memory or
│   │       │   │                        # empty-returning stubs — see §4.
│   │       │   ├── local/database/      # SQLDelight. .sq schema lives in
│   │       │   │                        # commonMain/sqldelight/<package>/; only the driver
│   │       │   │                        # (DatabaseDriverFactory) is expect/actual.
│   │       │   ├── remote/friends/      # FriendsRealtimeSource — the seam a real presence backend
│   │       │   │                        # (WebSocket/Firestore/etc.) plugs into later
│   │       │   ├── mediasource/         # expect MediaFileScanner — enumerates on-device audio
│   │       │   └── player/
│   │       │       ├── AudioPlayer.kt   # expect: play/pause/seek, state Flow (single-track only)
│   │       │       └── QueueManager.kt  # common: order/shuffle/repeat bookkeeping, no platform types
│   │       │
│   │       └── feature/                 # one folder per screen area — see §0 for the screen map
│   │           ├── home/
│   │           │   ├── HomeScreen.kt / HomeViewModel.kt / HomeUiState.kt
│   │           │   └── (MenuRow, NowSpinningCard, TopSongsBox, ListeningNowRow, CratesRow —
│   │           │        private composables in HomeScreen.kt today; split into component/
│   │           │        once they need to be reused or the file gets long)
│   │           ├── nowplaying/          # the turntable screen
│   │           │   ├── NowPlayingScreen.kt / NowPlayingViewModel.kt / NowPlayingUiState.kt
│   │           │   ├── component/       # where the plinth/tonearm/platter-hardware/cover-drop-slot
│   │           │   │                    # visuals belong once there's real art/motion design
│   │           │   ├── song/            # SongTab.kt — spinning record + transport + seek (currently
│   │           │   │                    # a functional placeholder, not the skeuomorphic art)
│   │           │   ├── library/         # NowPlayingLibraryTab/ViewModel/UiState — 2-up album grid
│   │           │   └── lyrics/          # LyricsTab/ViewModel/UiState — synced lines
│   │           ├── songs/               # SongsScreen/ViewModel/UiState — flat device file list
│   │           ├── playlists/           # PlaylistsScreen/ViewModel/UiState — crates grid
│   │           ├── topsongs/            # TopSongsScreen/ViewModel/UiState — ranked + period toggle
│   │           ├── friends/             # FriendsScreen/ViewModel/UiState — presence + sessions
│   │           ├── queue/               # QueueSheet.kt — stateless, driven by NowPlayingViewModel
│   │           └── player/
│   │               └── PlayerViewModel.kt  # lightweight play/pause for the mini player bar only
│   │
│   ├── androidMain/kotlin/com/hamgar/soundvibe/
│   │   ├── core/common/Clock.android.kt
│   │   ├── core/permissions/PermissionController.android.kt
│   │   ├── core/di/PlatformModule.android.kt
│   │   ├── data/mediasource/MediaFileScanner.android.kt   # MediaStore.Audio
│   │   └── data/player/AudioPlayer.android.kt             # Media3 ExoPlayer (no MediaSession yet)
│   │
│   ├── iosMain/kotlin/com/hamgar/soundvibe/
│   │   ├── MainViewController.kt                          # framework entry point
│   │   ├── Koin.ios.kt                                     # initKoin(), called once from Swift
│   │   ├── core/common/Clock.ios.kt
│   │   ├── core/permissions/PermissionController.ios.kt
│   │   ├── core/di/PlatformModule.ios.kt
│   │   ├── data/mediasource/MediaFileScanner.ios.kt       # NSFileManager over the app's own
│   │   │                                                  # Documents dir (MPMediaQuery is a
│   │   │                                                  # follow-up, needs a different entitlement)
│   │   └── data/player/AudioPlayer.ios.kt                 # AVPlayer
│   │
│   ├── commonTest/kotlin/com/hamgar/soundvibe/
│   │   ├── domain/usecase/              # the bulk of the tests — pure, fast
│   │   ├── data/repository/             # against fakes
│   │   └── fake/                        # FakeMusicLibraryRepository, FakeAudioPlayer
│   ├── androidHostTest/                 # JVM tests for Android actuals
│   ├── androidDeviceTest/               # instrumented: real MediaStore, real ExoPlayer
│   └── iosTest/
│
├── docs/
│   ├── ARCHITECTURE.md
│   └── adr/                             # short records for decisions worth remembering
└── gradle/libs.versions.toml            # single source of dependency versions
```

## 4. Conventions

**Naming.** `XScreen.kt` / `XViewModel.kt` / `XUiState.kt` per feature.
Repository interfaces are `XRepository` in `domain`, implementations `XRepositoryImpl`
in `data`. Platform files use the `.android.kt` / `.ios.kt` suffix so the `expect`
and its `actual`s sort together in search.

**State.** Each screen exposes one immutable `UiState` data class from a `StateFlow`.
Events go up as plain `onXClick(...)` functions on the ViewModel (see `SongsViewModel`,
`NowPlayingViewModel`) rather than a sealed `Action` type — there's no dispatch/reducer
layer, so a sealed class would just be an extra indirection with the same call sites.
Revisit if a screen's event set gets large enough that exhaustive `when` matching earns
its keep. ViewModels depend on use cases, never on repositories directly once a use case
exists for the operation.

**Playback ownership.** `AudioPlayer` + `QueueManager` are singletons in the DI graph, not
per-screen objects — the mini player (`PlayerViewModel`), Now Playing, and the queue sheet
all observe the same `PlaybackRepository.playbackState` / `.queue` StateFlows. `AudioPlayer`
itself only knows how to play one track; `QueueManager` (pure `commonMain`, no platform
types) tracks order/shuffle/repeat and `PlaybackRepositoryImpl` is what turns a "skip next"
into a `QueueManager.next()` call followed by `AudioPlayer.play(song)`. There is no
auto-advance yet — nothing calls `skipNext()` when a track ends — because `AudioPlayer`
doesn't expose an end-of-track event across both actuals; that's the next seam to add
before `RepeatMode` is fully real. Android's foreground service lives in `androidApp`
because its lifecycle is Android-specific; it would drive the same shared `AudioPlayer` actual.

**Library scanning.** `ScanLibraryUseCase` calls `MusicLibraryRepository.scan()`, which
asks the platform `MediaFileScanner` to enumerate files and replaces the in-memory song
list. The song list itself is *not* cached in the database yet, so a scan is still the only
way songs appear and it re-runs on every cold start.

**Persistence.** SQLDelight, one database (`soundvibe.db`), one driver held as a DI
singleton. Schema lives in `commonMain/sqldelight/` and is common code; only
`DatabaseDriverFactory` is `expect`/`actual`. So far the only table is `playEvent` — an
append-only log of plays, because counts can be derived from events but events cannot be
recovered from a count, and every stats view slices by time. It is pruned to 90 days on
insert (the longest view is 30 days, plus the preceding period for trend deltas), which pins
it at a few thousand rows — well under a megabyte, versus ~10 MB for a single track.

**What's real vs. a stub.** `MusicLibraryRepository`, `PlaybackRepository`, and
`ListeningStatsRepository` are real — platform code (MediaStore/AVAsset, ExoPlayer/AVPlayer)
and SQLite respectively. `PlaylistRepositoryImpl` and `LyricsRepositoryImpl` are still
in-memory or empty-returning stand-ins: playlists reset on restart and lyrics are always
empty. `FriendsRepositoryImpl` is backed by `FriendsRealtimeSource`, which reports an empty
roster since there is no presence server. All are real interfaces with real call sites wired
through DI (`core/di/AppModule.kt`) — giving playlists their own table, adding an `.lrc`
reader, or plugging in a WebSocket source only touches the one `*Impl`/`*Source` file, never
the ViewModels or repository interfaces that depend on them.

Still not persisted, in rough priority order: the song library itself (so cold start does not
re-scan), playlists, and the last queue.

**Where new code goes.** New screen → a folder under `feature/`. New business rule →
a use case in `domain/usecase/`. New platform capability → an `expect` in `data/` plus
two actuals. If a change touches all three layers, that is expected; if it touches two
features, the shared part belongs in `core/designsystem` or `domain`.

## 5. Suggested libraries

| Concern | Choice |
|---|---|
| DI | Koin (KMP-native, no codegen) |
| Database | SQLDelight — in use, see Persistence in §4 |
| Preferences | AndroidX DataStore (multiplatform) |
| Async | Coroutines + Flow |
| Playback | Media3 ExoPlayer (Android) / AVPlayer (iOS) |
| Images | Coil 3 (multiplatform) |
| Navigation | hand-rolled `Route` state today (see §0); Compose Multiplatform Navigation once it needs a real back stack or deep links |
| Testing | kotlin-test, Turbine, Koin-test |
