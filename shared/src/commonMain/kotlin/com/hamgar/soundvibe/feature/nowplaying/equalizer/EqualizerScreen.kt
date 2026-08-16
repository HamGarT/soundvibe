package com.hamgar.soundvibe.feature.nowplaying.equalizer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.SoundvibeSwitch
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.jetBrainsMonoFamily
import com.hamgar.soundvibe.domain.model.EqBand
import com.hamgar.soundvibe.domain.model.EqPreset
import com.hamgar.soundvibe.domain.model.EqualizerSettings
import kotlin.math.abs
import kotlin.math.roundToInt

/* ── The design's values, expressed against the theme ─────────────────────────
 *
 * Every fill here is an alpha over the page — `rgba(255,255,255,.05)` and friends — so they
 * derive from `Overlay`, which is white on the dark scheme and near-black on the light one.
 * That is what lets the same alphas read correctly under both.
 */
private val PageMargin = 22.dp
private val CardFill: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.05f)
private val CardBorder: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.07f)
private val RowDivider: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.07f)
private val ButtonBorder: Color @Composable @ReadOnlyComposable get() = SoundvibeColors.Overlay.copy(alpha = 0.14f)

/** The slider well: a groove cut into the panel, so it is darker than anything around it. */
private val SliderWell = Color.Black.copy(alpha = 0.45f)

/** How tall a band slider's travel is. Fixed, because the scale beside it is drawn to match. */
private val SliderTravel = 184.dp
private val KnobWidth = 26.dp
private val KnobHeight = 15.dp

/**
 * The equaliser, pushed over the turntable screen from the equaliser mark in its utility row.
 *
 * A full-screen overlay rather than a [com.hamgar.soundvibe.core.navigation.Route] or a sheet.
 * Not a route because it belongs to the track you are listening to — leaving the player to
 * reach it and coming back would break that; not a sheet because six 184dp sliders, a preamp
 * and two effect rows are a screenful, and a sheet holding a screenful is just a screen with a
 * handle drawn on it.
 *
 * Composed unconditionally with [visible] passed in, like the sheets it sits beside: wrapped
 * in an `if`, dismissing it would drop it from the composition instantly and there would be
 * nothing left to animate out.
 *
 * **The controls stay live while [EqualizerSettings.enabled] is off.** The panel dims to say
 * the curve is not in force, but the sliders still move — dialling a shape in and *then*
 * switching it on is the normal way to use an equaliser, and inert controls would make that
 * impossible.
 */
// For BackHandler, the same opt-in `App` makes for the app-level one.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EqualizerScreen(
    visible: Boolean,
    settings: EqualizerSettings,
    onClose: () -> Unit,
    onToggleEnabled: () -> Unit,
    onPresetSelected: (EqPreset) -> Unit,
    onBandGainChange: (EqBand, Int) -> Unit,
    onPreampChange: (Int) -> Unit,
    onToggleBassBoost: () -> Unit,
    onToggleSpatialAudio: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    /** Applied to the content; the page fill stays full-bleed behind the system bars. */
    contentPadding: PaddingValues = PaddingValues(),
) {
    // Registered here rather than in `App`, and enabled only while the panel is up, so back
    // closes the equaliser before it starts popping the app's own stack.
    BackHandler(enabled = visible) { onClose() }

    AnimatedVisibility(
        visible = visible,
        // Enters from the right and leaves the same way: the chevron in its header says this
        // was pushed over the player, and a panel that slid up would be promising a sheet.
        enter = slideInHorizontally(tween(TransitionMillis, easing = FastOutSlowInEasing)) { it } +
            fadeIn(tween(TransitionMillis)),
        exit = slideOutHorizontally(tween(TransitionMillis, easing = FastOutSlowInEasing)) { it } +
            fadeOut(tween(TransitionMillis)),
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Opaque: this covers the player rather than floating over it, and a
                // translucent panel would leave the turntable legible behind the sliders.
                .background(SoundvibeColors.Page)
                .padding(contentPadding),
        ) {
            EqualizerHeader(
                enabled = settings.enabled,
                onClose = onClose,
                onToggleEnabled = onToggleEnabled,
            )

            // Dimmed, not disabled — see the note on this composable.
            val contentAlpha by animateFloatAsState(
                targetValue = if (settings.enabled) 1f else 0.45f,
                animationSpec = tween(200),
                label = "eq-content",
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .alpha(contentAlpha)
                    .padding(start = PageMargin, end = PageMargin, top = 14.dp, bottom = 30.dp),
            ) {
                PresetRow(selected = settings.preset, onPresetSelected = onPresetSelected)

                Spacer(Modifier.height(20.dp))
                BandPanel(settings = settings, onBandGainChange = onBandGainChange)

                Spacer(Modifier.height(16.dp))
                PreampCard(preampDb = settings.preampDb, onPreampChange = onPreampChange)

                Spacer(Modifier.height(14.dp))
                EffectsCard(
                    bassBoost = settings.bassBoost,
                    spatialAudio = settings.spatialAudio,
                    onToggleBassBoost = onToggleBassBoost,
                    onToggleSpatialAudio = onToggleSpatialAudio,
                )

                Spacer(Modifier.height(20.dp))
                ResetButton(onReset = onReset)
            }
        }
    }
}

private const val TransitionMillis = 260

/* ── Cabecera ─────────────────────────────────────────────────────────────── */
/**
 * Back, the title, and the master switch.
 *
 * Not [com.hamgar.soundvibe.core.designsystem.component.ScreenHeader]: that one balances its
 * title against a 24dp trailing slot, and the 44dp switch here would push the title off
 * centre. The measurements are the design's own.
 */
@Composable
private fun EqualizerHeader(enabled: Boolean, onClose: () -> Unit, onToggleEnabled: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PageMargin, end = PageMargin, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ChevronLeft(modifier = Modifier.clickable(onClick = onClose))

        Text(
            text = "Equaliser",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = SoundvibeColors.TextPrimary,
        )

        SoundvibeSwitch(checked = enabled, onToggle = onToggleEnabled)
    }
}

/* ── Ajustes preestablecidos ──────────────────────────────────────────────── */
/**
 * The named curves, as chips.
 *
 * [selected] is null once the sliders have been moved off every preset, and no chip is lit —
 * which is the honest reading. Lighting the nearest one would claim the track is being played
 * through a curve it is not.
 */
@Composable
private fun PresetRow(selected: EqPreset?, onPresetSelected: (EqPreset) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EqPreset.entries.forEach { preset ->
            val isSelected = preset == selected
            val shape = RoundedCornerShape(11.dp)
            Text(
                text = preset.label,
                style = MonoCaption.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                color = if (isSelected) SoundvibeColors.Accent else SoundvibeColors.TextSecondary,
                modifier = Modifier
                    .clip(shape)
                    .background(
                        if (isSelected) SoundvibeColors.Accent.copy(alpha = 0.14f) else CardFill,
                    )
                    .border(
                        1.dp,
                        if (isSelected) SoundvibeColors.Accent.copy(alpha = 0.45f) else CardBorder,
                        shape,
                    )
                    .clickable { onPresetSelected(preset) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/* ── Bandas ───────────────────────────────────────────────────────────────── */
/**
 * The six sliders on their raised panel, with the decibel scale down the left.
 *
 * The scale is a column of its own rather than labels on the first slider: it belongs to all
 * six, and hanging it off one would make that slider read as the only one measured.
 */
@Composable
private fun BandPanel(settings: EqualizerSettings, onBandGainChange: (EqBand, Int) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(SoundvibeColors.CardRaisedTop, SoundvibeColors.CardRaisedBottom),
                ),
            ),
    ) {
        // The highlight along the top edge — what makes the panel read as catching light from
        // above rather than as a flat rectangle.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.6.dp)
                .background(SoundvibeColors.Overlay.copy(alpha = 0.09f)),
        )

        Row(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GainScale()
            EqBand.entries.forEach { band ->
                BandSlider(
                    band = band,
                    gainDb = settings.gainAt(band),
                    onGainChange = { onBandGainChange(band, it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * +12 / 0 / −12 down the side of the sliders.
 *
 * Pushed down by the height of a band's gain readout so that "+12" sits level with the top of
 * the travel and "−12" with the bottom — the scale has to line up with what it measures.
 */
@Composable
private fun GainScale() {
    Column(
        modifier = Modifier.width(24.dp).height(SliderTravel).padding(top = 23.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf("+12", "0", "−12").forEach { label ->
            Text(text = label, style = MonoCaption.copy(fontSize = 9.sp), color = SoundvibeColors.TextMuted)
        }
    }
}

/**
 * One band: its current gain, the fader, and the frequency it moves.
 *
 * The fill is drawn *from the centre line*, not from the bottom, because 0 dB is the neutral
 * position rather than "none" — a bar growing from the floor would read as a volume, and a cut
 * would be indistinguishable from a small boost.
 */
@Composable
private fun BandSlider(
    band: EqBand,
    gainDb: Int,
    onGainChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isNeutral = gainDb == 0
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = formatGain(gainDb),
            style = MonoCaption.copy(fontSize = 10.sp),
            color = if (isNeutral) SoundvibeColors.TextMuted else SoundvibeColors.Accent,
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(SliderTravel)
                .pointerInput(Unit) {
                    detectTapGestures { offset -> onGainChange(gainAtY(offset.y, size.height)) }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        onGainChange(gainAtY(change.position.y, size.height))
                    }
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            val travel = maxHeight
            val knobFraction = gainFraction(gainDb)

            // The groove, full height and thin, drawn under everything else.
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(travel)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SliderWell),
            )

            // The travelled part, between the centre line and the knob. Either side of centre,
            // hence the min/abs rather than a height measured from one end.
            val fillTop = minOf(knobFraction, 0.5f)
            val fillHeight = abs(knobFraction - 0.5f)
            Box(
                modifier = Modifier
                    .offset(y = travel * fillTop)
                    .width(5.dp)
                    .height(travel * fillHeight)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isNeutral) Color.Transparent else SoundvibeColors.Accent),
            )

            Knob(
                offsetY = travel * knobFraction - KnobHeight / 2f,
                lineColor = if (isNeutral) SoundvibeColors.TextMuted else SoundvibeColors.Accent,
            )
        }

        Text(
            text = band.label,
            style = MonoCaption.copy(fontSize = 10.sp),
            color = SoundvibeColors.TextSecondary,
        )
    }
}

/** The fader cap: a lozenge with a coloured line across it, lit from above. */
@Composable
private fun Knob(offsetY: Dp, lineColor: Color) {
    Box(
        modifier = Modifier
            .offset(y = offsetY)
            .size(width = KnobWidth, height = KnobHeight)
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.verticalGradient(
                    listOf(SoundvibeColors.CardRaisedTop, SoundvibeColors.CardRaisedBottom),
                ),
            )
            .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.22f), RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp)
                .height(1.6.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(lineColor),
        )
    }
}

/* ── Preamplificador ──────────────────────────────────────────────────────── */
@Composable
private fun PreampCard(preampDb: Int, onPreampChange: (Int) -> Unit) {
    FlatPanel(contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Preamp",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = SoundvibeColors.TextPrimary,
                )
                Text(
                    text = "${formatGain(preampDb)} dB",
                    style = MonoCaption.copy(fontSize = 11.sp),
                    color = SoundvibeColors.Accent,
                )
            }

            Spacer(Modifier.height(14.dp))
            PreampSlider(preampDb = preampDb, onPreampChange = onPreampChange)
        }
    }
}

/**
 * The preamp's own track. Horizontal where the bands are vertical, because it is one value
 * across the whole curve rather than one of a set being compared against each other.
 */
@Composable
private fun PreampSlider(preampDb: Int, onPreampChange: (Int) -> Unit) {
    val range = EqualizerSettings.PREAMP_RANGE
    val span = (range.last - range.first).toFloat()
    val fraction = (preampDb - range.first) / span
    val thumb = 15.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset -> onPreampChange(preampAtX(offset.x, size.width)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    onPreampChange(preampAtX(change.position.x, size.width))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = maxWidth

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(SliderWell.copy(alpha = 0.40f)),
        )
        Box(
            modifier = Modifier
                .width(trackWidth * fraction)
                .height(4.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(SoundvibeColors.Accent),
        )
        Box(
            modifier = Modifier
                // Inset by the thumb's own width so it stays inside the track at both ends
                // instead of hanging half off the edge.
                .offset(x = (trackWidth - thumb) * fraction)
                .size(thumb)
                .clip(CircleShape)
                .background(SoundvibeColors.TextPrimary),
        )
    }
}

/* ── Efectos ──────────────────────────────────────────────────────────────── */
@Composable
private fun EffectsCard(
    bassBoost: Boolean,
    spatialAudio: Boolean,
    onToggleBassBoost: () -> Unit,
    onToggleSpatialAudio: () -> Unit,
) {
    FlatPanel(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        Column {
            EffectRow(
                title = "Bass boost",
                subtitle = "Lift below 120 Hz",
                checked = bassBoost,
                onToggle = onToggleBassBoost,
                showDivider = true,
            )
            EffectRow(
                title = "Spatial audio",
                subtitle = "Widen the stereo field",
                checked = spatialAudio,
                onToggle = onToggleSpatialAudio,
                showDivider = false,
            )
        }
    }
}

/** [showDivider] draws the hairline *below* the row, so the last one ends on the card's border
 *  rather than on a stray line. */
@Composable
private fun EffectRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    showDivider: Boolean,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Weighted so a long subtitle wraps instead of squeezing the switch.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = SoundvibeColors.TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            SoundvibeSwitch(checked = checked, onToggle = onToggle)
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(RowDivider))
        }
    }
}

/* ── Restablecer ──────────────────────────────────────────────────────────── */
@Composable
private fun ResetButton(onReset: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text = "RESET TO FLAT",
        style = MonoCaption.copy(fontSize = 11.sp, letterSpacing = 1.3.sp),
        color = SoundvibeColors.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, ButtonBorder, shape)
            .clickable(onClick = onReset)
            .padding(vertical = 14.dp),
    )
}

/* ── Piezas compartidas ───────────────────────────────────────────────────── */
/** The flat, hairline-bordered container the preamp and the effect rows sit in. */
@Composable
private fun FlatPanel(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, CardBorder, shape)
            .padding(contentPadding),
    ) {
        content()
    }
}

/** The fixed mono face every wide-tracked label in the app is set in. */
private val MonoCaption
    @Composable get() = MaterialTheme.typography.labelSmall.copy(
        fontFamily = jetBrainsMonoFamily(),
        letterSpacing = 0.sp,
    )

/**
 * A gain written the way a mixing desk writes it: signed, and with a real minus sign rather
 * than a hyphen so the digits stay optically aligned in the mono face.
 */
private fun formatGain(db: Int): String = when {
    db > 0 -> "+$db"
    db < 0 -> "−${-db}"
    else -> "0"
}

/** Where a band sits in its travel, 0f at +12 dB (the top) and 1f at −12 dB. */
private fun gainFraction(db: Int): Float {
    val range = EqualizerSettings.GAIN_RANGE
    return (range.last - db).toFloat() / (range.last - range.first).toFloat()
}

/** The inverse: the gain a touch at [y] in a track [height] px tall is asking for. */
private fun gainAtY(y: Float, height: Int): Int {
    if (height <= 0) return 0
    val range = EqualizerSettings.GAIN_RANGE
    val fraction = (y / height).coerceIn(0f, 1f)
    return (range.last - fraction * (range.last - range.first)).roundToInt()
        .coerceIn(range.first, range.last)
}

private fun preampAtX(x: Float, width: Int): Int {
    if (width <= 0) return 0
    val range = EqualizerSettings.PREAMP_RANGE
    val fraction = (x / width).coerceIn(0f, 1f)
    return (range.first + fraction * (range.last - range.first)).roundToInt()
        .coerceIn(range.first, range.last)
}
