package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

private val DialogCorner = 20.dp
private val DialogMaxWidth = 340.dp

/** Matches the sheets, so a dialog and a sheet opening in the same session feel like one app. */
private const val DialogTransitionMillis = 180

/** The card enters from 96% rather than from nothing: a dialog that scales up from zero reads
 *  as a zoom, while a few percent reads as it arriving. */
private const val DialogEnterScale = 0.96f

/**
 * A centred modal.
 *
 * The app's other surfaces are all bottom sheets, which are the right shape for a menu — a
 * list you scan, dismissed by pushing it back down. A dialog is the opposite: it interrupts to
 * ask one question, and the two answers are the whole content. Putting that in the middle of
 * the screen is what makes it read as a question rather than as another drawer.
 *
 * Hand-built rather than Material's `AlertDialog`, for the same reason the switch and stepper
 * in Settings are hand-built: that one brings its own container colour, corner scheme and
 * typography, and overriding all three is more work than drawing a rounded box.
 *
 * Dismissal is by the scrim or by [onDismiss] only. There is no back-press handling here —
 * `App` owns a hand-rolled back stack and has nothing to hand a dialog.
 */
@Composable
fun SoundvibeDialog(
    visible: Boolean,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** Red for anything that destroys something; the accent otherwise. */
    confirmColor: Color? = null,
    confirmEnabled: Boolean = true,
    dismissLabel: String = "Cancel",
    /** Sits between the title and the buttons. A line of explanation, a field, a choice. */
    content: @Composable (() -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(DialogTransitionMillis)),
            exit = fadeOut(tween(DialogTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onDismiss),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(DialogTransitionMillis)) +
                scaleIn(tween(DialogTransitionMillis, easing = FastOutSlowInEasing), DialogEnterScale),
            exit = fadeOut(tween(DialogTransitionMillis)) +
                scaleOut(tween(DialogTransitionMillis, easing = FastOutSlowInEasing), DialogEnterScale),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 28.dp)
                    .widthIn(max = DialogMaxWidth)
                    .clip(RoundedCornerShape(DialogCorner))
                    .background(SoundvibeColors.SurfaceElevated)
                    .border(
                        1.dp,
                        SoundvibeColors.Overlay.copy(alpha = 0.10f),
                        RoundedCornerShape(DialogCorner),
                    )
                    // Swallows taps on the card so they do not reach the scrim underneath and
                    // dismiss the very dialog being used.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(22.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
                    color = SoundvibeColors.TextPrimary,
                )

                if (content != null) {
                    Box(modifier = Modifier.padding(top = 18.dp)) { content() }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                ) {
                    DialogAction(
                        label = dismissLabel,
                        color = SoundvibeColors.TextSecondary,
                        enabled = true,
                        onClick = onDismiss,
                    )
                    DialogAction(
                        label = confirmLabel,
                        color = confirmColor ?: SoundvibeColors.Accent,
                        enabled = confirmEnabled,
                        onClick = onConfirm,
                    )
                }
            }
        }
    }
}

/**
 * A text button, not a filled one.
 *
 * Both actions carry the same weight of container so neither is pre-selected by its shape —
 * the colour alone says which one is the answer. A filled confirm turns "are you sure?" into a
 * button that wants pressing.
 */
@Composable
private fun DialogAction(
    label: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
        color = if (enabled) color else color.copy(alpha = 0.35f),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/**
 * The single-line field a naming dialog is built around.
 *
 * Takes focus as it appears, so the keyboard is already up: a dialog whose only purpose is to
 * receive a name should not need a tap to start receiving it.
 */
@Composable
fun DialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.06f))
            .border(1.dp, SoundvibeColors.Overlay.copy(alpha = 0.14f), shape)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = SoundvibeColors.TextMuted,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = SoundvibeColors.TextPrimary),
            cursorBrush = SolidColor(SoundvibeColors.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
    }
}
