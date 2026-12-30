package com.hamgar.soundvibe.domain.repository

import com.hamgar.soundvibe.domain.model.AppSettings
import kotlinx.coroutines.flow.StateFlow

/**
 * The single source of preferences for the process.
 *
 * A [StateFlow] rather than a suspending read because several screens observe the same
 * values at once — Settings edits them while Now Playing reacts to `spinRecord` and
 * `showUtilityRow` — and every one of them needs the change immediately.
 *
 * [update] takes a transform rather than a whole [AppSettings] so a caller changing one
 * field cannot silently clobber another that moved in between.
 */
interface SettingsRepository {

    val settings: StateFlow<AppSettings>

    fun update(transform: (AppSettings) -> AppSettings)
}
