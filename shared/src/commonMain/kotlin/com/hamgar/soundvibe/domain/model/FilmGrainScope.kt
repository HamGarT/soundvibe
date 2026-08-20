package com.hamgar.soundvibe.domain.model

/**
 * Where the film grain is laid — see
 * [com.hamgar.soundvibe.core.designsystem.component.filmGrain].
 *
 * Three states rather than a switch because "on" turned out to be two different things, and
 * they look nothing alike. The difference is not how much texture there is but *what it lands
 * on*: over the whole picture it crosses type, controls and artwork alike, which is the
 * analogue-print look; confined to the background it is a surface the app sits on, and every
 * word on screen stays as crisp as it was.
 */
enum class FilmGrainScope {
    OFF,

    /**
     * The app's own background only — the page fill and a background photograph. Never
     * anything drawn on top of it, and not the dim a modal brings with it: that dim belongs to
     * the sheet, not to the page, and texture on it reads as texture on the sheet.
     *
     * Drawn *under* the content rather than clipped away from it: the texture goes down first
     * and every screen, row, label, control and sheet is painted over it. Nothing on top has
     * to know this exists, and nothing on top is touched by it.
     */
    BACKDROP,

    /**
     * Over everything the app draws, type and controls included.
     *
     * One texture over the whole picture — laid at the root, after every screen, sheet and
     * control has been drawn.
     */
    EVERYWHERE,
    ;

    /** For the segmented control, which shows three words and not three enum names. */
    val label: String
        get() = when (this) {
            OFF -> "Off"
            BACKDROP -> "Background"
            EVERYWHERE -> "Everywhere"
        }
}
