package com.hamgar.soundvibe.feature.home.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.component.ChevronRight
import com.hamgar.soundvibe.core.designsystem.component.SectionLabel
import com.hamgar.soundvibe.core.designsystem.component.SoundvibeCard
import com.hamgar.soundvibe.core.designsystem.component.VinylRecord
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import com.hamgar.soundvibe.core.designsystem.theme.jetBrainsMonoFamily



// 2. Apply it to your NowSpinningCard (or inside your SoundvibeCard)
@Composable
fun NowSpinningCard(
    title: String,
    artist: String,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 1. Recreate: background: linear-gradient(158deg, #25252c, #191920)
    val cardGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF25252C),
            Color(0xFF191920)
        )
    )

    // 2. Recreate: inset 0 1.5px 0 rgba(255,255,255,.1)
    // We achieve this top-inner highlight using a vertical gradient border
    val topInsetHighlight = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.1f),
            Color.Transparent
        ),
        startY = 0f,
        endY = 50f // Fades out quickly just like a 1.5px top inset
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp), // Recreate: gap: 16px
        modifier = modifier
            .padding(top = 24.dp) // Recreate: margin-top: 24px
            // Recreate: box-shadow: 0 14px 30px -16px rgba(0,0,0,.7)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(20.dp),
                spotColor = Color.Black.copy(alpha = 0.7f)
            )
            .clip(RoundedCornerShape(20.dp)) // Recreate: border-radius: 20px
            .background(cardGradient)
            .border(
                width = 1.5.dp, // Matches the 1.5px inset
                brush = topInsetHighlight,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(16.dp) // Recreate: padding: 16px
    ) {
        // Vinyl Record Space
        VinylRecord(size = 82.dp, isSpinning = isPlaying) // Recreate: width/height 82px

        Column(
            modifier = Modifier.weight(1f)
        ) {
            // Recreate: font-family: 'JetBrains Mono'; font-size: 9px; letter-spacing: .16em; color: #6f7078
            Text(
                text = "NOW SPINNING",
                fontFamily = jetBrainsMonoFamily(),
                fontSize = 9.sp,
                letterSpacing = 0.16.em,
                color = Color(0xFF6F7078),
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(6.dp)) // Recreate: margin-top: 6px

            // Recreate: font-size: 20px; font-weight: 700; letter-spacing: -.02em
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp)) // Recreate: margin-top: 3px

            // Recreate: font-size: 13px; color: #6a6a74
            Text(
                text = artist,
                fontSize = 13.sp,
                color = Color(0xFF6A6A74),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Recreate: stroke="#c3c3cd" stroke-width="1.7"
        ChevronRight(size = 22.dp, color = Color(0xFFC3C3CD))
    }
}
