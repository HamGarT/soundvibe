package com.hamgar.soundvibe.data.mediasource

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The two halves of this file are not equally important.
 *
 * Catching a voice note is a convenience: miss one and the user sees a row they did not want.
 * Keeping music is the requirement — a track wrongly called a voice note vanishes from the
 * library with nothing on screen to say why, and the user has no way to work out that a
 * setting they never touched is hiding it. So the "keeps" cases below are the ones that must
 * never regress, and they deliberately include the awkward names real music has.
 */
class VoiceNoteDetectorTest {

    /* ── Lo que debe ocultar ──────────────────────────────────────────────── */

    @Test
    fun `catches a WhatsApp voice note by its folder`() {
        assertTrue(
            VoiceNoteDetector.isVoiceNote(
                fileName = "PTT-20240115-WA0003.opus",
                folderPath = "WhatsApp/Media/WhatsApp Voice Notes/202401/",
            ),
        )
    }

    @Test
    fun `catches a voice note that was copied out of its folder`() {
        // The prefix travels with the file; the folder does not. Somebody who saved a voice
        // note to Downloads should not have it reappear as a track.
        assertTrue(
            VoiceNoteDetector.isVoiceNote(
                fileName = "PTT-20240115-WA0003.opus",
                folderPath = "Download/",
            ),
        )
    }

    @Test
    fun `catches recordings by folder, whatever they are called`() {
        listOf(
            "Recordings/" to "Interview.m4a",
            "Music/Voice Recorder/" to "New recording 4.m4a",
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/" to "0.opus",
        ).forEach { (folder, name) ->
            assertTrue(
                VoiceNoteDetector.isVoiceNote(fileName = name, folderPath = folder),
                "$folder$name should be treated as a recording",
            )
        }
    }

    @Test
    fun `catches speech codecs anywhere`() {
        assertTrue(VoiceNoteDetector.isVoiceNote(fileName = "message.amr", folderPath = "Music/"))
    }

    @Test
    fun `believes the platform when it says recording`() {
        assertTrue(
            VoiceNoteDetector.isVoiceNote(
                fileName = "Whatever.mp3",
                folderPath = "Music/",
                isPlatformRecording = true,
            ),
        )
    }

    /* ── Lo que nunca debe ocultar ────────────────────────────────────────── */

    @Test
    fun `keeps music a friend sent over WhatsApp`() {
        // The whole point: WhatsApp files what you were *sent* apart from what was *spoken*,
        // and a song arriving this way is one of the commonest ways music gets onto a phone.
        assertFalse(
            VoiceNoteDetector.isVoiceNote(
                fileName = "AUD-20240115-WA0001.mp3",
                folderPath = "WhatsApp/Media/WhatsApp Audio/",
            ),
        )
    }

    @Test
    fun `keeps ordinary music`() {
        listOf(
            "Music/Radiohead/In Rainbows/" to "01 15 Step.flac",
            "Download/" to "beat.opus",
            "Music/" to "Voices.mp3",
            "Music/Live Recordings/" to "Glastonbury 2019.mp3",
        ).forEach { (folder, name) ->
            assertFalse(
                VoiceNoteDetector.isVoiceNote(fileName = name, folderPath = folder),
                "$folder$name is music and must stay in the library",
            )
        }
    }

    @Test
    fun `does not read a file name as a folder`() {
        // DATA carries the whole path on older Android, and the scanner strips the file name
        // off it. If that ever breaks, a track called "recordings.mp3" would disappear.
        assertFalse(
            VoiceNoteDetector.isVoiceNote(fileName = "recordings.mp3", folderPath = "Music/"),
        )
    }

    @Test
    fun `matches folder names whole, not as fragments`() {
        // "My recordings of the sea" is somebody's album, not a recorder's output folder.
        assertFalse(
            VoiceNoteDetector.isVoiceNote(
                fileName = "Track 1.mp3",
                folderPath = "Music/My recordings of the sea/",
            ),
        )
    }

    @Test
    fun `copes with an unknown folder`() {
        // iOS has no folder to give, and MediaStore can return null for a half-indexed row.
        // Neither is a reason to hide the file.
        assertFalse(VoiceNoteDetector.isVoiceNote(fileName = "Song.mp3", folderPath = null))
    }

    @Test
    fun `is case-insensitive both ways`() {
        assertTrue(
            VoiceNoteDetector.isVoiceNote(
                fileName = "ptt-20240115-wa0003.OPUS",
                folderPath = "whatsapp/media/WHATSAPP VOICE NOTES/",
            ),
        )
    }

    @Test
    fun `reads Windows-style separators too`() {
        // Only so the rule holds on whatever path form a platform hands over — nothing here
        // should depend on which slash it used.
        assertTrue(
            VoiceNoteDetector.isVoiceNote(
                fileName = "0.opus",
                folderPath = "WhatsApp\\Media\\WhatsApp Voice Notes",
            ),
        )
    }
}
