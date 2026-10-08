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
| 5. Songs | `feature/songs` | Every file on the device; format filter chips, sort, rescan. Its header's globe opens Online search. |
| — Online search | `feature/onlinesearch` | Internet results over YouTube Music, pushed over Songs. The only screen that talks to `data/remote/onlinemusic`; results are `OnlineSearchRow`s (tracks, collections, artists) behind All/Songs/Videos/Albums filter chips, and only tracks play directly — see §6. |
| 6. Playlists | `feature/playlists` | The "Crates" destination: a Crates ⇄ Albums toggle over two panes — the crates mosaic and a 2-up album grid derived from the same `ObserveAlbumsUseCase` the in-player Library tab reads. |
| — Album detail | `feature/albums/detail` | One album's tracks, pushed over the Albums shelf. Sibling of `feature/playlists/detail`, minus the rename/delete menu — an album is a reading of the tags, not something the user assembled. |
| 7. Top songs | `feature/topsongs` | Period toggle over `ListeningStatsRepository`. |
| 8. Friends | `feature/friends` | Real-time presence over signaling's WebSocket, plus the destination a "friend is playing" notification opens. |
| — Sent requests | `feature/friends/sent` | The requests this user sent and nobody answered, pushed over Friends. Exists so one sent to a mistyped handle can be cancelled — see below. |
| 9. Queue (sheet) | `feature/queue` | A modal overlay owned by `NowPlayingViewModel`'s state, not a `Route` — see §3 `core/navigation`. |
| — Sign in / register | `feature/auth` | Not a destination anyone navigates to on purpose: it interrupts a social action and names which one (`AuthReason`). Sign-in and registration share one screen because they differ by a single field. |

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
│   │       │                            # playback, playlist, lyrics, social, stats, onlinemusic}/
│   │       │
│   │       ├── data/
│   │       │   ├── repository/          # *RepositoryImpl for every domain repository interface —
│   │       │   │                        # Music/Playback/Playlist/ListeningStats/Lyrics/Friends.
│   │       │   │                        # Playlist/Lyrics/Friends impls are still in-memory or
│   │       │   │                        # empty-returning stubs — see §4.
│   │       │   ├── local/database/      # SQLDelight. .sq schema lives in
│   │       │   │                        # commonMain/sqldelight/<package>/; only the driver
│   │       │   │                        # (DatabaseDriverFactory) is expect/actual.
│   │       │   ├── remote/friends/      # FriendsApi / ActiveHostsApi / ShareSettingsApi — core and
│   │       │   │                        # signaling over HTTP and WebSocket
│   │       │   ├── remote/onlinemusic/  # YtMusicApi — YouTube Music InnerTube: search + player + browse
│   │       │   ├── remote/push/         # DevicesApi — registers this phone's FCM token with core
│   │       │   ├── push/                # PushRegistrar (common, watches auth) + expect PushTokens
│   │       │   │                        # (FCM on Android, none on iOS)
│   │       │   ├── mediasource/         # expect MediaFileScanner — enumerates on-device audio
│   │       │   ├── streaming/           # androidMain only so far: PlayerAudioTap + PcmRingBuffer —
│   │       │   │                        # copies decoded audio out for broadcasting (see §4)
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
│   │           ├── onlinesearch/        # OnlineSearchScreen/ViewModel/UiState — internet search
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

**Broadcasting your own playback.** `data/streaming/` holds the source of the outgoing audio
stream for the "tune in" feature: friends hear the user's own downloaded file, decoded by the
same ExoPlayer that feeds their speaker. Nothing is uploaded — the PCM is picked up after the
decoder and re-encoded live.

`AudioPlayer.android` builds its renderers with two processors spliced in ahead of the
speaker: a `SonicAudioProcessor` resampling to 48 kHz (music files are usually 44.1 kHz, WebRTC
runs at 48 kHz, and ExoPlayer's own Sonic sits *after* user processors so it is too late to
rely on), then a `TeeAudioProcessor` feeding `PlayerAudioTap`. The tee passes audio through
untouched, so a fault in the tap cannot break the user's own playback. `PcmRingBuffer` absorbs
the mismatch between ExoPlayer's decode bursts and WebRTC's steady 10 ms pull — it drops the
*oldest* audio on overflow and pads with silence on underrun, because this is a live broadcast
rather than a download.

There is deliberately **no microphone anywhere in this path**, and so no `RECORD_AUDIO`
permission: that would read as spying in a music app, and mic capture would drag in the echo
cancellation, noise suppression and gain control that are tuned for speech and wreck music.

That constraint is also why **the phone never speaks WebRTC**. Android's LiveKit SDK can only
publish audio through an `AudioDeviceModule`, and its `JavaAudioDeviceModule` always creates a
`WebRtcAudioRecord` — it opens the mic, with no option to disable it. Writing one that does
not is impossible in Kotlin, since `getNativeAudioDeviceModulePointer()` has to return a
pointer to a C++ `webrtc::AudioDeviceModule`. So the pipeline is:

```
TeeAudioProcessor → PlayerAudioTap → OpusStreamEncoder (MediaCodec, 128 kbps)
                                            ↓ BroadcastClient, WebSocket
                          signaling GET /rooms/broadcast
                                            ↓ forwarded, never re-encoded
                                    LiveKit room → listeners
```

`Broadcaster` owns those pieces together. `BroadcastClient` is in `commonMain` — it is plain
Ktor with no platform types, and the engine is injected — while the tap and encoder are
Android-only. Everything is idle until `Broadcaster.start()`, so a host with no listeners
spends no battery, data or CPU.

`minSdk` is **29** because `MediaCodec` gained its Opus encoder in Android 10; the alternative
was bundling libopus through the NDK for the sake of Android 7-9.

The listening half is `TuneInSession`, an ordinary LiveKit subscriber that joins the friend's
room with a token from signaling's `/rooms/join`. It exposes a small state machine rather than
a boolean because *the host stopping* and *the app being broken* both sound like silence, and
the user deserves to be told which one happened.

**The LiveKit SDK declares `RECORD_AUDIO`, `CAMERA` and the screen-capture foreground service
type in its own manifest** — it is the same library used for video calls. Manifest merger
would fold those into this app and the store listing would announce that a music player wants
your microphone and camera. `androidApp`'s manifest strips all three with `tools:node="remove"`.
Verify with:

```bash
./gradlew :androidApp:processDebugMainManifest
grep -E "RECORD_AUDIO|permission.CAMERA" \
  androidApp/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml
```

That should print nothing. `MODIFY_AUDIO_SETTINGS` does come in, from audioswitch's audio
routing; it is a normal permission, so it prompts for nothing and shows no scary label.

**Accounts are optional, and deferred.** The library, player and stats all work on files
already on the phone, so the app never asks anyone to sign in at install. An account only buys
the social half, and `AuthState` is consulted at exactly three places: opening Friends, adding
a friend, and starting a broadcast. `AuthState.Unknown` exists so nothing is gated before
stored credentials have been read — treating "not checked yet" as "signed out" would flash a
login prompt at users who are signed in.

`AuthGate` is how that gating is expressed: it wraps the content instead of redirecting to a
login route. With a one-level back stack, redirecting would mean remembering where the user
came from and where to put them afterwards; wrapping keeps the destination correct, so signing
in simply reveals it. `Route.Friends` is wrapped today; adding a friend and broadcasting use
the same gate with a different `AuthReason`. `RestoreSessionUseCase` runs in `AppViewModel` at
startup, in its own coroutine ahead of the library scan — chained behind it, a full device
would leave `AuthState` at `Unknown` for seconds.

`AuthRepository` owns the session. Access tokens last ~15 minutes and are reused for 12 before
refreshing, so ordinary use costs no extra round trips; a session restored from disk always
refreshes first, since there is no way to know how long the app was closed. The refresh is
behind a `Mutex` because tuning in and broadcasting can ask for a token at the same moment,
and two concurrent refreshes would spend the same token and sign the user out for no reason.

The distinction that matters: a **rejected** refresh token (expired, revoked, signed out
elsewhere) signs the user out and wipes storage, while an **unreachable** server keeps the
session — otherwise every subway tunnel would log people out.

Storage is `SessionStorage`, an interface, with `SessionStore` as the platform implementation:
on Android a single AES-GCM blob in a DataStore preference, whose 256-bit key is generated in
and never leaves the Android Keystore — a 30-day refresh token has no business sitting in
plaintext preferences. (It used to be `EncryptedSharedPreferences`, which wrapped the same
Keystore crypto but is deprecated and loses data on specific devices/ROMs; the app now does
the encryption itself and logs failures instead of swallowing them. A restore that comes up
empty only because the Keystore was locked — a reboot before first unlock — is re-run on
foreground rather than asking for a fresh sign-in.) **iOS keeps it in memory only** — a
deliberate gap documented in `SessionStore.ios`, since the social features are
Android-only today, and falling back to `NSUserDefaults` would leak a standing credential into
unencrypted backups.

**Leaving a tune-in.** `POST /rooms/leave` exists because leaving had no event anywhere: the
phone simply disconnected from the LiveKit room, and signaling only found out by asking the
SFU who was still connected — every 10 seconds, behind a 30-second grace — so a host stayed on
**LIVE**, uploading to nobody, for 30-40 seconds after the last listener left. The call drops
that listener from the host's audience immediately and, if it was the last one, sends
`stop_broadcast` there and then.

It does not replace the reconciler, it front-runs it: an explicit leave only arrives when the
app is alive to send one, and a dead battery, a force-stop or a tunnel send nothing. Those
stay covered by the SFU sweep. `FriendsRepositoryImpl.leaveSession` stops locally first and
then makes the call best-effort — the user has already left as far as their phone is
concerned, and the only thing riding on it is how fast the *host* stops.

**Being told a friend went live.** A push notification, because the alternative is the user
having to open the app to discover something that already ended. FCM on Android; iOS gets
nothing, the same deliberate gap as `SessionStore.ios`.

The decision of *who* to notify is not made on the phone, and could not be: this device knows
its own friends, not who else may hear them, and asking would mean handing every phone a copy
of someone else's audience. So the split is:

```
phone ── presence socket ──▶ signaling ── POST /internal/live-notification ──▶ core ──▶ FCM
         (SHARE on, first
          track announced)     "this host started"        cooldown → permissions
                                                          → device tokens → send
```

`signaling` contributes the one thing only it knows: *when*. The presence socket opens when
the user turns SHARE on and announces when playback starts, so the first announce of a
connection is the moment somebody went live — and it fires once per connection, since changing
track is not starting. `core` contributes everything else: it owns friendships, the share
permission (the same `ApplyShareDefault` that governs who may tune in — one rule, one place),
per-friend notification mutes, and the device tokens.

Two things stop this being spam. Core keeps a `live_notices` row per host and refuses to send
again within `LIVE_NOTICE_COOLDOWN_MINUTES` — a phone dropping in and out of signal reopens
the presence socket every time, and without that every tunnel would be a fresh notification to
everyone. And the message carries a collapse key per host, so repeats replace rather than
stack.

**What a friend last played.** Presence lives in signaling's memory and expires 45 seconds
after someone stops, so an offline friend used to be a row with nothing but a name. Core now
keeps one `last_played` row per user — the last track, not a history — written by signaling
when a host *changes song* (not on every 15-second heartbeat, which would be four times the
writes for the same fact).

Two properties make it acceptable to store at all. Only shared listening reaches it: the
presence socket opens solely when SHARE is on, so music played with sharing off never leaves
the phone. And it is read through the same `ApplyShareDefault` that guards live presence, so
turning sharing off or excluding someone hides history and live activity together — the field
is omitted entirely rather than blanked, since "nothing to tell" and "you may not see this"
must look identical to the client.

`FriendsRepositoryImpl` parses core's RFC 3339 timestamp by hand rather than adding
kotlinx-datetime for one field; the civil-date arithmetic has its own tests, because getting
it wrong does not throw — it quietly reports that a friend listened to something years ago.

**Taking a request back.** `feature/friends/sent` lists the requests this user sent that
nobody has answered, with a cancel on each. It is a page rather than a section of the roster
because the friends screen is a list of what people are *playing*, and a list of who has not
replied is the opposite of that; the roster carries only a one-line entry to it, and only when
something is outstanding.

The reason it exists is not tidiness: core stores one row per pair, so a request sent to a
mistyped handle cannot be re-sent to the right person — the unique index rejects the second —
and until now nothing could delete it. Cancelling is `POST /friendships/{id}/reject`, the same
call the receiving side makes: core deletes the row whichever end asks, which frees the pair
to try again. `FriendRequest` therefore models both directions now, and differs only in what
can be done with it.

**Being told somebody added you.** The other notification, and a much shorter path: the whole
event lives inside core, so `POST /friendships/requests` notifies the addressee's devices
directly, after the row is stored. No cooldown — a request is a deliberate act by a person,
not something that repeats on its own when a phone reconnects, and the unique index on the
pair already blocks sending the same one twice. What it does not cover is somebody cancelling
and re-requesting in a loop to pester; that wants user blocking, which does not exist yet.

The two live on **separate Android channels** (`friends_live`, `friend_requests`), so someone
tired of hearing that a friend put a record on can still be told that a person added them.
The channel id travels on every message and Android silently drops anything addressed to a
channel the app never created, so `push.ChannelFriendsLive` / `ChannelFriendRequests` in core
and `PushNotifications` in the app have to stay in step.

On this side, `PushRegistrar` (`data/push/`) is a process-long collector on `authState`, in
the same shape as `PresenceAnnouncer`: it registers the token on sign-in and drops it on
sign-out. Sign-out has an ordering constraint worth knowing — deleting the registration is an
authenticated call, so `LogoutUseCase` runs it *before* clearing credentials, through the
`PushDeviceRegistry` interface (the domain layer must not see `data`). When the session is
already gone, `PushTokens.clear()` covers it instead: dropping the token locally invalidates
it at FCM, and the next send comes back `UNREGISTERED` for core to prune.

Both kinds of tap open Friends, which is where each one is answered — the friend who started
playing is listed there with a Tune in button, and a request is accepted there. For the live
one that is also a deliberate stop short of joining the audio: tuning in spends data and
interrupts whatever is playing, and a notification tap is not a reliable way to consent to
that. The tap reaches the back stack through `PendingDeepLink`, a one-slot mailbox in
`core/navigation/` — `App.kt`'s back stack is Compose state and an `Intent` arrives at the
`Activity`, so the two need somewhere to meet that also survives a tap while the app is
already open.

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
empty. `FriendsRepositoryImpl` is real: friendships come from soundvibe-core over HTTP and presence
from signaling over a WebSocket. All are real interfaces with real call sites wired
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

## 6. Online music

Search and playback of internet music over YouTube Music, Android-first. This lives only on
the `musica-online` branch: `main` is the Play Store build and stays a device-only player,
so nothing here may write to the library, the database, or the session — an online track
leaves no residue when the screen that found it goes away.

**Three endpoints, no SDK.** `data/remote/onlinemusic/YtMusicApi.kt` posts to InnerTube
directly: search as `WEB_REMIX` (the YouTube Music web client), the player as `ANDROID`
(the client whose responses carry unciphered stream URLs — the web client's are behind a
`signatureCipher` that would need YouTube's obfuscated JS to open), and browse as
`WEB_REMIX` again — `browseId = "VL" + playlistId` to open an album or playlist, `"UC" +
browseId` to open an artist's top songs, both walked by one document-order `findShelf()`
because the two pages nest their shelves differently. Parsers are `internal` functions
pinned against captured fixtures in `commonTest`.

**Results are rows, and a row is not always a song.** The search response carries albums,
playlists and artists alongside tracks, and a tap on each should do something — so the
screen's model is the sealed `domain/model/OnlineSearchRow.kt` (`Track` / `Collection` /
`Artist`) rather than a list of `Song`s with the non-music rows faked as playable entries.
`Track` wraps the marker `Song`; `Collection` and `Artist` hold only the id, which is why
tapping them goes through `ResolveOnlineRowUseCase` → `resolveCollection`/`resolveArtist`
to fetch the tracks first (one at a time — `isResolving` blocks further taps so two
fetches cannot race to overwrite the queue), failing back to an inline message that keeps
the results on screen. Rows carry their own `thumbUrl` (the largest thumbnail YouTube
offered, never `hqdefault`, so the list has no letterbox bars) and the artist rows round
it. Type labels come from the response's English run (`Song · …`), and the **filter chips**
are client-side: `SearchFilter` folds `Song` → Songs, `Video`/`Episode` → Videos,
`Album`/`Single` → Albums, while artists and playlists only exist under All — the filter
persists across queries because it describes what you are looking *for*, not what the last
response happened to contain.

**An online track is a `Song`.** Everything downstream — queue, transport, stats, session
— already speaks `Song`, so results are `Song`s carrying two markers instead of parallel
types: `id = "yt:<videoId>"` (stable, what everything keys on) and `uri = "ytmusic:<videoId>"`
(deliberately *not* a URL — see below). `domain/model/OnlineSong.kt` owns the markers and
the one factory that makes them.

**Resolve at play time.** YouTube stream URLs expire in hours, so `Song.uri` stays a marker
and `PlaybackRepositoryImpl.start()` swaps in the live URL via
`OnlineMusicRepository.resolveStream()` just before the player is handed the track — the
one place already responsible for "a track actually begins", cancelled by whatever plays
next so two resolves cannot race. Local files take the old synchronous path untouched.
`resolveStream` is identity for them, which is what lets both kinds share the seam.

**The URL is probed before it is trusted.** YouTube mints adaptive (audio-only) stream URLs
and then refuses them — every request answers 403 regardless of user agent, address family
or freshness — while the muxed itag 18 entry keeps playing at a lower bitrate. So
`YtMusicApi.player()` asks each candidate for its first byte with the same
`Range: bytes=0-` GET ExoPlayer will make, and hands over the first that answers 2xx; in
practice that is the muxed entry, one probe later.

**Artwork** rides `albumArtUri` as a thumbnail URL; `Song.artwork` hands it to the loader as
`songUri`, and Android's `SongArtworkFetcher` grew an http branch to fetch it. iOS artwork
is unsupported across the whole app today, online included — the placeholder shows.

**Status by platform:** Android is complete (search, play, artwork, notification). iOS gets
the search screen and AVPlayer streaming (`NSURL(string:)` for http), but could not be
compile-verified from this machine and its artwork is placeholder-only.
