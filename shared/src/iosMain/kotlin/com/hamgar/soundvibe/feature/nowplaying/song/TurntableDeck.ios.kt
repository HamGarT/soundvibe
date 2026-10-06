package com.hamgar.soundvibe.feature.nowplaying.song

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.hamgar.soundvibe.core.designsystem.component.ArtworkImage
import com.hamgar.soundvibe.domain.model.SongArtwork

/** iOS has no Rive SDK wired in, so it keeps the hand-drawn deck and renders the artwork
 *  itself, clipped into the record label (98/334 of the deck, like the design grid). */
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
    Turntable(
        isPlaying = isPlaying,
        modifier = modifier,
        size = size,
        armRestAngle = armRestAngle,
        armPlayAngle = armPlayAngle,
        spinPlatter = spinPlatter,
        coverArt = {
            val label = size * (98f / 334f)
            ArtworkImage(
                model = artwork,
                size = label,
                cornerRadius = label / 2f,
            )
        },
    )
}