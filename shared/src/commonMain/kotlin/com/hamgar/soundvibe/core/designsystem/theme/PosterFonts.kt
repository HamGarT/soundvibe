package com.hamgar.soundvibe.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import org.jetbrains.compose.resources.Font
import soundvibe.shared.generated.resources.Res
import soundvibe.shared.generated.resources.archivo_expanded_extrabold_italic
import soundvibe.shared.generated.resources.figtree_regular

@Composable
fun posterDisplayFont(): FontFamily =
    FontFamily(Font(Res.font.archivo_expanded_extrabold_italic))

@Composable
fun posterBodyFont(): FontFamily = FontFamily(Font(Res.font.figtree_regular))
