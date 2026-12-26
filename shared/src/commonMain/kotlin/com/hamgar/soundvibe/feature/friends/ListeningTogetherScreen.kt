package com.hamgar.soundvibe.feature.friends
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.Image as CoilImage
import coil3.compose.SubcomposeAsyncImage
import com.hamgar.soundvibe.core.designsystem.component.AnimatedShaderBackground
import com.hamgar.soundvibe.core.designsystem.component.ChevronLeft
import com.hamgar.soundvibe.core.designsystem.component.MoreGlyph
// Change this to your module's generated resources package.
import soundvibe.shared.generated.resources.*
import com.hamgar.soundvibe.core.designsystem.theme.posterBodyFont
import com.hamgar.soundvibe.core.designsystem.theme.posterDisplayFont
import com.hamgar.soundvibe.core.shaders.CHROMA_SHADER
import com.hamgar.soundvibe.domain.model.*
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.domain.usecase.lyrics.GetLyricsUseCase
import com.hamgar.soundvibe.domain.usecase.onlinemusic.SearchOnlineUseCase
import com.hamgar.soundvibe.domain.usecase.social.LeaveListeningSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveActiveSessionUseCase
import com.hamgar.soundvibe.domain.usecase.social.ObserveLiveFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshFriendsUseCase
import com.hamgar.soundvibe.domain.usecase.social.RefreshPresenceUseCase
import com.hamgar.soundvibe.feature.insight.CAT_SHADER
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import kotlin.time.TimeSource

private val Ink = Color(0xFF08070B)
private val LiveGreen = Color(0xFF73CB5B)
private val Muted = Color(0xFFBFBACA)
private val DefaultArtworkTint = Color(0xFF5C63CF)

/** The room shown after Tune in succeeds. Back keeps the audio running; Stop leaves it. */
@Composable
fun ListeningTogetherScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val observeSession: ObserveActiveSessionUseCase = koinInject()
    val observeLiveFriends: ObserveLiveFriendsUseCase = koinInject()
    val refreshFriends: RefreshFriendsUseCase = koinInject()
    val refreshPresence: RefreshPresenceUseCase = koinInject()
    val leaveSession: LeaveListeningSessionUseCase = koinInject()
    val searchOnline: SearchOnlineUseCase = koinInject()
    val getLyrics: GetLyricsUseCase = koinInject()
    val session by observeSession().collectAsStateWithLifecycle()
    val song = session?.currentSong
    var matchedTrack by remember(song?.title, song?.artist) {
        mutableStateOf<OnlineSearchRow.Track?>(null)
    }
    // Track-specific id, so the next song from the same host can't reuse stored lyrics.
    val lyricsSong = song?.copy(
        id = matchedTrack?.song?.id
            ?: "listening:${song.title}:${song.artist}:${song.album}:${song.durationMs}",
    )
    var lyrics by remember(lyricsSong?.id) { mutableStateOf(emptyList<LyricLine>()) }
    var playbackPositionMs by remember(song?.title, song?.artist, song?.durationMs) {
        mutableLongStateOf(session?.positionMs ?: 0L)
    }
    val artwork = (song?.albumArtUri?.takeIf { it.isNotBlank() } ?: matchedTrack?.let(::coverUrl))
        ?.let { SongArtwork(songUri = it) }
    val fallbackArtwork = matchedTrack?.song?.albumArtUri
        ?.takeIf { it.isNotBlank() }
        ?.let { SongArtwork(songUri = it) }
    val displayedArtwork = artwork ?: fallbackArtwork
    var loadedArtworkImage by remember(displayedArtwork) { mutableStateOf<CoilImage?>(null) }
    var extractedTint by remember(displayedArtwork) { mutableStateOf<Color?>(null) }
    LaunchedEffect(loadedArtworkImage) {
        val image = loadedArtworkImage
        extractedTint = if (image == null) {
            null
        } else {
            try {
                withContext(Dispatchers.Default) {
                    readArtworkPixels(image)?.let { sampled ->
                        selectArtworkTint(sampled.pixels, sampled.width, sampled.height)?.let { Color(it) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }
    val targetTint = extractedTint ?: DefaultArtworkTint
    val tint by animateColorAsState(targetTint, animationSpec = tween(800), label = "artwork tint")
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var peekOpen by remember { mutableStateOf(false) }
    var loved by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "greeting gradient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "gradient phase",
    )

    // Keep receiving the host's position after navigating away from the Friends screen.
    LaunchedEffect(session?.id) {
        if (session != null) {
            launch {
                try {
                    refreshFriends()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The live subscription can still supply the next position.
                }
            }
            launch {
                while (true) {
                    delay(2_000L)
                    try {
                        refreshPresence()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The socket and the next refresh can still deliver the seek.
                    }
                }
            }
            observeLiveFriends().collect { }
        }
    }
    // Presence reports a position every few seconds, not on every audio frame. Advance the
    // latest snapshot with a monotonic clock so the highlighted line moves between updates.
    // Presence includes the host's play state. Keep advancing while it says playing: a missed
    // heartbeat must not freeze lyrics while the room's audio continues. A pause or seek
    // resets this loop from the next host snapshot.
    LaunchedEffect(
        session?.id,
        song?.title,
        song?.artist,
        song?.durationMs,
        session?.positionMs,
        session?.isHostPlaying,
    ) {
        val snapshot = (session?.positionMs ?: 0L).coerceAtLeast(0L)
        val hostPlaying = session?.isHostPlaying == true
        val receivedAt = TimeSource.Monotonic.markNow()
        while (true) {
            playbackPositionMs = estimateListeningPosition(
                snapshotMs = snapshot,
                elapsedMs = receivedAt.elapsedNow().inWholeMilliseconds,
                isHostPlaying = hostPlaying,
                durationMs = song?.durationMs ?: 0L,
            )
            delay(100L)
        }
    }
    LaunchedEffect(session?.id, leaving) {
        if (session == null && !leaving) onBack()
    }
    LaunchedEffect(song?.title, song?.artist, song?.albumArtUri) {
        if (song != null && song.title.isNotBlank()) {
            val queries = listOf("${song.title} ${song.artist}".trim(), song.title.trim()).distinct()
            for (query in queries) {
                val results = try {
                    searchOnline(query)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    continue
                }
                val match = matchingTrack(results, song)
                if (match != null) {
                    matchedTrack = match
                    break
                }
            }
        }
    }
    LaunchedEffect(lyricsSong?.id) {
        if (lyricsSong != null) {
            lyrics = try {
                getLyrics(lyricsSong).lines.filter { it.text.isNotBlank() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun stopListening() {
        if (leaving) return
        leaving = true
        scope.launch {
            leaveSession()
            onBack()
        }
    }

    Box(
        modifier.fillMaxSize().background(Ink).drawBehind {
            val center = Offset(size.width, size.height * 0.4f)
            val radius = size.width * 0.65f
            drawCircle(
                Brush.radialGradient(listOf(Color(0x998F4D1A), Color.Transparent), center, radius),
                radius, center,
            )
        },
    ) {
        val active = session ?: return@Box
        AnimatedShaderBackground(
            shaderSource = CHROMA_SHADER,
            phase = { phase },
            fallback = Brush.linearGradient(
                listOf(Color(0xFF020207), tint, Color(0xFF020207)),
            ),
            modifier = Modifier.fillMaxSize(),
            tint = tint,
        )
        Column(
            Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderButton("Back to friends", onBack) { ChevronLeft() }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(LiveGreen, CircleShape))
                    Spacer(Modifier.width(7.dp))
                    Label("Listening together", 14, italic = true)
                }
                Box {
                    HeaderButton("More options", { menuOpen = true }) { MoreGlyph() }
                    DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("About this track", fontFamily = posterBodyFont()) },
                            onClick = { menuOpen = false; peekOpen = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Stop listening", fontFamily = posterBodyFont()) },
                            onClick = { menuOpen = false; stopListening() },
                        )
                    }
                }
            }

            Box(Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp)) {
                Hero(artwork, fallbackArtwork, active.currentSong?.title) { loadedArtworkImage = it }
                Row(
                    Modifier.align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar("YOU", null, Color(0xFF9B7BE0))

                    Avatar(
                        active.host.displayName.take(2).uppercase(),
                        active.host.avatarUrl,
                        Color(0xFFF083AE),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Lyrics(lyrics, playbackPositionMs)
            Spacer(Modifier.height(32.dp))

            // Staggered as in the design: heart highest, eyes lowest.
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Sticker(Res.drawable.listen_peek, 58.dp, "Take a peek", Muted) { peekOpen = true }
                Sticker(Res.drawable.listen_love, 71.dp, if (loved) "Loved" else "Love it",
                    if (loved) Color(0xFFAF91EC) else Color.White) { loved = !loved }
                Sticker(Res.drawable.listen_stop, 60.dp, "Stop", Muted, ::stopListening)
            }
            Spacer(Modifier.height(16.dp))
        }

        if (peekOpen) {
            AlertDialog(
                onDismissRequest = { peekOpen = false },
                title = { Text("Listening with ${active.host.displayName}", fontFamily = posterDisplayFont()) },
                text = {
                    Text(
                        "${active.currentSong?.title ?: "Nothing playing"}\n${active.currentSong?.artist.orEmpty()}",
                        fontFamily = posterBodyFont(),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { peekOpen = false }) { Text("Close", fontFamily = posterBodyFont()) }
                },
            )
        }
    }
}

internal fun estimateListeningPosition(
    snapshotMs: Long,
    elapsedMs: Long,
    isHostPlaying: Boolean,
    durationMs: Long,
): Long {
    val estimated = snapshotMs.coerceAtLeast(0L) +
        if (isHostPlaying) elapsedMs.coerceAtLeast(0L) else 0L
    return if (durationMs > 0L) estimated.coerceAtMost(durationMs) else estimated
}



// 2) Reemplaza tu función Lyrics completa por esta

/** Previous, current and next line, following the host when timestamps are available. */
@Composable
private fun Lyrics(lines: List<LyricLine>, positionMs: Long) {
    val synced = lines.any(LyricLine::isTimed)
    var manualIndex by remember(lines) { mutableIntStateOf(0) }
    val index = if (synced) activeTimedLineIndex(lines, positionMs) else manualIndex

    AnimatedContent(
        targetState = lines to index,
        modifier = Modifier.fillMaxWidth().height(146.dp).clipToBounds().then(
            if (synced) Modifier else Modifier.pointerInput(lines) {
                var dragged = 0f
                detectVerticalDragGestures { _, amount ->
                    dragged += amount
                    if (kotlin.math.abs(dragged) > 36.dp.toPx()) {
                        manualIndex = (manualIndex + if (dragged < 0) 1 else -1)
                            .coerceIn(0, lines.lastIndex.coerceAtLeast(0))
                        dragged = 0f
                    }
                }
            },
        ),
        transitionSpec = {
            // Forward: the lyrics move up. Backward: they move down.
            val direction = if (targetState.second >= initialState.second) 1 else -1
            val enter = slideInVertically(
                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            ) { height -> direction * height / 3 } +
                    fadeIn(tween(durationMillis = 250, delayMillis = 60)) +
                    scaleIn(tween(300), initialScale = 0.9f)
            val exit = slideOutVertically(tween(250)) { height -> -direction * height / 3 } +
                    fadeOut(tween(150)) +
                    scaleOut(tween(250), targetScale = 0.9f)
            enter togetherWith exit
        },
        label = "lyrics",
    ) { (shownLines, shownIndex) ->
        // Use the values given here, so the outgoing block keeps its old text.
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val current = shownLines.getOrNull(shownIndex)?.text.orEmpty()
            val big = when {
                current.length <= 14 -> 58
                current.length <= 26 -> 40
                else -> 30
            }
            Label(shownLines.getOrNull(shownIndex - 1)?.text.orEmpty(), 24, Muted, weight = FontWeight.Normal)
            Label(current, big, weight = FontWeight.Bold, display = true, maxLines = 2)
            Label(
                shownLines.getOrNull(shownIndex + 1)?.text.orEmpty(), 22, Muted,
                italic = true, weight = FontWeight.Normal,
            )
        }
    }
}

internal fun activeTimedLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
    return lines.indexOfLast { it.isTimed && it.timestampMs <= positionMs }
}

@Composable
private fun Label(
    text: String,
    size: Int,
    color: Color = Color.White,
    italic: Boolean = false,
    weight: FontWeight = FontWeight.Bold,
    display: Boolean = false,
    maxLines: Int = 1,
) = Text(
    text,
    color = color,
    fontFamily = if (display) posterDisplayFont() else posterBodyFont(),
    fontSize = size.sp,
    lineHeight = (size * 1.15f).sp,
    fontWeight = weight,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    textAlign = TextAlign.Center,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun HeaderButton(
    description: String,
    onClick: () -> Unit,
    glyph: @Composable () -> Unit,
) {
    Box(
        Modifier.size(44.dp)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        glyph()
    }
}

/** Large square cover with diffused edges and a blurred halo (blur needs Android 12+). */
@Composable
private fun BoxScope.Hero(
    artwork: SongArtwork?,
    fallbackArtwork: SongArtwork?,
    title: String?,
    onArtworkLoaded: (CoilImage) -> Unit,
) {
    val square = Modifier.align(Alignment.Center).padding(bottom = 24.dp).aspectRatio(1f)
    val primaryArtwork = artwork ?: fallbackArtwork ?: return
    val primaryModel = paletteArtworkModel(primaryArtwork)
    val fallbackModel = if (fallbackArtwork != null && fallbackArtwork != primaryArtwork) {
        paletteArtworkModel(fallbackArtwork)
    } else null

    // Halo difuminado de fondo
    SubcomposeAsyncImage(
        model = primaryModel,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = square
            .blur(48.dp, BlurredEdgeTreatment.Unbounded)
            .alpha(0.7f)
            .softCircleFade(solidUntil = 0.35f), // va después del blur: primero enmascara y luego difumina
    )

    // Carátula principal
    SubcomposeAsyncImage(
        model = primaryModel,
        contentDescription = title,
        contentScale = ContentScale.Crop,
        onSuccess = { onArtworkLoaded(it.result.image) },
        loading = {},
        error = {
            if (fallbackModel != null) {
                SubcomposeAsyncImage(
                    model = fallbackModel,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { onArtworkLoaded(it.result.image) },
                    modifier = Modifier.fillMaxSize(),
                    loading = {},
                    error = {},
                )
            }
        },
        modifier = square
            .padding(12.dp)
            .graphicsLayer(alpha = 0.60f)
            .softCircleFade(solidUntil = 0.45f),
    )
}

/** Desvanece el contenido en círculo hasta quedar 100 % transparente antes de tocar los bordes. */
/** Desvanece los cuatro lados; las esquinas se redondean al combinarse ambos degradados. */
private fun Modifier.softCircleFade(solidUntil: Float): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()

            val f = (1f - solidUntil) / 2f // ancho del desvanecido en cada lado
            val stops = arrayOf(
                0f to Color.Transparent,
                f * 0.25f to Color.Black.copy(alpha = 0.15f),
                f * 0.50f to Color.Black.copy(alpha = 0.48f),
                f * 0.75f to Color.Black.copy(alpha = 0.82f),
                f to Color.Black,
                1f - f to Color.Black,
                1f - f * 0.75f to Color.Black.copy(alpha = 0.82f),
                1f - f * 0.50f to Color.Black.copy(alpha = 0.48f),
                1f - f * 0.25f to Color.Black.copy(alpha = 0.15f),
                1f to Color.Transparent,
            )

            drawRect(Brush.horizontalGradient(*stops), blendMode = BlendMode.DstIn)
            drawRect(Brush.verticalGradient(*stops), blendMode = BlendMode.DstIn)
        }

@Composable
private fun Avatar(label: String, url: String?, color: Color) {
    Box(
        Modifier.size(70.dp).background(Ink, CircleShape).padding(4.dp).clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Initials(label) },
                error = { Initials(label) },
            )
        } else {
            Initials(label)
        }
    }
}

@Composable
private fun Initials(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Label(label, 13) }
}

@Composable

private fun Sticker(
    icon: DrawableResource,
    iconSize: Dp,
    label: String,
    labelColor: Color,
    onClick: () -> Unit,
) {
    Column(
        Modifier.width(92.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Same slot height for every icon, so icons and labels line up
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            Image(
                painterResource(icon), null,
                Modifier.size(iconSize),
                contentScale = ContentScale.Fit,
            )
        }
        Spacer(Modifier.height(8.dp))
        Label(label, 15, labelColor)
    }
}

/** Prefer a song result, then a video result, with a matching title and artist. */
internal fun matchingTrack(rows: List<OnlineSearchRow>, song: Song): OnlineSearchRow.Track? {
    val title = song.title.normalizedForCoverMatch()
    val artist = song.artist.normalizedForCoverMatch()
    if (title.isEmpty()) return null
    return rows.asSequence()
        .filterIsInstance<OnlineSearchRow.Track>()
        .filter { it.type == OnlineSearchRowType.SONG || it.type == OnlineSearchRowType.VIDEO }
        .mapNotNull { row ->
            val resultTitle = row.song.title.normalizedForCoverMatch()
            val resultArtist = row.song.artist.normalizedForCoverMatch()
            val exactTitle = resultTitle == title
            val titleMatches = exactTitle ||
                (minOf(title.length, resultTitle.length) >= 4 &&
                    (resultTitle.contains(title) || title.contains(resultTitle)))
            val artistMatches = artist.isEmpty() ||
                (resultArtist.isNotEmpty() &&
                    (resultArtist.contains(artist) || artist.contains(resultArtist)))
            if (!titleMatches || (!artistMatches && !(exactTitle && resultArtist.isEmpty())) ||
                coverUrl(row) == null) return@mapNotNull null
            val rank = (if (row.type == OnlineSearchRowType.SONG) 0 else 10) +
                (if (exactTitle) 0 else 1) + (if (artistMatches) 0 else 2)
            rank to row
        }
        .minByOrNull { it.first }
        ?.second
}

internal fun matchingCoverUrl(rows: List<OnlineSearchRow>, song: Song): String? =
    matchingTrack(rows, song)?.let(::coverUrl)

private fun coverUrl(row: OnlineSearchRow.Track): String? =
    row.thumbUrl?.takeIf { it.isNotBlank() }
        ?: row.song.videoId?.takeIf { it.isNotBlank() }?.let { row.song.albumArtUri }

private fun String.normalizedForCoverMatch(): String =
    lowercase().filter { it.isLetterOrDigit() }
