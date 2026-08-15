package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.hamgar.soundvibe.domain.model.DisplayFont
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource
import soundvibe.shared.generated.resources.Res
import soundvibe.shared.generated.resources.archivo
import soundvibe.shared.generated.resources.bricolage_grotesque
import soundvibe.shared.generated.resources.host_grotesk
import soundvibe.shared.generated.resources.jetbrains_mono
import soundvibe.shared.generated.resources.pixelify_sans

/**
 * The faces the design runs on: one of the interchangeable display faces, plus the fixed
 * mono.
 *
 * Every file is a **variable** font: one file covers the whole weight range rather than one
 * file per weight. The [Font] overload used here defaults `variationSettings` to
 * `FontVariation.Settings(weight, style)`, which is what actually pushes the `wght` axis —
 * without it every entry below would resolve to the file's default instance and all four
 * weights would render identically.
 *
 * Caveat: variation settings need Android API 26. `minSdk` is 24, so on 24–25 these render
 * at the default instance with synthetic bold instead. It degrades rather than crashing.
 */

/**
 * The display face the user picked — headlines, track titles, body copy.
 *
 * Every one carries the same four weights, so the type scale in [soundvibeTypography] does not
 * change with the choice: only the shapes do. That is the whole reason the scale can name
 * weights rather than per-face constants.
 */
@Composable
fun displayFamily(font: DisplayFont): FontFamily = when (font) {
    DisplayFont.BRICOLAGE -> variableFamily(Res.font.bricolage_grotesque)
    DisplayFont.ARCHIVO -> variableFamily(Res.font.archivo)
    DisplayFont.HOST_GROTESK -> variableFamily(Res.font.host_grotesk)
    DisplayFont.PIXELIFY -> variableFamily(Res.font.pixelify_sans)
}

/**
 * Monospace face — every wide-tracked uppercase label ("NOW SPINNING", "18 TRACKS", the
 * OFF/ON caps on the deck). The even advance width is what makes those read as panel
 * lettering rather than as body text.
 *
 * Deliberately **not** part of [DisplayFont]: swapping a proportional face in here would take
 * the hardware feel of the design with it, so it is fixed whatever the user picks.
 */
@Composable
fun jetBrainsMonoFamily(): FontFamily = variableFamily(Res.font.jetbrains_mono)

/**
 * One variable file exposed as the four weights the type scale asks for.
 *
 * Keyed on the resource so switching display face rebuilds the family; `remember` on the
 * individual [Font] values is what stops every recomposition allocating four new ones.
 */
@Composable
private fun variableFamily(resource: FontResource): FontFamily {
    val regular = Font(resource, FontWeight.Normal)
    val medium = Font(resource, FontWeight.Medium)
    val semiBold = Font(resource, FontWeight.SemiBold)
    val bold = Font(resource, FontWeight.Bold)
    return remember(regular, medium, semiBold, bold) {
        FontFamily(regular, medium, semiBold, bold)
    }
}
