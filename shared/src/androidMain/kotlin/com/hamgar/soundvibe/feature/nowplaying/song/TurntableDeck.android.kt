package com.hamgar.soundvibe.feature.nowplaying.song

import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rive.ImageAsset
import app.rive.Result
import app.rive.Rive
import app.rive.RiveFileSource
import app.rive.rememberRiveFile
import app.rive.rememberRiveWorkerOrNull
import app.rive.rememberViewModelInstance
import com.hamgar.soundvibe.core.common.logDebug
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.domain.model.SongArtwork
import com.hamgar.soundvibe.shared.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The deck as the Rive animation the designer shipped (`res/raw/turntable.riv`).
 *
 * Drives the file's data-binding inputs as the Song tab changes:
 * - `isPlaying` follows the transport; each rest<->playing edge also fires the `togglePower`
 *   trigger, which is what actually runs the Power On/Power Off drop and lift of the tonearm.
 * - `coverArt` carries the song's artwork, read to bytes from disk and decoded on the worker.
 * - `baseColor` follows the theme's contrast colour — near-white on dark, near-black on
 *   light — so the deck's base recolors to stand against the page rather than echoing the
 *   accent.
 *
 * Both loading steps fail softly: without a worker — or if the file will not parse — nothing
 * is drawn and the reason is logged rather than crashing the Song tab.
 */
@Composable
actual fun TurntableDeck(
    isPlaying: Boolean,
    modifier: Modifier,
    size: Dp,
    artwork: SongArtwork?,
    armRestAngle: Float,
    armPlayAngle: Float,
    spinPlatter: Boolean,
) {
    val context = LocalContext.current
    val errorState = remember { mutableStateOf<Throwable?>(null) }
    val riveWorker = rememberRiveWorkerOrNull(errorState)
    if (riveWorker == null) {
        logDebug("TurntableDeck", "Rive worker unavailable: ${errorState.value}")
        return
    }

    val riveFileResult = rememberRiveFile(RiveFileSource.RawRes.from(R.raw.turntable), riveWorker)
    when (riveFileResult) {
        is Result.Loading -> Unit
        is Result.Error ->
            logDebug("TurntableDeck", "Could not load turntable.riv: ${riveFileResult.throwable}")
        is Result.Success -> {
            val riveFile = riveFileResult.value
            // Null source = the artboard's default view model instance, binding every property
            // the file was set up with in the editor.
            val viewModelInstance = rememberViewModelInstance(riveFile)

            // Reads the file's embedded cover first and falls back to the album-art row — the
            // same preference order SongArtwork documents for the image loader.
            val coverAsset by produceState<ImageAsset?>(
                initialValue = null,
                artwork,
                riveWorker,
            ) {
                value = artwork?.readFirstReadableImage(context) { bytes ->
                    ImageAsset.fromBytes(riveWorker, bytes).valueOrNull()
                }
            }

            val baseArgb = SoundvibeColors.TextPrimary.toArgb()
            // Tracks the last value we sent so the input drives the transport without
            // replaying the power-on/off one-shot on the first frame of a new screen.
            var previouslyPlaying by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(viewModelInstance, isPlaying) {
                viewModelInstance.setBoolean("isPlaying", isPlaying)
                val previous = previouslyPlaying
                previouslyPlaying = isPlaying
                // The needle drop/lift is a trigger (Power On/Power Off), not the boolean
                // itself — fire it exactly once per rest<->playing edge.
                if (previous != null && previous != isPlaying) {
                    viewModelInstance.fireTrigger("togglePower")
                }
            }
            LaunchedEffect(viewModelInstance, baseArgb) {
                viewModelInstance.setColor("baseColor", baseArgb)
            }
            LaunchedEffect(viewModelInstance, coverAsset) {
                viewModelInstance.setImage("coverArt", coverAsset)
            }

            Rive(
                file = riveFile,
                viewModelInstance = viewModelInstance,
                modifier = modifier.size(size),
            )
        }
    }
}

/**
 * Unwraps [app.rive.Result] for the values that can be produced synchronously by the worker —
 * there is no stdlib `getOrNull` on it.
 */
private fun <T> Result<T>.valueOrNull(): T? = when (this) {
    is Result.Success -> value
    is Result.Error -> null
    is Result.Loading -> null
}

/**
 * Reads the first URI of [SongArtwork] that decodes as an image — the embedded track cover,
 * then the album-art row — and hands the bytes to [decode].
 */
private suspend fun SongArtwork.readFirstReadableImage(
    context: android.content.Context,
    decode: suspend (ByteArray) -> ImageAsset?,
): ImageAsset? {
    val uris = listOfNotNull(songUri, albumArtUri)
    for (uri in uris) {
        val bytes = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readBytes() }
            }.getOrNull()
        }
        if (bytes != null) decode(bytes)?.let { return it }
    }
    return null
}