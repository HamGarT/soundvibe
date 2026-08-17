package com.hamgar.soundvibe.feature.settings

import com.hamgar.soundvibe.domain.model.Account

import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.domain.model.PlayBucket

/** Progress of a manual library rescan, which drives the label on the "Rescan device" row. */
enum class ScanState { IDLE, SCANNING, DONE }

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val playTime: PlayTimeUiState = PlayTimeUiState(),
    /** Total size of every track in the library, pre-formatted. */
    val storageUsed: String = "—",
    val scanState: ScanState = ScanState.IDLE,
    /** Null when signed out, which hides the Account section entirely. */
    val account: Account? = null,
) {
    val scanLabel: String
        get() = when (scanState) {
            ScanState.IDLE -> "SCAN"
            ScanState.SCANNING -> "SCANNING"
            ScanState.DONE -> "DONE"
        }
}

data class PlayTimeUiState(
    /** Listening time over the last seven days, e.g. `"12.4 h"`. */
    val weekTotal: String = "0 h",
    val dailyAverage: String = "0 m",
    val trackCount: Int = 0,
    /**
     * Everything ever played, e.g. `"318 h"` — not a window, unlike every other figure here.
     *
     * Coarser than the rest on purpose: at the scale of a lifetime, minutes are noise, and the
     * figure sits in a row of three where the other two are the size of a week.
     */
    val allTime: String = "0 h",
    /** Oldest first, so the chart reads left to right. */
    val buckets: List<PlayBucket> = emptyList(),
) {
    /** The tallest column, used to scale the rest. Never zero, so an empty week cannot
     *  divide by it. */
    val peakPlayCount: Int
        get() = buckets.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
}
