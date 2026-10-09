package com.hamgar.soundvibe.feature.playlists.detail.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.Edit
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ScrimBackdrop
import com.hamgar.soundvibe.core.designsystem.component.PencilGlyph
import com.hamgar.soundvibe.core.designsystem.component.TrashGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.feature.nowplaying.component.DangerRed
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/**
 * The crate's `⋯` menu: rename and delete.
 *
 * Both rows open a dialog rather than acting here. Delete used to be armed by a first tap and
 * committed by a second — cheap, and it works, but it puts the confirmation in the same place
 * as the trigger, so the only thing distinguishing "about to delete" from "delete" is a label
 * that changed under the user's finger. A crate is not recoverable, and the question deserves
 * its own surface.
 *
 * The sheet stays as the menu, because a menu is a list you scan; the dialogs are what ask.
 */
@Composable
fun CrateMenuSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            ScrimBackdrop(onDismiss = onDismiss, alpha = 0.6f)
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                    .background(SoundvibeColors.Surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 26.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 16.dp)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
                )

                MenuRow(
                    label = "Rename playlist",
                    color = SoundvibeColors.TextPrimary,
                    onClick = onRenameClick,
                ) {
                    Icon( Icons.Filled.Edit, contentDescription = null, tint = SoundvibeColors.TextSecondary, modifier = Modifier.size(21.dp))
                }
                MenuRow(
                    label = "Delete playlist",
                    color = DangerRed,
                    onClick = onDeleteClick,
                ) {
                    TrashGlyph(size = 21.dp, color = DangerRed)
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    label: String,
    color: Color,
    onClick: () -> Unit,
    glyph: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = color,
        )
    }
}
