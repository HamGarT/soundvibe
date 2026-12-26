package com.hamgar.soundvibe.feature.playlists.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.core.common.formatDuration
import com.hamgar.soundvibe.core.designsystem.component.ArtworkFill
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.DialogTextField
import com.hamgar.soundvibe.core.designsystem.component.LocalMiniPlayerInset
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlayPauseGlyph
import com.hamgar.soundvibe.core.designsystem.component.PlusGlyph
import com.hamgar.soundvibe.core.designsystem.component.ShuffleGlyph
import com.hamgar.soundvibe.core.designsystem.component.SoundvibeDialog
import com.hamgar.soundvibe.core.designsystem.component.isBackdropBlurSupported
import com.hamgar.soundvibe.core.designsystem.component.placeholderArtworkColor
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.readableOn
import com.hamgar.soundvibe.domain.model.Song
import com.hamgar.soundvibe.domain.model.LIKED_SONGS_ID
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.model.artwork
import com.hamgar.soundvibe.feature.nowplaying.component.DangerRed
import com.hamgar.soundvibe.feature.playlists.detail.component.CrateMenuSheet
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The design's 22px gutter — the same one the online collection page measures itself by. */
private val PageMargin = 22.dp

private val CoverRadius = 16.dp

private val ActionCircle = 52.dp
private val PlayHeight = 56.dp
private val NavCircle = 40.dp

/** Cover art in a track row. Matches the mini player's thumbnail, which sits directly below
 *  this list — two different sizes stacked that close read as a mistake. */
private val TrackArtSize = 40.dp

/**
 * One crate, opened from the crates grid.
 *
 * The page is dressed the way the online collection page is: the crate's artwork fills the
 * screen behind everything — enlarged, blurred, and graded into the page colour by a scrim —
 * while the sharp square on top fades and shrinks into that atmosphere as the list scrolls,
 * handing its name to a floating bar. Every control over the artwork is a dark translucent
 * circle, because it has to read over a photograph nobody chose.
 *
 * The artwork itself is the crate's own reading: four or more tracks and the square is a 2×2
 * grid of the first four covers — a playlist as the songs in it rather than as one image —
 * and a single cover when there are fewer. That cover is [Playlist.coverUri] when the crate
 * carries one and the newest addition otherwise, which is what the tile that opened this page
 * wore, so the screen reads as the tile opening rather than as two unrelated surfaces.
 *
 * [onAddTracks] is **not wired to anything yet** — the design gives the `+` a place in the
 * action row, but choosing tracks to add needs a picker that has no design and no use case
 * behind it. It is a parameter so that wiring it later needs no change here, following the
 * same convention as [com.hamgar.soundvibe.feature.nowplaying.component.MoreSheet]'s stubs.
 */
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Applied to the scrolling content only — see the note at the LazyColumn. */
    contentPadding: PaddingValues = PaddingValues(),
    /**
     * Raised while this screen has a sheet or dialog up.
     *
     * `Scaffold` draws its `bottomBar` after the content slot, so the app's mini player sits
     * *over* anything a screen renders — a sheet included, and no amount of ordering inside
     * the screen can change that. Rather than lift the modals into their own window, the app
     * takes the bar away while one is open. It is behind the sheet either way, and this keeps
     * it from showing at full brightness over a dimmed page.
     */
    onModalVisibleChange: (Boolean) -> Unit = {},
    onAddTracks: () -> Unit = {},
    // Keyed by the crate, not just by type. The view model store belongs to the activity, so
    // without the key a second crate opened in the same session would be handed the first
    // one's retained view model — and would show the first one's tracks.
    viewModel: PlaylistDetailViewModel = koinViewModel(
        key = playlistId,
        parameters = { parametersOf(playlistId) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Covers deletion from this screen's own menu *and* from anywhere else: either way the
    // crate is gone and there is nothing left here to show.
    LaunchedEffect(uiState.isMissing) {
        if (uiState.isMissing) onBack()
    }

    val modalVisible = uiState.isMenuVisible || uiState.isRenaming ||
        uiState.isConfirmingDelete || uiState.pendingRemoval != null
    LaunchedEffect(modalVisible) { onModalVisibleChange(modalVisible) }
    // Leaving with a sheet open would otherwise strand the flag raised and cost the mini
    // player everywhere else.
    DisposableEffect(Unit) { onDispose { onModalVisibleChange(false) } }

    val tint = placeholderArtworkColor(playlistId)

    // Four or more tracks and the crate wears the grid; fewer and it wears one cover — the
    // field if the crate has one, else the newest addition, matching the tile it came from.
    val collageModels: List<SongArtwork>? =
        if (uiState.tracks.size >= 4) uiState.tracks.take(4).map { it.artwork } else null
    val singleCover: Any? =
        uiState.playlist?.coverUri ?: uiState.tracks.lastOrNull()?.artwork
    val backdropModels: List<Any?> = collageModels ?: listOfNotNull(singleCover)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Capped by height as well as width so a tablet gets a hero rather than a mural.
        val coverSize = minOf(maxWidth * 0.80f, maxHeight * 0.46f)

        CrateBackdrop(models = backdropModels, tint = tint)

        val listState = rememberLazyListState()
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

        LazyColumn(
            // The inset lands on the list, not on this screen, so the sheets and dialogs below
            // are free to reach the physical edges. Inset the whole screen instead and the
            // menu sheet stops short of the bottom, hovering above the mini player like a card
            // rather than sitting on the edge of the display.
            modifier = Modifier.fillMaxSize().padding(contentPadding),
            state = listState,
            // Room for the floating transport drawn over this list.
            contentPadding = PaddingValues(bottom = 24.dp + LocalMiniPlayerInset.current),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .onSizeChanged { coverHeightPx = it.height.toFloat() },
                    contentAlignment = Alignment.Center,
                ) {
                    CrateCover(
                        collageModels = collageModels,
                        singleCover = singleCover,
                        tint = tint,
                        size = coverSize,
                        collapse = collapse,
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageMargin)
                        .padding(top = 22.dp),
                ) {
                    Text(
                        text = uiState.name,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = SoundvibeColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = "Playlist",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = SoundvibeColors.TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            item {
                CrateHeroActions(
                    enabled = !uiState.isEmpty,
                    onPlayAll = viewModel::onPlayAll,
                    onShuffle = viewModel::onShuffle,
                    onAddTracks = onAddTracks,
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageMargin)
                        .padding(top = 16.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroFigure(trackCountLabel(uiState.tracks.size))
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(SoundvibeColors.TextMuted),
                    )
                    HeroFigure(formatTotalDuration(uiState.totalDurationMs))
                }
            }

            if (uiState.isEmpty) {
                item {
                    Text(
                        // Two different empty crates, and conflating them would be a lie in
                        // one direction or the other: a crate with no ids in it has never had
                        // anything added, while one whose ids resolve to nothing is holding
                        // tracks whose files are not on this device — deleted since, or (for
                        // the seeded sample crates) never real to begin with.
                        text = if (uiState.hasUnresolvedTracks) {
                            "None of this crate's tracks are on this device."
                        } else {
                            "Nothing in this crate yet. Add tracks from a song's ⋯ menu."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoundvibeColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PageMargin, vertical = 48.dp),
                    )
                }
            } else {
                itemsIndexed(uiState.tracks, key = { _, song -> song.id }) { index, song ->
                    TrackRow(
                        position = index + 1,
                        song = song,
                        isCurrent = song.id == uiState.currentSongId,
                        onClick = { viewModel.onTrackClick(index) },
                        onLongClick = { viewModel.onTrackLongPress(song) },
                    )
                }
            }
        }

        // Floating over the artwork rather than scrolling with it: back and the crate's menu
        // stay reachable at any scroll depth, and the name takes over the bar once the
        // header's own has faded.
        CrateTopBar(
            title = uiState.name,
            onBack = onBack,
            onMenuClick = viewModel::onMenuClick,
            showMenu = playlistId != LIKED_SONGS_ID,
            collapse = collapse,
            topPadding = contentPadding.calculateTopPadding(),
        )

        CrateMenuSheet(
            visible = uiState.isMenuVisible,
            onDismiss = viewModel::onMenuDismiss,
            onRenameClick = viewModel::onRenameClick,
            onDeleteClick = viewModel::onDeleteClick,
        )

        RenameCrateDialog(
            visible = uiState.isRenaming,
            currentName = uiState.name,
            onConfirm = viewModel::onRenameConfirm,
            onDismiss = viewModel::onRenameDismiss,
        )

        SoundvibeDialog(
            visible = uiState.pendingRemoval != null,
            title = "Take \"${uiState.pendingRemoval?.title.orEmpty()}\" out?",
            confirmLabel = "Take out",
            confirmColor = DangerRed,
            onConfirm = viewModel::onRemoveConfirm,
            onDismiss = viewModel::onRemoveDismiss,
            content = {
                Text(
                    // The same reassurance the crate's own delete gives, for the same reason:
                    // red type over a list of songs reads as "this deletes the song".
                    text = "It leaves this crate. The file stays on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                )
            },
        )

        SoundvibeDialog(
            visible = uiState.isConfirmingDelete,
            title = "Delete \"${uiState.name}\"?",
            confirmLabel = "Delete",
            confirmColor = DangerRed,
            onConfirm = viewModel::onDeletePlaylist,
            onDismiss = viewModel::onDeleteDismiss,
            content = {
                Text(
                    // Says what is *not* going, which is the question a red "delete" over a
                    // list of songs raises.
                    text = if (uiState.tracks.size == 1) {
                        "The crate goes. Its 1 track stays on your device."
                    } else {
                        "The crate goes. Its ${uiState.tracks.size} tracks stay on your device."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoundvibeColors.TextSecondary,
                )
            },
        )
    }
}

/**
 * The rename dialog.
 *
 * The draft is seeded from the crate's current name and reset every time the dialog opens, so
 * cancelling and reopening never shows a half-edit from last time. Keyed on [currentName] as
 * well as [visible] — a rename from somewhere else while this is closed should be what the
 * field starts from next.
 */
@Composable
private fun RenameCrateDialog(
    visible: Boolean,
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(currentName) }
    LaunchedEffect(visible, currentName) { if (visible) draft = currentName }

    val canSave = draft.isNotBlank() && draft.trim() != currentName

    SoundvibeDialog(
        visible = visible,
        title = "Rename playlist",
        confirmLabel = "Save",
        confirmEnabled = canSave,
        onConfirm = { onConfirm(draft) },
        onDismiss = onDismiss,
        content = {
            DialogTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "Playlist name",
                onSubmit = { if (canSave) onConfirm(draft) },
            )
        },
    )
}

/**
 * The sharp square: the four-up grid when the crate has four or more tracks, one cover when
 * it has fewer, and the crate's flat tint when it has neither.
 *
 * Fades and shrinks into the blurred copy behind it as it leaves — the header collapses into
 * the page's atmosphere rather than merely scrolling off, and [collapse] is the same value the
 * floating bar's title rides, so the two read as one gesture.
 *
 * The tint fallback is [placeholderArtworkColor], which hashes the id: the square here is the
 * same colour as the tile that was tapped to get here, and the transition reads as one object
 * opening rather than as two unrelated screens.
 */
@Composable
private fun CrateCover(
    collageModels: List<SongArtwork>?,
    singleCover: Any?,
    tint: Color,
    size: Dp,
    collapse: () -> Float,
) {
    val collapseModifier = Modifier.graphicsLayer {
        val c = collapse()
        alpha = 1f - c
        scaleX = 1f - 0.06f * c
        scaleY = 1f - 0.06f * c
    }

    when {
        collageModels != null -> CrateCollage(
            models = collageModels,
            tint = tint,
            size = size,
            modifier = collapseModifier,
        )

        singleCover != null -> ArtworkImage(
            model = singleCover,
            size = size,
            cornerRadius = CoverRadius,
            modifier = collapseModifier,
        )

        else -> Box(
            modifier = collapseModifier
                .size(size)
                .clip(RoundedCornerShape(CoverRadius))
                .background(tint),
        ) {
            // `inset 0 1px 0 rgba(255,255,255,.14)` — the same top-edge highlight the
            // raised panels in Settings carry, which is what makes a flat fill read as
            // catching light from above rather than as a coloured rectangle.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SoundvibeColors.Overlay.copy(alpha = 0.14f)),
            )
        }
    }
}

/**
 * Four covers in a 2×2 grid — YouTube Music's reading of a playlist as the songs in it.
 *
 * The four images butt straight against one another with no seam between them: the grid reads
 * as one square of artwork rather than four framed tiles. [tint] is only ever seen where a
 * cover has not loaded, standing in as the flat square the tint-only case draws. Cells carry
 * no radius of their own: the outer clip rounds the square, and rounding the cells as well
 * would put four little curves at the middle.
 */
@Composable
private fun CrateCollage(
    models: List<SongArtwork>,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val cell = size / 2f

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(CoverRadius))
            .background(tint),
    ) {
        Column {
            repeat(2) { row ->
                Row {
                    repeat(2) { column ->
                        ArtworkImage(
                            model = models[row * 2 + column],
                            size = cell,
                            cornerRadius = 0.dp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The crate's atmosphere: its artwork, enlarged and blurred, graded into the page colour.
 *
 * The backdrop is fixed while the list scrolls over it — the crate's colours tint the whole
 * screen and the scrim takes them to the page colour by the time the tracks begin, so the
 * list always sits on solid ground however far it runs. Four or more tracks and what is
 * blurred is the same grid the header draws, so the atmosphere matches the artwork above it.
 *
 * The blur is the real thing on devices that can render it and a no-op where
 * [isBackdropBlurSupported] says otherwise; there the enlarged artwork under the same gradient
 * still reads as atmosphere rather than as a photo behind text, which is the point of layering
 * the scrim over it either way. With no artwork at all the crate's own tint stands in,
 * gradiented the same way — the page keeps its shape before anything has loaded.
 */
@Composable
private fun CrateBackdrop(models: List<Any?>, tint: Color) {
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
        if (models.isNotEmpty()) {
            val artModifier = Modifier
                .fillMaxSize()
                .then(if (isBackdropBlurSupported) Modifier.blur(60.dp) else Modifier)
                .graphicsLayer {
                    scaleX = 1.35f
                    scaleY = 1.35f
                    alpha = 0.94f
                }

            Box(modifier = artRegion.then(fadeOut).clipToBounds()) {
                if (models.size >= 4) {
                    Column(modifier = artModifier) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            CollageBackdropCell(models[0], tint, Modifier.weight(1f).fillMaxHeight())
                            CollageBackdropCell(models[1], tint, Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            CollageBackdropCell(models[2], tint, Modifier.weight(1f).fillMaxHeight())
                            CollageBackdropCell(models[3], tint, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    ArtworkFill(
                        model = models[0],
                        placeholder = { Box(modifier = Modifier.fillMaxSize().background(tint)) },
                        modifier = artModifier,
                    )
                }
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

/** One quadrant of the blurred grid. No seam here — the blur is expected to swallow it. */
@Composable
private fun CollageBackdropCell(model: Any?, tint: Color, modifier: Modifier) {
    ArtworkFill(
        model = model,
        placeholder = { Box(modifier = Modifier.fillMaxSize().background(tint)) },
        modifier = modifier,
    )
}

/**
 * Back, the name the header hands over once it scrolls away, and the crate's menu.
 *
 * One row and one fading gradient, pinned above the list. The compact title's alpha rides the
 * same [collapse] the cover does — drawn in its layer so the bar costs no recomposition per
 * frame — which makes the handover read as one gesture rather than two events. Back and menu
 * are dark translucent circles rather than page-coloured ones because they sit over an
 * unpredictable photograph: a circle that carries its own scrim works on a white sleeve and a
 * black one alike.
 */
@Composable
private fun CrateTopBar(
    title: String,
    onBack: () -> Unit,
    onMenuClick: () -> Unit,
    showMenu: Boolean,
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
                .padding(horizontal = PageMargin),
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
            // what is left over after the arrow — and the only place the crate's own menu has
            // to live once the nav row stopped scrolling with the list.
            if (showMenu) {
                Box(
                    modifier = Modifier
                        .size(NavCircle)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.32f))
                        .clickable(onClick = onMenuClick),
                    contentAlignment = Alignment.Center,
                ) {
                    MoreGlyph(size = 20.dp, color = Color.White)
                }
            } else {
                Box(Modifier.size(NavCircle))
            }
        }
    }
}

/**
 * Shuffle, Play, and the crate's add.
 *
 * The online collection page's row: a translucent circle, the one light solid thing on the
 * page, and a second circle of equal width keeping it centred — except here the right circle
 * is not empty, it holds the `+` that gives the row its third action. Play is white on the
 * dark theme and ink on the light one, both via [readableOn] so the label and glyph are the
 * readable side of whatever it lands on.
 *
 * [enabled] dims shuffle and play on an empty crate rather than hiding them: the row is what
 * tells the user what a crate is *for*, and it should still say that when there is nothing in
 * one. The `+` never dims — adding is the one thing an empty crate wants.
 */
@Composable
private fun CrateHeroActions(
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onAddTracks: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PageMargin)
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

        Box(
            modifier = Modifier
                .size(ActionCircle)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(onClick = onAddTracks),
            contentAlignment = Alignment.Center,
        ) {
            PlusGlyph(size = 22.dp, color = Color.White)
        }
    }
}

/** Wide-tracked mono, the app's voice for a measured quantity. */
@Composable
private fun HeroFigure(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
        color = SoundvibeColors.TextMuted,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRow(
    position: Int,
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = PageMargin, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                color = SoundvibeColors.TextMuted,
                // Fixed, so two-digit numbers do not shunt every title right of the ones
                // above them.
                modifier = Modifier.width(20.dp),
            )
            // Kept alongside the number rather than replacing it: the position is what a crate
            // is *for* — it has an order the user set — while the cover is what makes a track
            // findable by eye. ArtworkImage falls back to the app's striped placeholder when a
            // file carries no embedded art.
            ArtworkImage(model = song.artwork, size = TrackArtSize, cornerRadius = 8.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    // The accent is the whole marker for the playing row — no icon, no bar.
                    color = if (isCurrent) SoundvibeColors.Accent else SoundvibeColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.album.ifBlank { song.artist },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SoundvibeColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp),
                color = SoundvibeColors.TextMuted,
            )
        }
        Divider(alpha = 0.05f)
    }
}

/** Inset to the page margin, so the rule reads as separating the rows rather than as cutting
 *  the page in half. */
@Composable
private fun Divider(alpha: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageMargin)
            .height(1.dp)
            .background(SoundvibeColors.Overlay.copy(alpha = alpha)),
    )
}

private fun trackCountLabel(count: Int): String =
    if (count == 1) "1 track" else "$count tracks"

/**
 * A crate's running time — "48 min", or "1 hr 12 min" past the hour.
 *
 * Not [formatDuration], which is the `m:ss` a *track* is measured in and would render a long
 * crate as "212:41". Not `formatListeningTime` either: "3.5H" is the stats screen's voice,
 * for figures being compared against each other rather than read as a length.
 */
private fun formatTotalDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 60) return "$totalMinutes min"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0L) "$hours hr" else "$hours hr $minutes min"
}
