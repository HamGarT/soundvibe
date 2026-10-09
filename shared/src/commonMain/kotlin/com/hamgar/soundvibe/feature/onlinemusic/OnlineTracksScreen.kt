package com.hamgar.soundvibe.feature.onlinemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.ChevronRight
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.ShuffleGlyph
import com.hamgar.soundvibe.core.designsystem.component.isBackdropBlurSupported
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.ArtistShelfDoor
import com.hamgar.soundvibe.domain.model.OnlineSearchRow
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.feature.discovery.component.MediaCard
import com.hamgar.soundvibe.feature.onlinemusic.component.ArtistShelfRow
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.layout.aspectRatio


/** Page margin, matching the design's 22px gutter and the local album page. */
internal val OnlinePageMargin = 22.dp

private val CoverRadius = 16.dp
private val ActionCircle = 52.dp
private val PlayHeight = 56.dp
private val NavCircle = 40.dp

/**
 * One internet collection's tracks — an album, single, playlist or artist.
 *
 * The page is built around its artwork rather than beside it. The cover is drawn three times
 * over: sharp and centred as the header's focus, enlarged and blurred behind everything as
 * the page's own atmosphere, and then graded into the page colour by a scrim so the track
 * list lands on solid ground. That is the whole visual idea — album image, blurred album
 * image, dark gradient, tracks — and it is why there is no flat black anywhere behind the
 * header: the colour on this page comes from the record itself.
 *
 * The header behaves like a modern player's: the nav row floats over the artwork rather than
 * scrolling with it, the cover scales and fades into its own blurred twin as it leaves, and
 * the title it was guarding takes its place in the floating bar. [title], [subtitle] and
 * [thumbUrl] are the tapped row's own words and image — the header is complete the instant
 * the page appears and only the tracks are ever fetched.
 *
 * Every floating control (back, shuffle) is a dark translucent circle rather than a flat
 * page-coloured one, because it has to read over an unpredictable photograph: a circle that
 * carries its own scrim works on a white sleeve and a black one alike.
 */
@Composable
fun OnlineTracksScreen(
    source: OnlineSource,
    title: String,
    subtitle: String,
    thumbUrl: String?,
    onBack: () -> Unit,
    fullBleedHeader: Boolean = false,
    onOpenAllSongs: ((String) -> Unit)? = null,
    /** An album or single shelf card — opens its own page. */
    onOpenRelease: ((OnlineSearchRow.Collection) -> Unit)? = null,
    /** A related-artist card — opens that artist's page. */
    onOpenRelatedArtist: ((OnlineSearchRow.Artist) -> Unit)? = null,
    /** A shelf's "See all" — opens the fuller list, with whether it is the singles shelf. */
    onOpenSeeAll: ((ArtistShelfDoor, Boolean) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    modifier: Modifier = Modifier,
    viewModel: OnlineTracksViewModel = koinViewModel(
        key = source.toString(),
        parameters = { parametersOf(source) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Captured once so the header's condition and its tap both read the same value.
    val allSongsPlaylistId = uiState.allSongsPlaylistId
    val albumSeeAll = uiState.albumSeeAll
    val singleSeeAll = uiState.singleSeeAll
    // The page's own cover outranks the thumbnail the opener carried — on the artist's "Show
    // all" page it is the random track the page picked, sized to the cover that draws it;
    // everywhere else (an artist page or a plain album) the opener's row thumbnail is the
    // cover, served big enough to draw by the request that fetched it. The "Show all" page's
    // artwork IS the random track's, so the artist's photo must never stand in even briefly —
    // the tint placeholder holds until the cover is in.
    val headerArtworkUrl = uiState.headerThumbUrl
        ?: if (source is OnlineSource.Album && source.randomTrackCover) null else thumbUrl
    var pendingSong by remember { mutableStateOf<Song?>(null) }
    val listState = rememberLazyListState()

    val seed = when (source) {
        is OnlineSource.Album -> source.playlistId
        is OnlineSource.Artist -> source.browseId
    }
    val tint = placeholderArtworkColor(seed)

    // The subtitle is the search row's own "Kind · Artist" line, so it splits into the two
    // lines this header wants. Either half can be missing (a row that named only its artist,
    // a page whose shelf never said what it was), and the tracks are the honest fallback for
    // the artist — they are the ones about to play.
    val hasKind = subtitle.contains(" · ")
    val kind = if (hasKind) {
        subtitle.substringBefore(" · ")
    } else {
        when (source) {
            is OnlineSource.Album -> "Album"
            is OnlineSource.Artist -> "Artist"
        }
    }
    val artistLine = (if (hasKind) subtitle.substringAfter(" · ") else subtitle)
        .ifBlank { uiState.tracks.firstOrNull()?.artist.orEmpty() }

    val actionsEnabled = uiState.tracks.isNotEmpty() && !uiState.isLoading
    val totalDurationMs = uiState.tracks.sumOf { it.durationMs }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Capped by height as well as width so a tablet gets a hero rather than a mural.
        val coverSize = minOf(maxWidth * 0.80f, maxHeight * 0.46f)
        val bannerSpacer = maxWidth * 0.62f
        var coverHeightPx by remember { mutableFloatStateOf(0f) }
        val coverHeight = coverHeightPx

        // The cover's own scroll, read where it is drawn rather than in composition: the
        // header should settle on the frame the list moves, without recomposing the page.
        val collapse: () -> Float = {
            val height = coverHeight
            if (height <= 0f) {
                0f
            } else if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / height).coerceIn(0f, 1f)
            }
        }

        if (fullBleedHeader) {
            // The full-page photo is the cover's own: on the artist's "Show all" page that is
            // a random track's cover, swapped in once the list loads.
            ArtistBackdrop(thumbUrl = headerArtworkUrl, tint = tint, collapse = collapse)
        } else {
            // The backdrop is the cover's atmosphere, so it follows the same artwork the cover
            // draws — on the artist's "Show all" page that is a random track's cover, already
            // swapped in by the time this page shows.
            AlbumBackdrop(thumbUrl = headerArtworkUrl, tint = tint)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            state = listState,
            // Room for the floating transport drawn over this list.
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
        ) {
            item {
                if(fullBleedHeader){
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(bannerSpacer)
                            .onSizeChanged { coverHeightPx = it.height.toFloat() },
                    )
                }else{
                    Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .onSizeChanged { coverHeightPx = it.height.toFloat() },
                    contentAlignment = Alignment.Center,
                ) {
                    // Fades and shrinks into the blurred copy behind it — the header collapses
                    // into the page's atmosphere rather than merely scrolling off.
                        ArtworkImage(
                        model = headerArtworkUrl?.let { SongArtwork(songUri = it) },
                        size = coverSize,
                        cornerRadius = CoverRadius,
                        modifier = Modifier.graphicsLayer {
                            val c = collapse()
                            alpha = 1f - c
                            scaleX = 1f - 0.06f * c
                            scaleY = 1f - 0.06f * c
                        },
                    )
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OnlinePageMargin)
                        .padding(top = 22.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = SoundvibeColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (artistLine.isNotBlank()) {
                        Text(
                            text = artistLine,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = SoundvibeColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    if (kind.isNotBlank()) {
                        Text(
                            text = kind,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = SoundvibeColors.TextSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            item {
                OnlineHeroActions(
                    enabled = actionsEnabled,
                    onPlayAll = viewModel::onPlayAll,
                    onShuffle = viewModel::onShuffle,
                )
            }

            // YouTube Music carries a description on some releases but the response this page
            // reads never does, so the slot stays honest rather than inventing copy.
            item {
                Text(
                    text = "No description",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = SoundvibeColors.TextMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OnlinePageMargin)
                        .padding(top = 18.dp),
                )
            }

            if (!uiState.isLoading && !uiState.hasError && uiState.tracks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = OnlinePageMargin)
                            .padding(top = 16.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Figure(trackCountLabel(uiState.tracks.size))
                        if (totalDurationMs > 0) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(SoundvibeColors.TextMuted),
                            )
                            Figure(formatTotalDuration(totalDurationMs))
                        }
                    }
                }
            }

            if (
                source is OnlineSource.Artist &&
                allSongsPlaylistId != null &&
                !uiState.isLoading &&
                !uiState.hasError &&
                uiState.tracks.isNotEmpty()
            ) {
                item {
                    // The shelf's name, and its own "Show all" as the page's "more": the same
                    // affordance as on YouTube Music, where the button under the top songs opens
                    // the channel's full list rather than the handful on display.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OnlinePageMargin)
                            .padding(top = 14.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(text = "Popular songs")
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenAllSongs?.invoke(allSongsPlaylistId) }
                                .padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionLabel(text = "More", color = SoundvibeColors.Accent)
                            ChevronRight(size = 18.dp, color = SoundvibeColors.Accent)
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> item { CenteredMessage { CircularProgressIndicator() } }

                uiState.hasError -> item {
                    CenteredMessage {
                        RetryMessage(onRetry = viewModel::onRetry)
                    }
                }

                uiState.tracks.isEmpty() -> item {
                    CenteredMessage {
                        Text(
                            text = "Nothing to play here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoundvibeColors.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> itemsIndexed(uiState.tracks, key = { _, song -> song.id }) { index, song ->
                    OnlineTrackRow(
                        position = index + 1,
                        song = song,
                        isCurrent = song.id == uiState.currentSongId,
                        onClick = { viewModel.onTrackClick(index) },
                        onAddToPlaylist = { pendingSong = song },
                    )
                }
            }

            // The shelves around the songs. Drawn only once the page has answers — an empty
            // shelf is not a shelf — and only where the response actually carried one, so an
            // artist the service has no albums or videos for shows just the songs it has.
            if (!uiState.isLoading && !uiState.hasError) {
                if (uiState.albums.isNotEmpty()) {
                    item {
                        ArtistShelfRow(
                            title = "Albums",
                            onSeeAll = if (onOpenSeeAll != null && albumSeeAll != null) {
                                { onOpenSeeAll(albumSeeAll, false) }
                            } else {
                                null
                            },
                        ) {
                            items(uiState.albums, key = { it.id }) { release ->
                                MediaCard(
                                    title = release.title,
                                    subtitle = release.subtitle,
                                    thumbUrl = release.thumbUrl,
                                    onClick = { onOpenRelease?.invoke(release) },
                                )
                            }
                        }
                    }
                }

                if (uiState.singles.isNotEmpty()) {
                    item {
                        ArtistShelfRow(
                            title = "Singles & EPs",
                            onSeeAll = if (onOpenSeeAll != null && singleSeeAll != null) {
                                { onOpenSeeAll(singleSeeAll, true) }
                            } else {
                                null
                            },
                        ) {
                            items(uiState.singles, key = { it.id }) { release ->
                                MediaCard(
                                    title = release.title,
                                    subtitle = release.subtitle,
                                    thumbUrl = release.thumbUrl,
                                    onClick = { onOpenRelease?.invoke(release) },
                                )
                            }
                        }
                    }
                }

                if (uiState.videos.isNotEmpty()) {
                    item {
                        ArtistShelfRow(title = "Music videos") {
                            items(uiState.videos, key = { it.id }) { video ->
                                MediaCard(
                                    title = video.title,
                                    subtitle = video.subtitle,
                                    thumbUrl = video.thumbUrl,
                                    onClick = { viewModel.onVideoClick(video) },
                                )
                            }
                        }
                    }
                }

                if (uiState.relatedArtists.isNotEmpty()) {
                    item {
                        ArtistShelfRow(title = "Related artists") {
                            items(uiState.relatedArtists, key = { it.id }) { artist ->
                                MediaCard(
                                    title = artist.title,
                                    subtitle = artist.subtitle,
                                    thumbUrl = artist.thumbUrl,
                                    isCircle = true,
                                    onClick = { onOpenRelatedArtist?.invoke(artist) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating over the artwork rather than scrolling with it: back stays reachable at any
        // scroll depth, and the title takes over the bar once the header's own has faded.
        OnlineTopBar(
            title = title,
            onBack = onBack,
            collapse = collapse,
            topPadding = contentPadding.calculateTopPadding(),
        )

        AddToPlaylistSheet(
            song = pendingSong,
            onDismiss = { pendingSong = null },
        )
    }
}

/**
 * The page's atmosphere: the cover, enlarged and blurred, graded into the page colour.
 *
 * The backdrop is fixed while the list scrolls over it — the record's colours tint the whole
 * screen and the scrim takes them to the page colour by the time the tracks begin, so the
 * list always sits on solid ground however far it runs. The blur is the real thing on devices
 * that can render it and a no-op where [isBackdropBlurSupported] says otherwise; there the
 * enlarged cover under the same gradient still reads as atmosphere rather than as a photo
 * behind text, which is the point of layering the scrim over it either way.
 *
 * With no cover the tint the search row's id hashed to stands in, gradiented the same way —
 * the page keeps its shape before the artwork arrives, and when there is none at all.
 */
@Composable
private fun AlbumBackdrop(thumbUrl: String?, tint: Color) {
    val isDark = SoundvibeColors.IsDark
    val veil = if (isDark) Color.Black else Color.White
    val page = SoundvibeColors.Page

    // Masks whatever it's applied to: opaque at the top, fading to nothing at the bottom.
    val fadeOut = Modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to Color.Black,
                    0.50f to Color.Black,
                    1.00f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }

    Box(modifier = Modifier.fillMaxSize().background(page)) {
        val artRegion = Modifier.fillMaxWidth().fillMaxHeight(0.72f)
        if (thumbUrl != null) {
            Box(modifier = artRegion.then(fadeOut).clipToBounds()) {
                ArtworkFill(
                    model = SongArtwork(songUri = thumbUrl),
                    placeholder = { Box(modifier = Modifier.fillMaxSize().background(tint)) },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isBackdropBlurSupported) Modifier.blur(60.dp) else Modifier)
                        .graphicsLayer {
                            scaleX = 1.35f
                            scaleY = 1.35f
                            alpha = 0.94f
                        },
                )
            }
        } else {
            Box(
                modifier = artRegion
                    .then(fadeOut)
                    .background(tint.copy(alpha = if (isDark) 0.5f else 0.35f)),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to veil.copy(alpha = if (isDark) 0.45f else 0.62f),
                        0.30f to veil.copy(alpha = if (isDark) 0.15f else 0.38f),
                        0.46f to veil.copy(alpha = if (isDark) 0.52f else 0.66f),
                        0.60f to veil.copy(alpha = if (isDark) 0.70f else 0.80f),
                        0.78f to page.copy(alpha = 0.97f),
                        1.00f to page,
                    ),
                ),
        )
    }
}




/**
 * Full-width, sharp photo behind the artist's "Show all" page — a random track's cover,
 * picked once the list loads — that dissolves into the page colour with no visible edge.
 */
@Composable
private fun ArtistBackdrop(thumbUrl: String?, tint: Color, collapse: () -> Float) {
    val isDark = SoundvibeColors.IsDark
    val veil = if (isDark) Color.Black else Color.White
    val page = SoundvibeColors.Page

    Box(modifier = Modifier.fillMaxSize().background(page)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f) // square photo, full width: no cropping, no blur
                .graphicsLayer { alpha = 1f - collapse() },
        ) {
            if (thumbUrl != null) {
                ArtworkFill(
                    model = SongArtwork(songUri = upscaled(thumbUrl)),
                    placeholder = { Box(Modifier.fillMaxSize().background(tint)) },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(tint.copy(alpha = 0.5f)))
            }

            // Light hold at the top so the back button reads over any photo.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.00f to veil.copy(alpha = if (isDark) 0.40f else 0.55f),
                        0.22f to veil.copy(alpha = 0f),
                    ),
                ),
            )

            // The part that removes the edge: smoothstep from clear to fully opaque page colour,
            // reaching 100% exactly at the bottom of the photo.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(*easedFade(page, from = 0.25f)),
                ),
            )
        }
    }
}

private fun easedFade(color: Color, from: Float, steps: Int = 14): Array<Pair<Float, Color>> {
    val stops = mutableListOf(0f to color.copy(alpha = 0f))
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val eased = t * t * (3f - 2f * t) // smoothstep: gentle start, gentle landing
        stops += (from + (1f - from) * t) to color.copy(alpha = eased)
    }
    return stops.toTypedArray()
}

// Search-row thumbnails are small (~226px). Stretched to full width they'd look soft,
// so ask for a bigger one. Harmless if the URL doesn't have this pattern.
private fun upscaled(url: String): String =
    url.replace(Regex("=w\\d+-h\\d+"), "=w1080-h1080")

/**
 * Back, and the title the header hands over once it scrolls away.
 *
 * One row and one fading gradient, pinned above the list. The compact title's alpha rides the
 * same [collapse] the cover does — drawn in its layer so the bar costs no recomposition per
 * frame — which makes the handover read as one gesture rather than two events.
 */
@Composable
private fun OnlineTopBar(
    title: String,
    onBack: () -> Unit,
    collapse: () -> Float,
    topPadding: Dp,
) {
    val veil = if (SoundvibeColors.IsDark) Color.Black else Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0f to veil.copy(alpha = 0.60f),
                        1f to veil.copy(alpha = 0f),
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = OnlinePageMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(NavCircle)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                ChevronLeft(size = 22.dp, color = Color.White)
            }

            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha = ((collapse() - 0.55f) / 0.35f).coerceIn(0f, 1f)
                    },
                )
            }

            // The back button's twin in width, so the title centres on the bar rather than on
            // what is left over after the arrow.
            Box(modifier = Modifier.size(NavCircle))
        }
    }
}

/**
 * Shuffle, Play, and the space that keeps Play centred.
 *
 * Play is the one light, solid thing on a page of translucent controls — white on the dark
 * theme, ink on the light one, both via [readableOn] so the label and glyph are the readable
 * side of whatever it lands on. The right-hand circle is deliberately empty: the local album
 * page's edit button has no meaning here and a second live control would need an action this
 * page does not have, but keeping its width is what lets Play sit in the middle.
 */
@Composable
private fun OnlineHeroActions(
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OnlinePageMargin)
            .padding(top = 24.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ActionCircle)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(enabled = enabled, onClick = onShuffle),
            contentAlignment = Alignment.Center,
        ) {
            ShuffleGlyph(size = 21.dp, color = Color.White)
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(PlayHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(SoundvibeColors.TextPrimary.copy(alpha = if (enabled) 1f else 0.35f))
                .clickable(enabled = enabled, onClick = onPlayAll),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val label = readableOn(SoundvibeColors.TextPrimary)
            PlayPauseGlyph(isPlaying = false, size = 17.dp, color = label)
            Text(
                text = "Play",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = label,
            )
        }

        Box(modifier = Modifier.size(ActionCircle))
    }
}

/** Wide-tracked mono, the app's voice for a measured quantity — as on the local album page. */
@Composable
private fun Figure(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
        color = SoundvibeColors.TextMuted,
    )
}

@Composable
private fun RetryMessage(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Couldn't load this page. Check your connection and try again.",
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "TRY AGAIN",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SoundvibeColors.Accent,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"

/** "32 min", or "1 hr 12 min" past the hour — as on the local album page. */
private fun formatTotalDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 60) return "$totalMinutes min"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0L) "$hours hr" else "$hours hr $minutes min"
}
