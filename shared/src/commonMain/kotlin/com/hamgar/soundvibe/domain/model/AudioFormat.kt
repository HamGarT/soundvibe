package com.hamgar.soundvibe.domain.model

enum class AudioFormat(val label: String) {
    MP3("MP3"),
    FLAC("FLAC"),
    WAV("WAV"),
    M4A("M4A"),
    AAC("AAC"),
    OTHER("OTHER");

    companion object {
        fun fromExtension(extension: String): AudioFormat = when (extension.lowercase()) {
            "mp3" -> MP3
            "flac" -> FLAC
            "wav", "wave" -> WAV
            "m4a" -> M4A
            "aac" -> AAC
            else -> OTHER
        }
    }
}
