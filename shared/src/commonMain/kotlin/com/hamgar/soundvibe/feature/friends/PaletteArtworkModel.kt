package com.hamgar.soundvibe.feature.friends

import androidx.compose.runtime.Composable
import com.hamgar.soundvibe.domain.model.SongArtwork

/** A Coil model whose decoded pixels can be read for the Listening Together palette. */
@Composable
internal expect fun paletteArtworkModel(artwork: SongArtwork): Any
