package com.hamgar.soundvibe.feature.onlinesearch

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.AlbumGlyph
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.DownloadGlyph
import com.hamgar.soundvibe.core.designsystem.component.QueueGlyph
import com.hamgar.soundvibe.core.designsystem.component.ScrimBackdrop
import com.hamgar.soundvibe.core.designsystem.component.ShareGlyph
import com.hamgar.soundvibe.core.designsystem.component.SkipGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.feature.queue.SheetTransitionMillis

private val SheetCorner = 22.dp

/**
 * The ⋮ action sheet over an online search result — the same sheet as the player's `⋯`, for
 * the same reason the search screen mirrors the Songs screen: one sheet language, one sheet to
 * learn. It slides up off a [ScrimBackdrop], gated by [AnimatedVisibility] so that closed it
 * composes nothing at all, and the grab handle is only a signal that it is a sheet — dragging
 * is not wired, exactly as in the player's overflow sheet.
 *
 * The track's thumb, title and artist head it, then the actions. The first three are live app
 * features (add to a playlist, play next, add to queue); the rest are affordances the design
 * specifies for features without use cases in `domain/` yet, so they take callbacks that
 * default to doing nothing rather than pretending. "No album" is disabled — its own reduced
 * alpha, no click — when the track lists no album.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SongActionsSheet(
    song: Song?,
    onDismiss: () -> Unit,
    isLiked: Boolean = false,
    modifier: Modifier = Modifier,
    onAddToPlaylist: () -> Unit = {},
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onLike: () -> Unit = {},
    onDownload: () -> Unit = {},
    onOpenArtists: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onStartRadio: () -> Unit = {},
    onShare: () -> Unit = {},
) {
    val visible = song != null
    val currentSong by rememberUpdatedState(song)

    BackHandler(enabled = visible) { onDismiss() }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(SheetTransitionMillis)),
            exit = fadeOut(tween(SheetTransitionMillis)),
            modifier = Modifier.matchParentSize(),
        ) {
            ScrimBackdrop(onDismiss = onDismiss, alpha = 0.55f)
        }

        // Slides its own full height, so it starts entirely off-screen and arrives at rest.
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(SheetTransitionMillis, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dropShadow(
                        shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
                        shadow = Shadow(
                            radius = 40.dp,
                            color = Color.Black,
                            offset = DpOffset(0.dp, (-18).dp),
                            alpha = 0.9f,
                        ),
                    )
                    .clip(RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
                    .background(SoundvibeColors.Surface)
                    // After the fill, so the surface reaches the physical edge and only the
                    // content is held clear of the navigation bar.
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 26.dp),
            ) {
                // Grab handle. Purely a signal that the sheet is a sheet — dragging is not
                // wired, matching the player's overflow sheet.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 16.dp)
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SoundvibeColors.Overlay.copy(alpha = 0.18f)),
                )

                currentSong?.let { song -> SongHeader(song) }

                currentSong?.let { song ->
                    SheetRow(
                        icon = { Icon(if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = null, tint = SoundvibeColors.TextSecondary, modifier = Modifier.size(21.dp)) },
                        label = if (isLiked) "Unlike" else "Like",
                        onClick = { onLike() },
                    )
                    SheetRow(
                        icon = { DownloadGlyph(size = 21.dp) },
                        label = "Download",
                        onClick = { onDownload() },
                    )
                    SheetRow(
                        icon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = SoundvibeColors.TextSecondary, modifier = Modifier.size(21.dp)) },
                        label = "Add to a playlist",
                        onClick = onAddToPlaylist,
                    )
                    SheetRow(
                        icon = { SkipGlyph(forward = true, size = 21.dp) },
                        label = "Play next",
                        onClick = onPlayNext,
                    )
                    SheetRow(
                        icon = { QueueGlyph(size = 21.dp) },
                        label = "Add to queue",
                        onClick = onAddToQueue,
                    )
                    SheetRow(
                        icon = { Icon(Icons.Filled.People, contentDescription = null, tint = SoundvibeColors.TextSecondary, modifier = Modifier.size(21.dp)) },
                        label = "Artists",
                        onClick = { onOpenArtists() },
                    )
                    SheetRow(
                        icon = { AlbumGlyph(size = 21.dp) },
                        label = "No album",
                        // A track straight out of search never names its album, so this is
                        // usually disabled — the design still wants the row present, saying
                        // "there is nowhere to go from here".
                        enabled = song.album.isNotBlank(),
                        onClick = { onOpenAlbum() },
                    )
                    SheetRow(
                        icon = { Icon(Icons.Filled.Radio, contentDescription = null, tint = SoundvibeColors.TextSecondary, modifier = Modifier.size(21.dp)) },
                        label = "Start radio",
                        onClick = { onStartRadio() },
                    )
                    SheetRow(
                        icon = { ShareGlyph(size = 21.dp) },
                        label = "Share",
                        showDivider = false,
                        onClick = { onShare() },
                    )
                }
            }
        }
    }
}

/** The sheet's head: thumbnail, bold title, and the artist under it — the track's own lines. */
@Composable
private fun SongHeader(song: Song) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkImage(model = song.artwork, size = 44.dp, cornerRadius = 9.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Divider()
    }
}

/**
 * One action: icon, label, hairline divider. [enabled] dims the row (its own reduced alpha —
 * the design calls for the "no album" row grayed out, not a status) and cuts the click.
 */
@Composable
private fun SheetRow(
    icon: @Composable () -> Unit,
    label: String,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = if (enabled) 1f else 0.4f
                },
            ) {
                icon()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = if (enabled) SoundvibeColors.TextPrimary else SoundvibeColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (showDivider) Divider()
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = 0.07f)),
    )
}
