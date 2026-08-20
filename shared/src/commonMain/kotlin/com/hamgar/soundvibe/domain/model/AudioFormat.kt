package com.hamgar.soundvibe.domain.model

enum class AudioFormat(val label: String) {
    MP3("MP3"),
    FLAC("FLAC"),
    WAV("WAV"),
    M4A("M4A"),
    AAC("AAC"),
    OGG("OGG"),
    OPUS("Opus"),
    OTHER("OTHER");

    companion object {
        fun fromExtension(extension: String): AudioFormat = when (extension.lowercase()) {
            "mp3" -> MP3
            "flac" -> FLAC
            "wav", "wave" -> WAV
            // .m4b (audiobook) and .m4p are the same MP4 container as an .m4a and are
            // tagged the same way. So is a .mp4 that holds only audio, but that one is
            // only accepted through its MIME type, because video uses the name too.
            "m4a", "m4b", "m4p" -> M4A
            "aac" -> AAC
            // .oga is Ogg audio under a name that says so; both hold Vorbis here.
            "ogg", "oga" -> OGG
            "opus" -> OPUS
            else -> OTHER
        }

        /**
         * The MIME type the media index reports, for files whose name does not say enough.
         *
         * That happens more than it sounds like it would: a downloaded track arrives as
         * `.mp4`, or the display name carries no extension at all. Without this those land
         * in [OTHER], and editing their tags is refused as "not supported" even though the
         * tagging library writes them perfectly well.
         */
        fun fromMimeType(mimeType: String?): AudioFormat = when (mimeType?.lowercase()) {
            "audio/mpeg", "audio/mp3", "audio/x-mp3", "audio/x-mpeg" -> MP3
            "audio/flac", "audio/x-flac" -> FLAC
            "audio/wav", "audio/wave", "audio/x-wav", "audio/vnd.wave" -> WAV
            "audio/mp4", "audio/mp4a-latm", "audio/m4a", "audio/x-m4a" -> M4A
            "audio/aac", "audio/aacp", "audio/x-aac", "audio/x-hx-aac-adts" -> AAC
            "audio/ogg", "application/ogg", "audio/vorbis", "audio/x-vorbis+ogg" -> OGG
            "audio/opus", "audio/ogg; codecs=opus" -> OPUS
            else -> OTHER
        }

        /** The extension decides; the MIME type only steps in when it identifies nothing. */
        fun from(extension: String, mimeType: String?): AudioFormat =
            fromExtension(extension).takeIf { it != OTHER } ?: fromMimeType(mimeType)
    }
}
