package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import kotlin.math.roundToInt
import kotlin.math.sin

private val DefaultCellSize = 14.dp
private val DefaultCellGap = 8.dp

/**
 * A grid of small squares that a level meter climbs through, lighting the cells it reaches in
 * the accent. Quantised to whole cells rather than drawn as continuous bars — that is the
 * entire idea, and every other decision here serves it.
 *
 * Cells are laid out on a fixed pitch and the count falls out of however much room the caller
 * gives it, so the same component is a strip behind a headline or a full-screen backdrop
 * without any of its numbers changing.
 *
 * [unlitColor] paints the cells the bars have *not* reached, which draws the track they will
 * run along. It is transparent by default: showing the track states the grid up front, and
 * hiding it lets the bars appear out of nothing, which is the quieter of the two and the one
 * that does not put a permanent block of texture on the page. Unlit cells are skipped entirely
 * when it is fully transparent, so the default also happens to be the cheap one.
 *
 * [levels] and [peaks] are passed as functions of the column count, not as arrays, for two
 * reasons: the column count is only known once this has been measured, and calling them from
 * inside the draw scope means a per-frame source invalidates the *drawing* without recomposing
 * anything. They allocate one small array per frame, which is cheaper than the machinery that
 * would avoid it.
 *
 * [peaks] is the lone square that hangs above a bar and sinks back down — the mark of where the
 * level just was. Pass null for bars alone.
 */
@Composable
fun DotMatrixVisualizer(
    levels: (columns: Int) -> FloatArray,
    modifier: Modifier = Modifier,
    peaks: ((columns: Int) -> FloatArray)? = null,
    cellSize: Dp = DefaultCellSize,
    cellGap: Dp = DefaultCellGap,
    litColor: Color = SoundvibeColors.Accent,
    // For the visible track, `SoundvibeColors.Overlay.copy(alpha = 0.10f)` is the design's
    // grey: white at a tenth on the dark page, and still a legible dim grey on the light one,
    // which a fixed hex would not be.
    unlitColor: Color = Color.Transparent,
) {
    Canvas(modifier = modifier) {
        val cell = cellSize.toPx()
        val gap = cellGap.toPx()
        val pitch = cell + gap

        // The trailing cell needs no gap after it, hence the `+ gap` before dividing.
        val columns = ((size.width + gap) / pitch).toInt()
        val rows = ((size.height + gap) / pitch).toInt()
        if (columns <= 0 || rows <= 0) return@Canvas

        // Centred, so the remainder that does not divide evenly into a whole cell is split
        // between the two edges instead of all hanging off the right.
        val originX = (size.width - (columns * pitch - gap)) / 2f
        val originY = (size.height - (rows * pitch - gap)) / 2f

        val radius = CornerRadius(cell * 0.28f)
        val cellArea = Size(cell, cell)
        val drawUnlit = unlitColor.alpha > 0f

        val columnLevels = levels(columns)
        val columnPeaks = peaks?.invoke(columns)

        for (column in 0 until columns) {
            val litCells = (columnLevels[column].coerceIn(0f, 1f) * rows).roundToInt()
            // Held clear of the bar by a row: a peak sitting directly on top of its own bar
            // would read as one more lit cell, and the gap under it is what marks it as a peak.
            val peakRow = columnPeaks
                ?.let { (it[column].coerceIn(0f, 1f) * rows).roundToInt() }
                ?.takeIf { it > litCells + 1 }

            for (row in 0 until rows) {
                // Bars grow from the bottom, so cells are counted from there.
                val height = rows - row
                val lit = height <= litCells || height == peakRow
                if (!lit && !drawUnlit) continue

                drawRoundRect(
                    color = if (lit) litColor else unlitColor,
                    topLeft = Offset(originX + column * pitch, originY + row * pitch),
                    size = cellArea,
                    cornerRadius = radius,
                )
            }
        }
    }
}

/**
 * The number of bands the stand-in source generates. Resampled to whatever column count the
 * grid ends up with, so this is a property of the *signal*, not of the layout.
 */
private const val SourceBands = 32

/**
 * A stand-in spectrum: bands that move like music without listening to any.
 *
 * **There is no real audio behind this yet.** Decoded PCM does already leave the player — see
 * `PlayerAudioTap`, which copies it out for broadcasting — so real levels are reachable on
 * Android by splitting that into bands and publishing the result. That is a fair amount of work
 * for one visual, it needs a second implementation for iOS, and none of it changes how this
 * component looks, so the shape is settled first and the signal swapped in after.
 *
 * What it does instead is sum three sines per band at rates that share no common multiple, so
 * the pattern never visibly repeats, then tilt the result so low bands sit louder than high ones
 * the way a real spectrum does. Bars rise faster than they fall — a meter that decayed as fast
 * as it attacked would flicker rather than pulse.
 *
 * When [isActive] goes false everything sinks to nothing and the frame loop *stops*, leaving the
 * bare grey grid and no per-frame work behind it. A visualiser still dancing over a paused
 * track would be lying about it.
 */
@Composable
fun rememberSyntheticSpectrum(isActive: Boolean): Spectrum {
    val spectrum = remember { Spectrum() }

    LaunchedEffect(isActive) {
        var previousFrame = 0L
        while (true) {
            withFrameMillis { frame ->
                // Clamped because the first frame has no predecessor to measure against, and
                // because a dropped second of frames should not teleport the animation.
                val delta = if (previousFrame == 0L) 0f else (frame - previousFrame) / 1000f
                previousFrame = frame
                spectrum.advance(delta.coerceIn(0f, 0.05f), isActive)
            }
            // Nothing left to animate; the grid is grey and stays grey until isActive flips,
            // which restarts this effect.
            if (!isActive && spectrum.isSettled) break
        }
    }

    return spectrum
}

/**
 * The band values behind [rememberSyntheticSpectrum].
 *
 * The published arrays are replaced wholesale each frame rather than mutated in place. Reading
 * one from [DotMatrixVisualizer]'s draw scope is what ties the drawing to the frame loop — a
 * mutated array would change under the drawing without ever telling Compose to run it again.
 * The working copies are kept separately because each frame's value is computed from the last.
 */
@Stable
class Spectrum internal constructor() {

    private val levelWork = FloatArray(SourceBands)
    private val peakWork = FloatArray(SourceBands)

    private var bandLevels by mutableStateOf(FloatArray(SourceBands))
    private var bandPeaks by mutableStateOf(FloatArray(SourceBands))

    /** Seconds since the source started, which is the only input the waveform has. */
    private var elapsed = 0f

    /** Fades the whole thing in and out with playback rather than cutting it. */
    private var energy = 0f

    internal val isSettled: Boolean
        get() = energy < Silent && peakWork.all { it < Silent }

    fun levels(columns: Int): FloatArray = resampled(bandLevels, columns)

    fun peaks(columns: Int): FloatArray = resampled(bandPeaks, columns)

    internal fun advance(delta: Float, isActive: Boolean) {
        elapsed += delta
        energy += ((if (isActive) 1f else 0f) - energy) * (delta * EnergyRate).coerceAtMost(1f)

        val attack = (delta * AttackRate).coerceAtMost(1f)
        val decay = (delta * DecayRate).coerceAtMost(1f)

        for (band in levelWork.indices) {
            val target = shape(band) * energy

            levelWork[band] += (target - levelWork[band]) *
                if (target > levelWork[band]) attack else decay
            peakWork[band] = maxOf(peakWork[band] - delta * PeakFallRate, levelWork[band])
        }

        bandLevels = levelWork.copyOf()
        bandPeaks = peakWork.copyOf()
    }

    /** One band's target level, before playback energy is applied. */
    private fun shape(band: Int): Float {
        val phase = band * 0.55f
        val wave = 0.50f * unit(elapsed * 0.7f + phase) +
            0.30f * unit(elapsed * 3.1f + phase * 2.4f) +
            0.20f * unit(elapsed * 5.7f - phase * 1.7f)

        val tilt = 1f - 0.45f * (band.toFloat() / (SourceBands - 1))
        // A floor under it, so a playing track always shows a base row or two rather than going
        // dark during a trough of a signal that is not really there.
        return (0.18f + 0.82f * wave) * tilt
    }

    /** A sine mapped from -1..1 onto 0..1. */
    private fun unit(x: Float): Float = 0.5f + 0.5f * sin(x)

    /**
     * Nearest-neighbour, deliberately. The grid quantises to whole cells anyway, so anything
     * smarter would be rounded away before it reached the screen.
     */
    private fun resampled(source: FloatArray, columns: Int): FloatArray {
        if (columns <= 0) return FloatArray(0)
        if (columns == 1) return floatArrayOf(source[0])
        return FloatArray(columns) { column -> source[column * (source.size - 1) / (columns - 1)] }
    }

    private companion object {
        /** Fraction of the remaining distance closed per second, toward the target. */
        const val EnergyRate = 2.2f
        const val AttackRate = 14f
        const val DecayRate = 5f

        /** Levels per second the held peak sinks by. */
        const val PeakFallRate = 0.45f

        /** Below this, a level is off as far as a grid of whole cells is concerned. */
        const val Silent = 0.001f
    }
}
