import AVFoundation

/// Configures the audio session so playback works with the silent switch on and
/// keeps going in the background (paired with the `audio` UIBackgroundMode in
/// Info.plist). AVAudioSession is an app-target concept; the shared Kotlin
/// framework's AudioPlayer only touches AVPlayer, not the session.
enum AudioSessionBridge {
    static func activate() {
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.playback, mode: .default)
            try session.setActive(true)
        } catch {
            print("AudioSessionBridge: failed to activate audio session: \(error)")
        }
    }
}
