package com.hamgar.soundvibe.data.mediasource

/**
 * Tells a voice message apart from music, so the library can leave the first out.
 *
 * The problem it solves: every audio file a messaging app receives lands in shared storage, and
 * the system indexes all of it. A user who has been sent forty voice notes this week opens the
 * app and finds them filed between their albums, each one titled `PTT-20240115-WA0003`.
 *
 * **What it must not do is throw away the music.** People *do* want the track a friend sent
 * them over WhatsApp — that is often how a song arrives — so "ignore everything from WhatsApp"
 * would trade one wrong library for another. Fortunately no guessing is needed for the common
 * case: WhatsApp files the two apart itself.
 *
 * ```
 * …/WhatsApp/Media/WhatsApp Voice Notes/…/PTT-20240115-WA0003.opus   ← a voice note
 * …/WhatsApp/Media/WhatsApp Audio/AUD-20240115-WA0001.mp3            ← a song someone sent
 * ```
 *
 * So the rules below are mostly *facts about where things live*, not heuristics about what they
 * sound like. Each one is deliberately narrow, because the cost of the two mistakes is not
 * symmetric: a voice note left in the library is an annoyance the user can see and delete, while
 * a song wrongly classified is simply missing, with nothing on screen to explain why. When in
 * doubt this returns false.
 *
 * **Duration is deliberately not a rule.** "Under a minute means it is a voice note" would eat
 * interludes, intros, skits and half of every punk record — and it would still miss the
 * five-minute voice note explaining what happened at the weekend.
 */
object VoiceNoteDetector {

    /**
     * Folders that hold nothing but recordings. Matched case-insensitively against the file's
     * folder path, so a nested `…/WhatsApp Voice Notes/202401/` is caught by its parent.
     */
    private val RECORDING_FOLDERS = listOf(
        // WhatsApp's own name for them, in the localisations that keep the English folder.
        "whatsapp voice notes",
        // Telegram and Signal both use a generic name, as do most system recorders.
        "voice notes",
        "voice messages",
        "voice recorder",
        "voicerecorder",
        "sound recorder",
        "call recordings",
        "callrecordings",
        // Android 12's standard location for anything a recorder app produces.
        "recordings",
    )

    /**
     * Name prefixes that mark a recording wherever it has been moved to.
     *
     * `PTT-` is WhatsApp's, and stands for push-to-talk — it survives being copied out of the
     * folder, which is why it is worth checking separately. `AUD-` is deliberately absent: that
     * is WhatsApp's prefix for a file somebody *sent*, which is exactly the music to keep.
     */
    private val RECORDING_PREFIXES = listOf(
        "ptt-",
        "ptt_",
        "voice-",
        "voice_",
        "voicenote",
        "voice note",
        "audio_recording",
        "recording_",
        "rec_",
    )

    /**
     * Extensions used for speech and effectively nothing else.
     *
     * `amr` and `awb` are narrowband speech codecs — no one distributes music in them, so the
     * extension alone is conclusive. `opus` and `ogg` are **not** here despite being what
     * WhatsApp records into: they are perfectly ordinary music containers, and excluding them
     * outright would drop somebody's whole Opus library.
     */
    private val SPEECH_EXTENSIONS = setOf("amr", "awb", "3ga")

    /**
     * @param fileName the file's own name, with extension — MediaStore's `DISPLAY_NAME`.
     * @param folderPath where it sits. Any path form will do; only the folder names are read.
     * @param isPlatformRecording what the platform already says, where it says anything —
     *   MediaStore's `IS_RECORDING` on Android 12+. When the system has classified the file
     *   itself that answer is better than any of the rules below, so it wins outright.
     */
    fun isVoiceNote(
        fileName: String,
        folderPath: String?,
        isPlatformRecording: Boolean = false,
    ): Boolean {
        if (isPlatformRecording) return true

        val name = fileName.lowercase()
        if (RECORDING_PREFIXES.any(name::startsWith)) return true
        if (name.substringAfterLast('.', "") in SPEECH_EXTENSIONS) return true

        val folder = folderPath?.lowercase() ?: return false
        // Matched against the path with separators normalised, so a folder name is compared as
        // a whole segment and "recordings" cannot match "my recordings of the sea.mp3".
        val segments = folder.split('/', '\\').filter { it.isNotBlank() }
        return segments.any { it in RECORDING_FOLDERS }
    }
}
