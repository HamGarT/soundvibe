package com.hamgar.soundvibe.feature.nowplaying.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ScrimBackdrop
import com.hamgar.soundvibe.core.designsystem.component.ImageGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/**
 * The tag editor behind "Edit info" in [MoreSheet].
 *
 * A sheet rather than a dialog, matching the sheet it is opened from and — more to the point —
 * because three fields plus a soft keyboard is more than a dialog can hold without the buttons
 * being pushed off screen.
 *
 * **The fields are local state seeded from [song], not hoisted to the view model.** Keystrokes
 * are the most frequent event in the app and the least interesting to anything outside this
 * composable; routing each one through a `StateFlow` would recompose the whole player for
 * every letter typed. The view model only hears about the finished values, on save.
 *
 * [errorMessage] comes from the save attempt, so this stays a dumb form: it knows how to
 * collect three strings and show a failure, and nothing about MediaStore or consent dialogs.
 */
@Composable
fun EditInfoSheet(
    visible: Boolean,
    song: Song?,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String) -> Unit,
    modifier: Modifier = Modifier,
    /** True once a picture has been chosen and is waiting for Save. */
    hasPickedCover: Boolean = false,
    onPickCover: () -> Unit = {},
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            ScrimBackdrop(onDismiss = onDismiss, alpha = 0.55f)
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            var title by remember(song?.id) { mutableStateOf(song?.title.orEmpty()) }
            var artist by remember(song?.id) { mutableStateOf(song?.artist.orEmpty()) }
            var album by remember(song?.id) { mutableStateOf(song?.album.orEmpty()) }

            // Reseed whenever the sheet opens, so reopening after a cancel shows the stored
            // tags again rather than the abandoned edit.
            LaunchedEffect(visible, song?.id) {
                if (visible && song != null) {
                    title = song.title
                    artist = song.artist
                    album = song.album
                }
            }

            val canSave = !isSaving &&
                title.isNotBlank() && artist.isNotBlank() && album.isNotBlank()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                    .background(SoundvibeColors.Surface)
                    // The keyboard inset, not the navigation bar: this sheet is all text
                    // fields, so it has to ride above the IME or the field being typed into
                    // ends up behind it.
                    .windowInsetsPadding(WindowInsets.ime)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 26.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 18.dp)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
                )

                Text(
                    text = "Edit info",
                    style = MaterialTheme.typography.titleLarge,
                    color = SoundvibeColors.TextPrimary,
                )

                EditField(
                    label = "Title",
                    value = title,
                    onValueChange = { title = it },
                    imeAction = ImeAction.Next,
                    modifier = Modifier.padding(top = 18.dp),
                )
                EditField(
                    label = "Artist",
                    value = artist,
                    onValueChange = { artist = it },
                    imeAction = ImeAction.Next,
                    modifier = Modifier.padding(top = 14.dp),
                )
                EditField(
                    label = "Album",
                    value = album,
                    onValueChange = { album = it },
                    imeAction = ImeAction.Done,
                    onImeAction = { if (canSave) onSave(title, artist, album) },
                    modifier = Modifier.padding(top = 14.dp),
                )

                // Under the three fields, above the error: the cover is part of the same
                // edit and is written by the same Save. Doing it from the overflow menu
                // instead meant a second rewrite of the file and a second permission prompt
                // for one track — and the picture belongs with the tags it goes in beside.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.05f))
                        .clickable(enabled = !isSaving, onClick = onPickCover)
                        .padding(horizontal = 13.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ImageGlyph(
                        size = 19.dp,
                        color = if (hasPickedCover) {
                            SoundvibeColors.Accent
                        } else {
                            SoundvibeColors.TextSecondary
                        },
                    )
                    Text(
                        text = if (hasPickedCover) "New cover chosen" else "Change cover",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        color = if (hasPickedCover) {
                            SoundvibeColors.Accent
                        } else {
                            SoundvibeColors.TextPrimary
                        },
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = DangerRed,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SheetButton(
                        text = "Cancel",
                        textColor = SoundvibeColors.TextSecondary,
                        background = SoundvibeColors.Overlay.copy(alpha = 0.07f),
                        enabled = !isSaving,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    SheetButton(
                        text = if (isSaving) "Saving…" else "Save",
                        textColor = SoundvibeColors.Ink,
                        background = SoundvibeColors.Accent.copy(alpha = if (canSave) 1f else 0.35f),
                        enabled = canSave,
                        onClick = { onSave(title, artist, album) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * One labelled field.
 *
 * [BasicTextField] with a hand-drawn box rather than Material's `TextField`, for the same
 * reason the switches and segmented controls are hand-drawn: Material's comes with a filled
 * container, an indicator line and a floating label, none of which this design has, and
 * removing them is more work than drawing a rounded box.
 */
@Composable
private fun EditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    onImeAction: () -> Unit = {},
) {
    val isEmpty = value.isBlank()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            // Turns red on empty rather than showing a separate error line per field: the
            // field is right there, and the Save button is already disabled saying the same.
            color = if (isEmpty) DangerRed else SoundvibeColors.TextMuted,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(SoundvibeColors.Overlay.copy(alpha = 0.05f))
                .border(
                    width = 1.dp,
                    color = if (isEmpty) DangerRed.copy(alpha = 0.5f) else SoundvibeColors.Overlay.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(11.dp),
                )
                .padding(horizontal = 13.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    color = SoundvibeColors.TextPrimary,
                ),
                cursorBrush = SolidColor(SoundvibeColors.Accent),
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(onDone = { onImeAction() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SheetButton(
    text: String,
    textColor: Color,
    background: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = textColor,
        )
    }
}
