package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import soundvibe.shared.generated.resources.Res
import soundvibe.shared.generated.resources.bricolage_grotesque
import soundvibe.shared.generated.resources.jetbrains_mono

/**
 * The two faces the design runs on.
 *
 * Both files are **variable** fonts: one file covers the whole weight range rather than one
 * file per weight. The [Font] overload used here defaults `variationSettings` to
 * `FontVariation.Settings(weight, style)`, which is what actually pushes the `wght` axis —
 * without it every entry below would resolve to the file's default instance and all four
 * weights would render identically.
 *
 * Caveat: variation settings need Android API 26. `minSdk` is 24, so on 24–25 these render
 * at the default instance with synthetic bold instead. It degrades rather than crashing.
 */

/** Display face — headlines, track titles, body copy. */
@Composable
fun bricolageFamily(): FontFamily {
    val regular = Font(Res.font.bricolage_grotesque, FontWeight.Normal)
    val medium = Font(Res.font.bricolage_grotesque, FontWeight.Medium)
    val semiBold = Font(Res.font.bricolage_grotesque, FontWeight.SemiBold)
    val bold = Font(Res.font.bricolage_grotesque, FontWeight.Bold)
    return remember(regular, medium, semiBold, bold) {
        FontFamily(regular, medium, semiBold, bold)
    }
}

/**
 * Monospace face — every wide-tracked uppercase label ("NOW SPINNING", "18 TRACKS", the
 * OFF/ON caps on the deck). The even advance width is what makes those read as panel
 * lettering rather than as body text.
 */
@Composable
fun jetBrainsMonoFamily(): FontFamily {
    val regular = Font(Res.font.jetbrains_mono, FontWeight.Normal)
    val medium = Font(Res.font.jetbrains_mono, FontWeight.Medium)
    val bold = Font(Res.font.jetbrains_mono, FontWeight.Bold)
    return remember(regular, medium, bold) {
        FontFamily(regular, medium, bold)
    }
}
