package com.hamgar.soundvibe.domain.model

/**
 * The stored form of a hand-entered colour: six uppercase hex digits, no `#`.
 *
 * Named for the custom accent, which was the first of them; [AppSettings.backgroundScrimHex]
 * now shares it, because a colour someone types is a colour someone types and two parsers
 * would only differ by accident.
 *
 * A plain string rather than a colour type because [AppSettings] is deliberately free of UI
 * types — the design system turns this into something paintable. Normalising on the way in
 * means the settings screen, the persistence layer and the palette all agree on one spelling,
 * so `#7c5cff` and `7C5CFF` cannot end up looking like two different preferences.
 */
object AccentHex {

    /** Digits in the canonical form. */
    private const val FULL_LENGTH = 6

    /** Digits in CSS's `#abc` shorthand, where each stands for a doubled pair. */
    private const val SHORT_LENGTH = 3

    /**
     * The canonical form of [input], or null if it is not a colour.
     *
     * Accepts a leading `#`, either case, surrounding whitespace, and the three-digit
     * shorthand — all four are things someone pasting a value from a design tool or a browser
     * will actually type. Rejects everything else rather than salvaging it: a half-typed
     * `7C5C` has no defensible interpretation, and guessing one would apply a colour the user
     * never chose.
     *
     * Alpha is not accepted. The accent is composited against pages of both polarities and
     * used to derive the wash, so a translucent one would read as two different colours
     * depending on the screen behind it.
     */
    fun normalize(input: String): String? {
        val digits = input.trim().removePrefix("#")
        if (!digits.all { it.isHexDigit() }) return null
        return when (digits.length) {
            FULL_LENGTH -> digits.uppercase()
            SHORT_LENGTH -> digits.uppercase().map { "$it$it" }.joinToString("")
            else -> null
        }
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
