package com.hamgar.soundvibe.feature.settings.advanced

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.core.background.BackgroundImagePicker
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.AccentHex
import com.hamgar.soundvibe.domain.model.AppSettings
import com.hamgar.soundvibe.core.designsystem.component.isBackdropBlurSupported
import com.hamgar.soundvibe.domain.model.FilmGrainScope
import com.hamgar.soundvibe.domain.usecase.settings.ObserveSettingsUseCase
import com.hamgar.soundvibe.domain.usecase.settings.UpdateSettingsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The longest thing worth keeping in the field: `#RRGGBB`.
 *
 * Enforced on input rather than on submit so the field cannot be filled with text that could
 * never be a colour. Seven, not six, because the `#` is accepted.
 */
private const val MaxDraftLength = 7

data class AdvancedAppearanceUiState(
    /** Exactly what is in the text field, including a partial or invalid entry. */
    val draft: String = "",
    /** [draft] in canonical form, or null while it is not yet a colour. */
    val normalized: String? = null,
    /** The custom accent actually in force, which lags [draft] while it is being typed. */
    val applied: String? = null,
    /** The swatch the app falls back to once the custom colour is cleared. */
    val preset: AccentChoice = AccentChoice.VIOLET,
    val backgroundImagePath: String? = null,
    val backgroundScrim: Int = 0,
    /** The background colour's hex field, with the same three states as [draft] above it. */
    val colorDraft: String = "",
    val colorNormalized: String? = null,
    val colorApplied: String? = null,
    /** True while the system photo picker is open, so the row cannot be tapped twice. */
    val isPickingImage: Boolean = false,
    /** Where the film grain is laid — see [FilmGrainScope]. */
    val filmGrain: FilmGrainScope = FilmGrainScope.EVERYWHERE,
    /** How strong it is, as a percentage where 50 is the design's own weight. */
    val filmGrainStrength: Int = 50,
    /** Whether a background photograph is blurred — see `Modifier.frostedGlass`. */
    val frostedGlass: Boolean = true,
    /** How far out of focus it goes; 50 is the design's own weight. */
    val frostedGlassStrength: Int = 50,
    /**
     * Whether this device can honour [frostedGlass] at all.
     *
     * In the state rather than read from the screen so the row can say why it is doing
     * nothing. A switch that is on and visibly changes nothing is worse than no switch.
     */
    val frostedGlassSupported: Boolean = true,
) {
    /** True once there is something to clear — the field, the stored colour, or both. */
    val canClear: Boolean get() = applied != null || draft.isNotEmpty()
}

/**
 * The Advanced appearance screen.
 *
 * The draft is held here rather than in the composable so it survives the screen being
 * recreated, and separately from the stored setting because the two genuinely diverge: a
 * half-typed `#7C5` is a legitimate field state but not a legitimate accent, and the app must
 * go on painting the last good colour until the entry becomes one.
 */
class AdvancedAppearanceViewModel(
    observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val backgroundImagePicker: BackgroundImagePicker,
) : ViewModel() {

    /**
     * Null until the field is first touched, which is what lets the stored value seed it.
     * An empty string is a distinct state — the user having cleared the field by hand — and
     * must not be overwritten by the stored colour on the next emission.
     */
    private val draft = MutableStateFlow<String?>(null)

    /** The background colour's field, held separately for exactly the same reasons as [draft]. */
    private val colorDraft = MutableStateFlow<String?>(null)

    private val picking = MutableStateFlow(false)

    val uiState: StateFlow<AdvancedAppearanceUiState> = combine(
        observeSettings(),
        draft,
        colorDraft,
        picking,
    ) { settings, typed, colorTyped, isPicking ->
        val text = typed ?: settings.customAccentHex.orEmpty()
        val colorText = colorTyped ?: settings.backgroundColorHex.orEmpty()
        AdvancedAppearanceUiState(
            draft = text,
            normalized = AccentHex.normalize(text),
            applied = settings.customAccentHex,
            preset = settings.accent,
            backgroundImagePath = settings.backgroundImagePath,
            backgroundScrim = settings.backgroundScrim,
            colorDraft = colorText,
            colorNormalized = AccentHex.normalize(colorText),
            colorApplied = settings.backgroundColorHex,
            isPickingImage = isPicking,
            filmGrain = settings.filmGrain,
            filmGrainStrength = settings.filmGrainStrength,
            frostedGlass = settings.frostedGlass,
            frostedGlassStrength = settings.frostedGlassStrength,
            frostedGlassSupported = isBackdropBlurSupported,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdvancedAppearanceUiState())

    /**
     * Applies as you type, the moment the entry becomes a colour.
     *
     * The alternative — an Apply button — would mean choosing a colour without being able to
     * see it on anything but a swatch, when the whole question is how it looks on the app.
     * Every keystroke that fails to parse simply leaves the last good colour in place.
     */
    fun onDraftChanged(value: String) {
        val trimmed = value.take(MaxDraftLength)
        draft.value = trimmed
        AccentHex.normalize(trimmed)?.let { hex ->
            updateSettings { it.copy(customAccentHex = hex) }
        }
    }

    /** Back to the preset swatch, and empties the field so it reads as unset rather than as
     *  a colour that happens not to be applied. */
    fun onClear() {
        draft.value = ""
        updateSettings { it.copy(customAccentHex = null) }
    }

    /** Sets where the grain is laid — see `Modifier.filmGrain`. */
    fun onFilmGrainSelected(scope: FilmGrainScope) {
        updateSettings { it.copy(filmGrain = scope) }
    }

    /** Sets how strong it is. 50 is the weight the texture was drawn at. */
    fun onFilmGrainStrengthChanged(percent: Int) {
        updateSettings { it.copy(filmGrainStrength = percent.coerceIn(0, 100)) }
    }

    /**
     * Blurs the background photograph, or stops — see `Modifier.frostedGlass`.
     *
     * Stored even on a device that cannot blur. The preference says how the app should look,
     * and a phone that is replaced should not take the answer with it.
     */
    fun onFrostedGlassToggled() {
        updateSettings { it.copy(frostedGlass = !it.frostedGlass) }
    }

    /** Sets how far out of focus the photograph goes. 50 is the design's own weight. */
    fun onFrostedGlassStrengthChanged(percent: Int) {
        updateSettings { it.copy(frostedGlassStrength = percent.coerceIn(0, 100)) }
    }

    /* ── Background image ─────────────────────────────────────────────────── */

    /**
     * Opens the system picker and adopts whatever comes back.
     *
     * The previous image is deleted only *after* a new one is stored, and only if the pick
     * succeeded — cancelling the picker must leave the current background exactly as it was,
     * and deleting up front would have thrown it away before knowing that.
     */
    fun onPickImage() {
        if (picking.value) return
        viewModelScope.launch {
            picking.value = true
            try {
                val stored = backgroundImagePicker.pickAndStore() ?: return@launch
                var replaced: String? = null
                updateSettings { current ->
                    replaced = current.backgroundImagePath
                    current.copy(backgroundImagePath = stored)
                }
                replaced?.let(backgroundImagePicker::discard)
            } finally {
                picking.value = false
            }
        }
    }

    fun onRemoveImage() {
        var removed: String? = null
        updateSettings { current ->
            removed = current.backgroundImagePath
            current.copy(backgroundImagePath = null)
        }
        // The copy belongs to the app and nothing else references it, so clearing the
        // preference without deleting the file would leak a few megabytes per image chosen.
        removed?.let(backgroundImagePicker::discard)
    }

    /**
     * The page's colour, applied as you type like the accent above it.
     *
     * Only the colour. With an image set the strength stays on [onScrimChanged] — a hex with
     * alpha in it would be a second opacity control fighting the slider, which is why
     * [AccentHex] rejects one.
     */
    fun onColorDraftChanged(value: String) {
        val trimmed = value.take(MaxDraftLength)
        colorDraft.value = trimmed
        AccentHex.normalize(trimmed)?.let { hex ->
            updateSettings { it.copy(backgroundColorHex = hex) }
        }
    }

    /** Back to the theme's own page colour, which is what null means. */
    fun onClearColor() {
        colorDraft.value = ""
        updateSettings { it.copy(backgroundColorHex = null) }
    }

    fun onScrimChanged(percent: Int) = updateSettings {
        it.copy(
            backgroundScrim = percent
                .coerceIn(AppSettings.SCRIM_RANGE.first, AppSettings.SCRIM_RANGE.last),
        )
    }
}
