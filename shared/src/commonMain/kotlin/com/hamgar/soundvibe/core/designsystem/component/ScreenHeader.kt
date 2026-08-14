package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/**
 * The header on every screen that is pushed over Home: back chevron, centred title, and an
 * optional trailing action.
 *
 * Deliberately not a Material `TopAppBar` — the design centres the title against a
 * transparent background at a specific weight and size, none of which a `TopAppBar` gives
 * without fighting its own insets and elevation. Screens using this one own their header and
 * are excluded from the app-level bar in `App.kt`.
 *
 * The title is centred in the [Box] rather than the [Row] so it lands in the middle of the
 * *screen*, not in the middle of the space left over by the icons — those have different
 * widths, which would push the title off-centre.
 */
@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = SoundvibeColors.TextPrimary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // No chevron on a top-level tab: there is nothing behind it to go back to, and
            // an arrow that only ever lands on Home would invite the reading that Songs sits
            // *inside* Home rather than beside it.
            if (onBack != null) {
                ChevronLeft(modifier = Modifier.clickable(onClick = onBack))
            } else {
                Box(modifier = Modifier.size(24.dp))
            }
            Box(modifier = Modifier.weight(1f))
            if (trailing != null) {
                trailing()
            } else {
                // Balances the chevron so the title stays optically centred.
                Box(modifier = Modifier.size(24.dp))
            }
        }
    }
}
