package com.hamgar.soundvibe.data.mediasource

import com.hamgar.soundvibe.domain.model.AudioFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The check that decides whether a saved `.m4a` is allowed back over the user's file.
 *
 * Writing the tags patches the movie header and leaves the media alone, so the tracks that
 * went in have to come out — and the library's own writer, which is what this replaced,
 * silently kept the audio and dropped everything else. That is the failure this walk exists
 * to catch, so it is worth knowing that it reads a real track table correctly and that it
 * does not answer "all fine" for a file it could not follow.
 */
class Mp4TracksTest {

    @Test
    fun `reads the handler and sample count of every track`() {
        val file = mp4(soundTrack(samples = 5096), videoTrack(samples = 2958))

        assertEquals(listOf("soun:5096", "vide:2958"), trackSummary(file, AudioFormat.M4A))
    }

    @Test
    fun `a file with one track answers with one track`() {
        val file = mp4(soundTrack(samples = 200))

        assertEquals(listOf("soun:200"), trackSummary(file, AudioFormat.M4A))
    }

    @Test
    fun `losing a track changes the answer`() {
        val whole = mp4(soundTrack(samples = 5096), videoTrack(samples = 2958))
        val both = trackSummary(whole, AudioFormat.M4A)
        val audioOnly = trackSummary(mp4(soundTrack(samples = 5096)), AudioFormat.M4A)

        assertEquals(listOf("soun:5096", "vide:2958"), both)
        assertEquals(listOf("soun:5096"), audioOnly)
    }

    @Test
    fun `a track whose sample table cannot be read is not passed off as fine`() {
        val tableless = trak(mdia(hdlr("vide"), box("minf", ByteArray(0))))
        val file = mp4(soundTrack(samples = 200), tableless)

        assertEquals(listOf("soun:200", "vide:-1"), trackSummary(file, AudioFormat.M4A))
    }

    @Test
    fun `a file that is not an MP4 at all has no tracks to compare`() {
        val file = temp(ByteArray(512) { (it * 7).toByte() })

        assertEquals(emptyList(), trackSummary(file, AudioFormat.M4A))
    }

    @Test
    fun `other formats are not walked at all`() {
        val file = mp4(soundTrack(samples = 200), videoTrack(samples = 2958))

        assertEquals(emptyList(), trackSummary(file, AudioFormat.MP3))
        assertEquals(emptyList(), trackSummary(File("nowhere-at-all.flac"), AudioFormat.FLAC))
    }

    // ── Building the files ──────────────────────────────────────────────────
    //
    // Written by hand rather than read from a fixture: what is being tested is a walk over
    // nested boxes, and a test that can move one of them is a test that says which one
    // matters. There is no media data — nothing here reads any.

    private fun mp4(vararg tracks: ByteArray): File {
        var moov = ByteArray(0)
        tracks.forEach { moov += it }
        return temp(box("ftyp", "M4A isom".encodeToByteArray()) + box("moov", moov))
    }

    private fun soundTrack(samples: Int) = trak(
        mdia(hdlr("soun"), box("minf", box("stbl", stsz(size = 371, samples = samples)))),
    )

    private fun videoTrack(samples: Int) = trak(
        mdia(hdlr("vide"), box("minf", box("stbl", stsz(size = 0, samples = samples)))),
    )

    private fun trak(mdia: ByteArray) = box("trak", box("tkhd", ByteArray(84)) + mdia)

    private fun mdia(hdlr: ByteArray, minf: ByteArray) =
        box("mdia", box("mdhd", ByteArray(24)) + hdlr + minf)

    /** Version and flags, four predefined bytes, then the handler this whole walk is after. */
    private fun hdlr(handler: String) =
        box("hdlr", int(0) + int(0) + handler.encodeToByteArray() + ByteArray(12))

    /** Version and flags, the size every sample shares, then how many there are. */
    private fun stsz(size: Int, samples: Int) = box("stsz", int(0) + int(size) + int(samples))

    private fun box(type: String, payload: ByteArray) =
        int(BOX_HEADER + payload.size) + type.encodeToByteArray() + payload

    private fun int(value: Int) = byteArrayOf(
        (value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte(),
    )

    private fun temp(bytes: ByteArray): File =
        File.createTempFile("built", ".m4a").apply {
            deleteOnExit()
            writeBytes(bytes)
        }

    private companion object {
        const val BOX_HEADER = 8
    }
}
