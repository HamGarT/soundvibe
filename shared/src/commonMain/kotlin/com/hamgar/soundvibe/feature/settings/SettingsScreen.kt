package com.hamgar.soundvibe.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.ChevronRight
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.component.LocalFilmGrain
import com.hamgar.soundvibe.core.designsystem.component.filmGrainBehind
import com.hamgar.soundvibe.core.designsystem.theme.AmbientGlow
import androidx.compose.ui.graphics.lerp
import com.hamgar.soundvibe.core.designsystem.theme.displayFamily
import com.hamgar.soundvibe.domain.model.AccentChoice
import com.hamgar.soundvibe.domain.model.DisplayFont
import com.hamgar.soundvibe.domain.model.GlowLevel
import com.hamgar.soundvibe.domain.model.GlowStyle
import com.hamgar.soundvibe.domain.model.InsightLanguage
import com.hamgar.soundvibe.domain.model.LyricsProviderOrder
import com.hamgar.soundvibe.domain.model.SleepTimer
import com.hamgar.soundvibe.domain.model.ThemeMode
import com.hamgar.soundvibe.feature.settings.component.FlatCard
import com.hamgar.soundvibe.feature.settings.component.PlayTimeCard
import com.hamgar.soundvibe.feature.settings.component.RaisedCard
import com.hamgar.soundvibe.feature.settings.component.SegmentedControl
import com.hamgar.soundvibe.feature.settings.component.SettingsMuted
import com.hamgar.soundvibe.feature.settings.component.SettingsRow
import com.hamgar.soundvibe.feature.settings.component.SettingsSwitch
import com.hamgar.soundvibe.feature.settings.component.SettingsText
import com.hamgar.soundvibe.feature.settings.component.SettingsValue
import com.hamgar.soundvibe.feature.settings.component.Stepper
import com.hamgar.soundvibe.feature.settings.component.SwatchRow
import com.hamgar.soundvibe.core.designsystem.theme.accentColor
import org.koin.compose.viewmodel.koinViewModel

private val PageMargin = 22.dp

private const val AppVersion = "SOUNDVIBE · 3.0.1"

/**
 * Settings.
 *
 * Paints its own background rather than inheriting the app-root glow: the design gives this
 * screen a lighter base than [com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors.Ink]
 * and its own wash over the top 40%. It is therefore listed in `routesWithOwnHeader` in
 * `App.kt` and gets no `TopAppBar`.
 *
 * The accent chosen here tints everything *on this screen* immediately. It does not repaint
 * the rest of the app: `SoundvibeColors` is a plain object that every component reads
 * directly, so a live accent needs it converted to a `CompositionLocal` first. Theme mode is
 * stored and shown selected for the same reason, and because `SoundvibeTheme` currently
 * defines no light scheme.
 */
@Composable
fun SettingsScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /**
     * Applied to the content, not to this screen's background.
     *
     * The background and its wash have to reach the physical edges of the display — inset
     * them instead and the status-bar strip shows the app-root glow through a visible seam
     * where this page's own gradient stops.
     */
    contentPadding: PaddingValues = PaddingValues(),
    onOpenSongs: () -> Unit = {},
    onOpenAdvancedAppearance: () -> Unit = {},
    onOpenDailyInsight: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    // The scheme's accent, not the raw swatch. The swatch is the palette value tuned for a
    // dark page; drawn as text or a border on the light scheme it is a pastel with almost no
    // contrast. The swatch circles below still show the raw colours — that picker is the one
    // place the palette itself is the subject.
    val accent = SoundvibeColors.Accent

    // A background image is painted once at the app root; this screen's own opaque gradient
    // would sit on top of it and hide it completely, so with an image in place the page keeps
    // its default transparency and lets the root show through. Same rule as the glow.
    val hasBackgroundImage = settings.backgroundImagePath != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (hasBackgroundImage) {
                    Modifier
                } else {
                    Modifier
                        .background(
                            // `linear-gradient(180deg,#121216,#0d0d11 60%,#08080b)` — the page
                            // lifts slightly at the top and settles to the app background at
                            // the bottom.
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
        // This screen paints its own background, which hides the app-root wash, so the same one
        // is laid back over it as its own layer. The shared [AmbientGlow] rather than an
        // approximation here is what keeps Settings from drifting away from every other screen —
        // and means turning the glow off actually turns it off here too.
        if (!hasBackgroundImage) {
            AmbientGlow(settings.glow, style = settings.glowStyle)
        }

        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            SettingsHeader(onBack = onBack)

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
                SectionLabel("Appearance", modifier = Modifier.padding(bottom = 12.dp))

                SegmentedControl(
                    options = ThemeMode.entries,
                    selected = settings.themeMode,
                    label = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                    onSelect = viewModel::onThemeModeSelected,
                    fill = true,
                    accent = accent,
                    modifier = Modifier.fillMaxWidth(),
                )

                AppearanceCard(
                    accentChoice = settings.accent,
                    customAccentHex = settings.customAccentHex,
                    accent = accent,
                    displayFont = settings.displayFont,
                    glow = settings.glow,
                    glowStyle = settings.glowStyle,
                    hasBackgroundImage = hasBackgroundImage,
                    onAccentSelected = viewModel::onAccentSelected,
                    onDisplayFontSelected = viewModel::onDisplayFontSelected,
                    onGlowSelected = viewModel::onGlowSelected,
                    onGlowStyleSelected = viewModel::onGlowStyleSelected,
                    onOpenAdvancedAppearance = onOpenAdvancedAppearance,
                    modifier = Modifier.padding(top = 16.dp),
                )

                SectionLabel("Playback", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                FlatCard {
                    SettingsRow(
                        title = "Crossfade",
                        subtitle = "Blend the tail into the next track",
                    ) {
                        Stepper(
                            value = "${settings.crossfadeSeconds}s",
                            onDecrement = { viewModel.onCrossfadeStepped(-1) },
                            onIncrement = { viewModel.onCrossfadeStepped(1) },
                            accent = accent,
                        )
                    }
                    SettingsRow(
                        title = "Gapless playback",
                        subtitle = "No silence between tracks",
                    ) {
                        SettingsSwitch(
                            checked = settings.gaplessPlayback,
                            onToggle = viewModel::onGaplessToggled,
                            accent = accent,
                        )
                    }
                    SettingsRow(
                        title = "Turntable artwork",
                        subtitle = "Show the record deck instead of the cover",
                    ) {
                        SettingsSwitch(
                            checked = settings.turntablePlayer,
                            onToggle = viewModel::onTurntablePlayerToggled,
                            accent = accent,
                        )
                    }
                    SettingsRow(
                        title = "Spin the record",
                        subtitle = "Animate the platter while playing",
                    ) {
                        SettingsSwitch(
                            checked = settings.spinRecord,
                            onToggle = viewModel::onSpinRecordToggled,
                            accent = accent,
                        )
                    }
                    SettingsRow(
                        title = "Utility row",
                        subtitle = "Key, EQ, download and more on the player",
                        showDivider = false,
                    ) {
                        SettingsSwitch(
                            checked = settings.showUtilityRow,
                            onToggle = viewModel::onUtilityRowToggled,
                            accent = accent,
                        )
                    }
                }

                SectionLabel("AI (Gemini)", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                FlatCard {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "Gemini API key",
                            style = MaterialTheme.typography.titleSmall,
                            color = SettingsText,
                        )
                        Text(
                            text = "Optional. Add a key to enable AI features like daily listening insights. Your key is stored locally on this device.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = SettingsMuted,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                        )
                        OutlinedTextField(
                            value = settings.geminiApiKey.orEmpty(),
                            onValueChange = viewModel::onGeminiApiKeyChanged,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("Paste your Gemini API key") },
                        )
                        Text(
                            text = "Insight language",
                            style = MaterialTheme.typography.titleSmall,
                            color = SettingsText,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                        )
                        SegmentedControl(
                            options = InsightLanguage.entries,
                            selected = settings.insightLanguage,
                            label = { it.label },
                            onSelect = viewModel::onInsightLanguageSelected,
                            fill = true,
                            accent = accent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!settings.geminiApiKey.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenDailyInsight)
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Today's listening insight",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SettingsText,
                                    )
                                    Text(
                                        text = "A short AI note about what you listened to today",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = SettingsMuted,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                Text(
                                    text = "›",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accent,
                                )
                            }
                        }
                    }
                }

                SectionLabel("Lyrics", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                // The order is the whole choice: whichever leads still has the other as its
                // fallback, so no option can leave a song unasked-about.
                SegmentedControl(
                    options = LyricsProviderOrder.entries,
                    selected = settings.lyricsProviderOrder,
                    label = { it.label },
                    onSelect = viewModel::onLyricsProviderOrderSelected,
                    fill = true,
                    accent = accent,
                    modifier = Modifier.fillMaxWidth(),
                )

                FlatCard(modifier = Modifier.padding(top = 14.dp)) {
                    SettingsRow(
                        title = "Prefer timed lyrics",
                        subtitle = "Highlight lines as the song plays",
                    ) {
                        SettingsSwitch(
                            checked = settings.lyricsPreferSynced,
                            onToggle = viewModel::onLyricsPreferSyncedToggled,
                            accent = accent,
                        )
                    }
                    SettingsRow(
                        title = "Keep saved lyrics",
                        subtitle = "Fetching only fills in songs that have none",
                        showDivider = false,
                    ) {
                        SettingsSwitch(
                            checked = settings.lyricsDontOverwrite,
                            onToggle = viewModel::onLyricsDontOverwriteToggled,
                            accent = accent,
                        )
                    }
                }

                SectionLabel("Play time", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                PlayTimeCard(playTime = uiState.playTime, accent = accent)

                SleepTimerRow(
                    selected = settings.sleepTimer,
                    accent = accent,
                    onSelect = viewModel::onSleepTimerSelected,
                    modifier = Modifier.padding(top = 14.dp),
                )

                SectionLabel("Library", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                FlatCard {
                    SettingsRow(title = "Storage used") {
                        Text(
                            text = uiState.storageUsed,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                            color = SettingsValue,
                        )
                    }
                    SettingsRow(title = "Rescan device", onClick = viewModel::onRescanClick) {
                        Text(
                            text = uiState.scanLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }
                    // Named for what the user sees rather than for the rule behind it: they
                    // recognise "voice notes" as the things clogging the list, and would have
                    // to guess at anything phrased in terms of recordings or folders.
                    SettingsRow(
                        title = "Show voice notes",
                        subtitle = "WhatsApp voice messages and recordings. Music people send you stays either way.",
                    ) {
                        SettingsSwitch(
                            checked = settings.includeVoiceNotes,
                            onToggle = viewModel::onIncludeVoiceNotesToggled,
                            accent = accent,
                        )
                    }
                    SettingsRow(
                        title = "Local files",
                        showDivider = false,
                        onClick = onOpenSongs,
                    ) {
                        ChevronRight(size = 20.dp, color = SettingsMuted)
                    }
                }

                // Only once there is an account. SoundVibe plays local files without one, so
                // an "Account" heading over a permanent "Sign in" row would advertise a
                // requirement that does not exist.
                uiState.account?.let { account ->
                    SectionLabel("Account", modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))

                    FlatCard {
                        // The handle is here because it is the thing friends need in order to
                        // add you — "tell me your @" only works if you can find your own.
                        SettingsRow(title = "Handle") {
                            Text(
                                text = account.handle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                                color = SettingsValue,
                            )
                        }
                        SettingsRow(
                            title = "Sign out",
                            showDivider = false,
                            onClick = viewModel::onSignOutClick,
                        ) {
                            Text(
                                text = "SIGN OUT",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                        }
                    }
                }

                Text(
                    text = AppVersion,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                    color = Color(0xFF54545E),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 26.dp),
                )
            }
        }
    }
}

/**
 * Back chevron, centred title, and a spacer balancing the chevron.
 *
 * Not [com.hamgar.soundvibe.core.designsystem.component.ScreenHeader] only because that one
 * centres its title against the screen using a [Box]; here the three-part row is simple
 * enough that the spacer does the same job without the extra layer.
 */
@Composable
private fun SettingsHeader(onBack: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PageMargin, end = PageMargin, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // No chevron on a tab; the spacer keeps the title centred where it balanced it.
        if (onBack != null) {
            ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
        } else {
            Box(modifier = Modifier.size(24.dp))
        }
        Text(
            text = "Settings",
            style = MaterialTheme.typography.titleMedium,
            color = SettingsText,
        )
        Box(Modifier.size(24.dp))
    }
}

@Composable
private fun AppearanceCard(
    accentChoice: AccentChoice,
    customAccentHex: String?,
    accent: Color,
    displayFont: DisplayFont,
    glow: GlowLevel,
    glowStyle: GlowStyle,
    /** The glow is not painted while one is set, so its controls are shown inert. */
    hasBackgroundImage: Boolean,
    onAccentSelected: (AccentChoice) -> Unit,
    onDisplayFontSelected: (DisplayFont) -> Unit,
    onGlowSelected: (GlowLevel) -> Unit,
    onGlowStyleSelected: (GlowStyle) -> Unit,
    onOpenAdvancedAppearance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RaisedCard(modifier = modifier) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Accent colour",
                    style = MaterialTheme.typography.titleSmall,
                    color = SettingsText,
                )
                Text(
                    // Uppercased here rather than in the enum so the stored/display value
                    // stays ordinary text — the caps are this label's mono styling.
                    text = accentChoice.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                    color = accent,
                )
            }

            SwatchRow(
                colors = AccentChoice.entries.map { accentColor(it) },
                selectedIndex = AccentChoice.entries.indexOf(accentChoice),
                onSelect = { onAccentSelected(AccentChoice.entries[it]) },
                modifier = Modifier.padding(top = 16.dp),
            )

            TypefacePicker(
                selected = displayFont,
                accent = accent,
                onSelect = onDisplayFontSelected,
                modifier = Modifier.padding(top = 22.dp),
            )

            // A background image replaces the wash entirely — see `App`. The controls stay
            // visible rather than disappearing, because a preference that vanishes reads as a
            // bug; they are dimmed and inert, with the reason stated where the style
            // description normally goes.
            val glowSuppressed = hasBackgroundImage
            val glowLabelColor = if (glowSuppressed) SettingsMuted else SettingsText

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ambient glow",
                    style = MaterialTheme.typography.titleSmall,
                    color = glowLabelColor,
                )
                SegmentedControl(
                    options = GlowLevel.entries,
                    selected = glow,
                    label = { it.name },
                    onSelect = { if (!glowSuppressed) onGlowSelected(it) },
                    accent = if (glowSuppressed) SettingsMuted else accent,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Glow colour",
                        style = MaterialTheme.typography.titleSmall,
                        color = glowLabelColor,
                    )
                    Text(
                        text = if (glowSuppressed) {
                            "Off while a background image is set"
                        } else {
                            when (glowStyle) {
                                GlowStyle.SOLID -> "Stays on the accent"
                                GlowStyle.AURORA -> "Fans through nearby colours"
                                GlowStyle.DRIFT -> "Cycles slowly, like stage lights"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = SettingsMuted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                SegmentedControl(
                    options = GlowStyle.entries,
                    selected = glowStyle,
                    label = { it.name },
                    onSelect = { if (!glowSuppressed) onGlowStyleSelected(it) },
                    accent = if (glowSuppressed) SettingsMuted else accent,
                )
            }

            AdvancedRow(
                customAccentHex = customAccentHex,
                accent = accent,
                onClick = onOpenAdvancedAppearance,
                modifier = Modifier.padding(top = 22.dp),
            )
        }
    }
}

/**
 * The way through to [com.hamgar.soundvibe.feature.settings.advanced.AdvancedAppearanceScreen].
 *
 * At the foot of the appearance card rather than in its own section: it is the same subject as
 * the swatch picker directly above, only expressed as a hex code, and a separate section would
 * imply it configures something else.
 */
@Composable
private fun AdvancedRow(
    customAccentHex: String?,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Advanced",
                style = MaterialTheme.typography.titleSmall,
                color = SettingsText,
            )
            Text(
                // Naming the colour in force, so the row reports state rather than just
                // being a door — the swatches above show nothing selected while a custom
                // accent is set, and this is what explains why.
                text = customAccentHex?.let { "Custom accent · #$it" }
                    ?: "Set an accent by hex code",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SettingsMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleMedium,
            color = accent,
        )
    }
}

/**
 * The display-face picker.
 *
 * Full width with the options on their own line, unlike the two inline pickers above: the
 * names are words rather than the three- to six-letter states those use, and squeezed beside a
 * title they would either wrap or force the title to.
 *
 * Each option is **set in the face it selects**, so the control is its own specimen sheet.
 * Picking a typeface from identically-set labels would be picking blind.
 *
 * Only the display face is offered. The mono face carries every uppercase panel label in the
 * app and is deliberately fixed — see [DisplayFont].
 */
@Composable
private fun TypefacePicker(
    selected: DisplayFont,
    accent: Color,
    onSelect: (DisplayFont) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Resolved for every option, not just the selected one, because each label is drawn in its
    // own face. Loading a family per option costs one resource read each and they are cached.
    val families = DisplayFont.entries.associateWith { displayFamily(it) }

    // Read here rather than inside the labelStyle lambda below: that lambda is plain Kotlin,
    // called from SegmentedControl's own composition, and MaterialTheme is a composable getter.
    val optionStyle = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "Typeface",
                style = MaterialTheme.typography.titleSmall,
                color = SettingsText,
            )
            Text(
                text = selected.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                color = accent,
            )
        }

        SegmentedControl(
            options = DisplayFont.entries,
            selected = selected,
            label = { it.shortLabel },
            onSelect = onSelect,
            fill = true,
            accent = accent,
            labelStyle = { font -> optionStyle.copy(fontFamily = families.getValue(font)) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun SleepTimerRow(
    selected: SleepTimer,
    accent: Color,
    onSelect: (SleepTimer) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlatCard(modifier = modifier) {
        SettingsRow(
            title = "Sleep timer",
            subtitle = "Fade out and stop",
            showDivider = false,
        ) {
            SegmentedControl(
                options = SleepTimer.entries,
                selected = selected,
                label = { it.label },
                onSelect = onSelect,
                accent = accent,
            )
        }
    }
}
