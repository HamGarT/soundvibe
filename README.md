# Soundvibe

Soundvibe is a music player for Android and iOS built with Kotlin Multiplatform and Compose Multiplatform. Play music from your device, organize playlists into crates, and discover songs, playlists, and albums through YouTube Music.

| Home | Turntable | Discovery bubbles |
| :---: | :---: | :---: |
| <img src="screenshots/home.jpeg" width="210" alt="Home with recently played tracks and playlist crates"> | <img src="screenshots/now-playing-turntable.jpeg" width="210" alt="Now Playing with a turntable and transport controls"> | <img src="screenshots/discovery-bubbles.jpeg" width="210" alt="Discovery screen with tappable album-art bubbles"> |

## Features

- **Library.** Browse device music by song or album, save favorites, and build playlists with their own cover art.
- **Discovery.** Browse genres and moods, search YouTube Music, or swipe through song, playlist, and album recommendations on Home.
- **Playback.** Manage the queue, switch between cover art and the turntable, and follow synced lyrics when available.
- **Listening together.** On Android, sign in to see which friends are listening and join a session.
- **Listening history.** Review top songs and artists, see a 30-day listening recap, and optionally enable daily insights with a Gemini API key in Settings.

## Screenshots

| Library | YouTube Music on Home | Search and genres |
| :---: | :---: | :---: |
| <img src="screenshots/library.jpeg" width="210" alt="Library with shortcuts and playlist covers"> | <img src="screenshots/home-youtube-music.jpeg" width="210" alt="The Songs page of the YouTube Music recommendations carousel"> | <img src="screenshots/search-genres.jpeg" width="210" alt="Search screen with recent queries and genre tiles"> |

| Now Playing | Synced lyrics | Listening together |
| :---: | :---: | :---: |
| <img src="screenshots/now-playing-artwork.jpeg" width="210" alt="Now Playing with album artwork and playback controls"> | <img src="screenshots/synced-lyrics.jpeg" width="210" alt="Synced lyrics with the current line highlighted"> | <img src="screenshots/listening-together.jpeg" width="210" alt="Listening Together session with two participants and reaction controls"> |

| Top songs | Monthly recap | Daily insight |
| :---: | :---: | :---: |
| <img src="screenshots/top-songs.jpeg" width="210" alt="Top songs ranked in a poster-style view"> | <img src="screenshots/monthly-listening-recap.jpeg" width="210" alt="Monthly listening recap with artist rankings"> | <img src="screenshots/daily-insight.jpeg" width="210" alt="Soundvibe Says screen with a daily listening insight"> |

More views are in the [screenshots folder](screenshots), including [lyrics with an artwork backdrop](screenshots/synced-lyrics-artwork-background.jpeg) and [another daily insight](screenshots/daily-insight-alternate.jpeg).

## Stack

| Layer | Technology |
| --- | --- |
| App and UI | Kotlin Multiplatform, Compose Multiplatform, and Material 3 |
| Android playback and encoding | Media3 ExoPlayer and MediaCodec Opus |
| Accounts, friendships, and session access | Go services in `soundvibe-core` and `soundvibe-media` |
| Playback synchronization | Ktor WebSockets on the client and Go signaling on the backend |
| Live audio | Opus over WebSocket from the Android host, then LiveKit to listeners |
| Push notifications | Firebase Cloud Messaging (FCM) on Android |
| Local library and app data | MediaStore for Android audio files and SQLDelight for playlists, preferences, and listening history |

### Why this stack

- **Kotlin and the Android SDK** give the client access to MediaStore, foreground media playback, and the device's Opus encoder. The host encodes audio from the player and starts sending it when a listener joins.
- **Go and WebSockets** give the signaling service a persistent connection for presence, playback position, and session events. LiveKit delivers the audio stream to listeners.
- **FCM** alerts opted-in listeners when a friend goes live, including while the app is in the background. Tapping the notification opens Friends, where the listener can choose to tune in.

## Listening Together architecture

```mermaid
flowchart LR
    Host["Android host"]
    Signaling["Go signaling"]
    Core["Go core"]
    Room["LiveKit room"]
    Push["Firebase Cloud Messaging"]
    Listener["Android listener"]

    Host <-->|Playback and session events| Signaling
    Host -->|Opus audio over WebSocket| Signaling
    Signaling <-->|Room access and playback state| Listener
    Signaling -->|Audio relay| Room
    Room -->|Live audio| Listener
    Signaling <-->|Access checks and live events| Core
    Core -->|Live alerts| Push
    Push -->|Android notification| Listener
```

The host plays a local track through Media3 and can share it with friends. When a listener tunes in, Go signaling checks access with `soundvibe-core` and provides room credentials. The signaling service relays the host's Opus stream into LiveKit. The listener receives the audio from LiveKit and updates the playback screen from the signaling connection.

## Run locally

### Android requirements

- An ARM64 device or emulator running Android 10 (API 29) or newer.
- Audio library access for local files. The app requests `READ_MEDIA_AUDIO` on Android 13 or newer and `READ_EXTERNAL_STORAGE` on earlier supported versions.
- Notification permission on Android 13 or newer to receive friend and live-session alerts.
- A Firebase project for push. If you use your own project, register `com.hamgar.soundvibe`, place its `google-services.json` in `androidApp/`, and configure the push backend for the same project.

Open the repository in Android Studio with JDK 21 and Android SDK 36. Run `androidApp` from the IDE or build a debug APK from the repository root.

```sh
./gradlew :androidApp:assembleDebug
```

**iOS.** On macOS, open [iosApp.xcodeproj](iosApp/iosApp.xcodeproj) in Xcode and run the `iosApp` scheme on a device or simulator running iOS 18.2 or newer. The Xcode build compiles the shared Kotlin framework through Gradle.

On Windows, use `gradlew.bat` in place of `./gradlew`.

## Tests

```sh
./gradlew :shared:testAndroidHostTest
```

On macOS with Xcode and an iOS simulator runtime installed, run:

```sh
./gradlew :shared:iosSimulatorArm64Test
```

## Project structure

| Path | Contents |
| --- | --- |
| [`shared/`](shared) | Shared Compose UI, domain logic, and platform-specific playback and storage. |
| [`androidApp/`](androidApp) | Android application entry point and background playback service. |
| [`iosApp/`](iosApp) | Xcode project and iOS application entry point. |

See the [architecture guide](docs/ARCHITECTURE.md) for module boundaries and feature organization.
