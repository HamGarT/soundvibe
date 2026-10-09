package com.hamgar.soundvibe.feature.settings.advanced

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.BackgroundImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.SoundvibeSwitch
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.accentSpec
import com.hamgar.soundvibe.core.designsystem.component.LocalFilmGrain
import com.hamgar.soundvibe.core.designsystem.component.filmGrainBehind
import com.hamgar.soundvibe.core.designsystem.theme.AmbientGlow
import com.hamgar.soundvibe.core.designsystem.theme.colorFromHex
import com.hamgar.soundvibe.core.designsystem.theme.contrastRatio
import com.hamgar.soundvibe.core.designsystem.theme.customAccentSpec
import com.hamgar.soundvibe.core.designsystem.theme.jetBrainsMonoFamily
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.FilmGrainScope
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.GlowStyle
import com.hamgar.soundvibe.feature.settings.component.FlatCard
import com.hamgar.soundvibe.feature.settings.component.RaisedCard
import com.hamgar.soundvibe.feature.settings.component.SegmentedControl
import com.hamgar.soundvibe.feature.settings.component.SettingsRow
import com.hamgar.soundvibe.feature.settings.component.SettingsText
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

private val PageMargin = 22.dp

/** The two pages an accent has to survive, drawn behind the preview swatches. */
private val DarkPage = Color(0xFF000000)
private val LightPage = Color(0xFFFFFFFF)

/**
 * Advanced appearance.
 *
 * One control that the six-swatch picker in Settings cannot express: an accent given as a hex
 * code. Everything downstream of the accent — the ambient wash, the crate tints, the accent
 * container — is generated from its OKLCH *hue*, so a custom colour slots into the existing
 * machinery rather than bypassing it, and turning the glow up still turns up a wash of the
 * colour that was typed.
 *
 * The screen is mostly explanation, deliberately. A hex field that silently returns a
 * different colour on the light scheme would look broken; the preview shows both resolved
 * values side by side with their contrast, so the correction is visible as a correction.
 */
@Composable
fun AdvancedAppearanceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** See [com.hamgar.soundvibe.feature.settings.SettingsScreen] — the background is
     *  full-bleed while the content stays inside the safe area. */
    contentPadding: PaddingValues = PaddingValues(),
    glowLevel: GlowLevel = GlowLevel.SOFT,
    glowStyle: GlowStyle = GlowStyle.SOLID,
    viewModel: AdvancedAppearanceViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val accent = SoundvibeColors.Accent

    // With a background image in force this page must not paint over it — this is the screen
    // the image is chosen on, so hiding it here would make the whole feature look broken.
    val hasBackgroundImage = uiState.backgroundImagePath != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (hasBackgroundImage) {
                    Modifier
                } else {
                    Modifier
                        // The same lifted page Settings uses — this reads as a sheet pushed
                        // over it, not as a different part of the app.
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    // Page rather than Ink: these follow a chosen background
                                    // colour, which Ink deliberately does not. See
                                    // SoundvibeColorScheme.page.
                                    0.0f to SoundvibeColors.PageElevated,
                                    0.6f to lerp(
                                        SoundvibeColors.PageElevated,
                                        SoundvibeColors.Page,
                                        0.7f,
                                    ),
                                    1.0f to SoundvibeColors.Page,
                                ),
                            ),
                        )
                        // The lifted page covers the app's backdrop, so in BACKDROP mode the
                        // texture has to be laid again here — under this screen's own content.
                        .filmGrainBehind(
                            enabled = LocalFilmGrain.current.onBackdrop,
                            strength = LocalFilmGrain.current.strength,
                        )
                },
            ),
    ) {
        // This page paints its own background, which hides the app-root wash, so the same one is
        // laid back over it — see SettingsScreen, which has the identical problem.
        if (!hasBackgroundImage) {
            AmbientGlow(glowLevel, style = glowStyle)
        }

        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            Header(onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    // The bottom padding is inside the scroll container, so it scrolls:
                    // room for the floating transport drawn over this screen.
                    .padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = 14.dp,
                        bottom = 40.dp + LocalMiniPlayerInset.current,
                    ),
            ) {
                SectionLabel("Custom accent", modifier = Modifier.padding(bottom = 12.dp))

                RaisedCard {
                    Column {
                        HexField(
                            value = uiState.draft,
                            isValid = uiState.normalized != null,
                            accent = accent,
                            onValueChange = viewModel::onDraftChanged,
                        )

                        Text(
                            text = if (uiState.normalized != null) {
                                "Applied. The glow, crate tints and highlights all follow this hue."
                            } else if (uiState.draft.isEmpty()) {
                                "Six hex digits. Three-digit shorthand works too."
                            } else {
                                "Not a colour yet — keep typing."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = SoundvibeColors.TextSecondary,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }

                // Only once there is something to preview: an empty state would show the
                // preset's two values, which the swatch picker in Settings already covers.
                val previewHex = uiState.normalized
                if (previewHex != null) {
                    SectionLabel(
                        "How it resolves",
                        modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
                    )
                    ResolvedPreview(hex = previewHex)
                }

                SectionLabel(
                    "Background image",
                    modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
                )

                BackgroundImageCard(
                    path = uiState.backgroundImagePath,
                    scrim = uiState.backgroundScrim,
                    appliedColor = uiState.colorApplied,
                    colorDraft = uiState.colorDraft,
                    colorNormalized = uiState.colorNormalized,
                    isPicking = uiState.isPickingImage,
                    accent = accent,
                    onPick = viewModel::onPickImage,
                    onRemove = viewModel::onRemoveImage,
                    onScrimChanged = viewModel::onScrimChanged,
                    onColorDraftChanged = viewModel::onColorDraftChanged,
                    onClearColor = viewModel::onClearColor,
                )

                // Under the background card rather than in a section of its own, because it
                // is a property of the photograph and means nothing without one. Hidden when
                // no image is set, the same way the grain's strength is hidden under "Off":
                // a control for a thing that is not there is a question the user cannot
                // answer.
                if (uiState.backgroundImagePath != null) {
                    // Inert where the platform cannot blur, rather than gone: a setting that
                    // vanishes on some phones is one the user cannot ask about. The row stays,
                    // says why, and does nothing.
                    val toggleFrosted: (() -> Unit)? =
                        if (uiState.frostedGlassSupported) {
                            viewModel::onFrostedGlassToggled
                        } else {
                            null
                        }
                    val frostedOn = uiState.frostedGlass && uiState.frostedGlassSupported

                    FlatCard(modifier = Modifier.padding(top = 12.dp)) {
                        SettingsRow(
                            title = "Frosted glass",
                            // Three sentences for three different situations, because an
                            // unsupported device is not an off switch and should not be told
                            // the same thing. The unsupported one names the version, so it
                            // reads as a fact about the phone rather than a fault in the app.
                            subtitle = when {
                                !uiState.frostedGlassSupported ->
                                    "Needs Android 12 or newer. This device shows the image " +
                                        "sharp."
                                frostedOn -> "The image sits out of focus behind the app."
                                else -> "The image is shown sharp."
                            },
                            showDivider = false,
                            onClick = toggleFrosted,
                        ) {
                            SoundvibeSwitch(
                                checked = frostedOn,
                                onToggle = { toggleFrosted?.invoke() },
                                accent = accent,
                            )
                        }
                    }

                    if (frostedOn) {
                        Text(
                            // The midpoint is named for the same reason the grain's is: it is
                            // the weight the design was drawn at, not the middle of an
                            // arbitrary range.
                            text = "${uiState.frostedGlassStrength}% · 50 is the " +
                                "intended weight",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = SoundvibeColors.TextMuted,
                            modifier = Modifier.padding(top = 14.dp),
                        )
                        PercentSlider(
                            value = uiState.frostedGlassStrength,
                            accent = accent,
                            onValueChange = viewModel::onFrostedGlassStrengthChanged,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }

                SectionLabel("Texture", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                SegmentedControl(
                    options = FilmGrainScope.entries,
                    selected = uiState.filmGrain,
                    label = FilmGrainScope::label,
                    onSelect = viewModel::onFilmGrainSelected,
                    fill = true,
                    accent = accent,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = when (uiState.filmGrain) {
                        FilmGrainScope.OFF -> "No texture anywhere."
                        // Says what stays clean, not just what gets textured: what this option
                        // buys is crisp type, and that is the half worth naming.
                        FilmGrainScope.BACKDROP ->
                            "A photographic speckle on the app's background. Text, controls, " +
                                "artwork and sheets stay clean."
                        FilmGrainScope.EVERYWHERE ->
                            "A photographic speckle over everything, type and controls " +
                                "included."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )

                // Hidden with the texture, not greyed out: a strength control under "Off" is
                // a slider for a thing that is not there.
                if (uiState.filmGrain != FilmGrainScope.OFF) {
                    Text(
                        // The midpoint is named because it is not the middle of an arbitrary
                        // range — it is the weight the texture was drawn at, and the number to
                        // come back to after a wander in either direction.
                        text = "${uiState.filmGrainStrength}% · 50 is the intended weight",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = SoundvibeColors.TextMuted,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    PercentSlider(
                        value = uiState.filmGrainStrength,
                        accent = accent,
                        onValueChange = viewModel::onFilmGrainStrengthChanged,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }

                SectionLabel("Fallback", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                FlatCard {
                    SettingsRow(
                        title = "Clear custom accent",
                        subtitle = if (uiState.applied != null) {
                            "Back to ${uiState.preset.displayName}"
                        } else {
                            "No custom accent set"
                        },
                        showDivider = false,
                        onClick = if (uiState.canClear) viewModel::onClear else null,
                    ) {
                        PresetSwatch(preset = uiState.preset, isActive = uiState.applied == null)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PageMargin, end = PageMargin, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
        Text(
            text = "Advanced",
            style = MaterialTheme.typography.titleMedium,
            color = SettingsText,
        )
        Box(Modifier.size(24.dp))
    }
}

/**
 * The hex entry.
 *
 * [BasicTextField] rather than a Material `TextField`, which brings a filled container, a
 * floating label and its own 56dp height — none of which belong on a page built out of
 * hairline-bordered panels.
 *
 * The leading `#` is drawn by the field, not held in the text: it is punctuation the user
 * should not have to type, delete around, or have the cursor land inside.
 */
@Composable
private fun HexField(
    value: String,
    isValid: Boolean,
    accent: Color,
    onValueChange: (String) -> Unit,
    /**
     * What the trailing chip shows.
     *
     * Defaults to [accent] because on the accent's own field the two are the same thing — the
     * colour is applied as it is typed, so the app's accent *is* the entry. Any other field has
     * to say what it is editing, or the chip reports the accent while the user types a
     * background.
     */
    swatch: Color = accent,
) {
    val shape = RoundedCornerShape(14.dp)
    // The border is the validity indicator. An error message that appeared and vanished on
    // every keystroke through a six-character entry would be pure noise.
    val borderColor = if (isValid) accent else SoundvibeColors.Overlay.copy(alpha = 0.18f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.07f))
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "#",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = jetBrainsMonoFamily(),
                fontWeight = FontWeight.Medium,
            ),
            color = SoundvibeColors.TextMuted,
        )

        BasicTextField(
            // Stripped on the way in as well as drawn separately, so pasting `#7C5CFF` does
            // not produce `##7C5CFF`.
            value = value.removePrefix("#"),
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontFamily = jetBrainsMonoFamily(),
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp,
                color = SettingsText,
            ),
            cursorBrush = SolidColor(accent),
            keyboardOptions = KeyboardOptions(
                // Hex is conventionally written in caps and the normaliser stores it that
                // way; auto-capitalising means what is typed matches what is stored.
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp),
        )

        // The colour itself, as the field's trailing element. Shown only when the entry
        // parses, so the chip is never a stale colour from three keystrokes ago.
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isValid) swatch else Color.Transparent)
                .border(
                    1.dp,
                    SoundvibeColors.Overlay.copy(alpha = if (isValid) 0.18f else 0.10f),
                    RoundedCornerShape(8.dp),
                ),
        )
    }
}

/**
 * The chosen colour as it lands on each page.
 *
 * The two are usually the same value and occasionally are not, which is the entire reason
 * this exists: on a white page roughly half of sRGB is illegible, so a light entry is
 * darkened along its own hue until it clears the readability bar. Showing the resolved pair
 * turns that from a surprise into a stated behaviour.
 */
@Composable
private fun ResolvedPreview(hex: String) {
    val spec = customAccentSpec(hex)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PreviewTile(
            label = "On dark",
            page = DarkPage,
            accent = spec.dark,
            note = "Exactly as typed",
            modifier = Modifier.weight(1f),
        )
        PreviewTile(
            label = "On light",
            page = LightPage,
            accent = spec.light,
            // The guard leaves the colour untouched when it already passes, so the two being
            // equal is exactly the "no correction was needed" case.
            note = if (spec.light == spec.dark) "Legible as-is" else "Darkened to stay legible",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PreviewTile(
    label: String,
    page: Color,
    accent: Color,
    note: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.5f)
                .clip(shape)
                .background(page)
                .border(1.dp, SoundvibeColors.Hairline, shape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Set as a wide-tracked mono label because that is the app's heaviest use of
                // the accent — if it reads here, it reads everywhere it matters.
                Text(
                    text = "NOW SPINNING",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                    ),
                    color = accent,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent),
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = SettingsText,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = SoundvibeColors.TextMuted,
        )
        Text(
            text = "${contrastRatio(page, accent).oneDecimal()}:1",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = jetBrainsMonoFamily(),
                fontSize = 11.sp,
                letterSpacing = 0.sp,
            ),
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Start,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/**
 * Choose, preview and dim a background photograph.
 *
 * The preview is the real thing at a smaller size — the same image under the same scrim over
 * the same page colour — rather than a thumbnail, because the scrim slider is meaningless
 * without seeing what it does. The app behind this screen updates live too; the tile is for
 * when a card happens to be covering the interesting part.
 */
@Composable
private fun BackgroundImageCard(
    path: String?,
    scrim: Int,
    /** The background colour in force, or null for the theme's own page. */
    appliedColor: String?,
    colorDraft: String,
    /** The entry in canonical form, or null while it is not yet a colour. */
    colorNormalized: String?,
    isPicking: Boolean,
    accent: Color,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    onScrimChanged: (Int) -> Unit,
    onColorDraftChanged: (String) -> Unit,
    onClearColor: () -> Unit,
) {
    RaisedCard {
        Column {
            if (path != null) {
                val shape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(shape)
                        .border(1.dp, SoundvibeColors.Hairline, shape),
                ) {
                    BackgroundImage(path = path, scrimPercent = scrim)
                }

                Text(
                    text = "Dim",
                    style = MaterialTheme.typography.titleSmall,
                    color = SettingsText,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    // Naming both ends, because the control is the whole range between the
                    // two things a background can be rather than a strength knob.
                    text = "$scrim% · 0 is the photo untouched, 100 is the plain page",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
                PercentSlider(
                    value = scrim,
                    accent = accent,
                    onValueChange = onScrimChanged,
                    modifier = Modifier.padding(top = 10.dp),
                )

            } else {
                Text(
                    text = "No background image",
                    style = MaterialTheme.typography.titleSmall,
                    color = SettingsText,
                )
                Text(
                    text = "The ambient glow is switched off while an image is set — the two " +
                        "cannot share a page.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Outside the branch, because it applies either way — with a photo it is what the
            // dim fades toward, without one it is the page. Two fields for those would be two
            // ways of answering one question.
            Text(
                text = "Background colour",
                style = MaterialTheme.typography.titleSmall,
                color = SettingsText,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                text = when {
                    appliedColor == null && path != null ->
                        "Empty dims toward the page itself, which follows the theme."
                    appliedColor == null ->
                        "Empty leaves the page the theme's own, under the glow."
                    path != null -> "The dim fades toward #$appliedColor."
                    else -> "The page is #$appliedColor, with the glow over it."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SoundvibeColors.TextMuted,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            HexField(
                value = colorDraft,
                isValid = colorNormalized != null,
                accent = accent,
                onValueChange = onColorDraftChanged,
                // The entry itself, not the accent. Taken from the draft rather than from the
                // stored setting so the chip lands on the keystroke that completes the colour
                // rather than a frame behind it.
                swatch = colorNormalized?.let(::colorFromHex) ?: accent,
            )

            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardButton(
                    label = if (path == null) "Choose image" else "Replace",
                    color = accent,
                    enabled = !isPicking,
                    onClick = onPick,
                )
                if (path != null) {
                    CardButton(
                        label = "Remove",
                        color = SoundvibeColors.TextSecondary,
                        enabled = true,
                        onClick = onRemove,
                    )
                }
                // Emptying the field cannot do this on its own: a blank entry is not a colour,
                // so it never reaches the setting and the last good one would stay applied.
                if (appliedColor != null) {
                    CardButton(
                        label = "Reset colour",
                        color = SoundvibeColors.TextSecondary,
                        enabled = true,
                        onClick = onClearColor,
                    )
                }
            }
        }
    }
}

/**
 * A plain 0..100 track, shared by the two percentages on this page — how far a background
 * photograph is dimmed, and how strong the film grain is.
 *
 * Hand-drawn rather than Material's `Slider`, for the same reason the switch and stepper in
 * Settings are: its thumb carries an elevation shadow and a ripple halo that nothing else on
 * these pages has.
 *
 * Dragging is read as an absolute position rather than a delta — the thumb jumps to wherever
 * the finger is, which is what a track this short wants.
 */
@Composable
private fun PercentSlider(
    value: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = value / 100f
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onValueChange((offset.x / size.width * 100f).roundToInt())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    onValueChange((change.position.x / size.width * 100f).roundToInt())
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = maxWidth

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(SoundvibeColors.Overlay.copy(alpha = 0.12f)),
        )
        Box(
            modifier = Modifier
                .width(trackWidth * fraction)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent),
        )
        Box(
            modifier = Modifier
                // Inset by the thumb's own width so it stays inside the track at both ends
                // instead of hanging half off the edge.
                .offset(x = (trackWidth - 18.dp) * fraction)
                .size(18.dp)
                .clip(CircleShape)
                .background(SoundvibeColors.TextPrimary),
        )
    }
}

@Composable
private fun CardButton(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
        color = if (enabled) color else SoundvibeColors.TextMuted,
        modifier = Modifier
            .clip(shape)
            .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.18f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun PresetSwatch(preset: AccentChoice, isActive: Boolean) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(accentSpec(preset).dark)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) {
                    SoundvibeColors.TextPrimary
                } else {
                    SoundvibeColors.Overlay.copy(alpha = 0.18f)
                },
                shape = RoundedCornerShape(8.dp),
            ),
    )
}

/** Kotlin/Native has no `String.format`; one decimal is assembled by hand, as elsewhere. */
private fun Float.oneDecimal(): String {
    val scaled = (this * 10).toLong()
    return "${scaled / 10}.${scaled % 10}"
}
