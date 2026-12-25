package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

enum class NavDestination { HOME, PLAYLISTS, SEARCH, FRIENDS }

private val BarHeight = 64.dp
private val ItemWidth = 56.dp
private val IndicatorSize = 50.dp
private val IconSize = 25.dp
private val SelectedIconColor = Color(0xFF111111)

private val PillItems = listOf(
    NavDestination.HOME,
    NavDestination.PLAYLISTS,
    NavDestination.FRIENDS,
)

/** Three destinations in a pill with a sliding indicator, plus a circular Search button. */
@Composable
fun BottomNavBar(
    current: NavDestination?,
    onSelect: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barColor = if (SoundvibeColors.IsDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.54f)
    }

    // -1 when Search (or nothing) is selected. The circle then hides where it was.
    val selectedIndex = PillItems.indexOf(current)
    var lastIndex by remember { mutableIntStateOf(selectedIndex.coerceAtLeast(0)) }
    val indicatorIndex = if (selectedIndex >= 0) selectedIndex else lastIndex
    SideEffect { lastIndex = indicatorIndex }

    val indicatorX by animateDpAsState(
        targetValue = ItemWidth * indicatorIndex,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "indicatorX",
    )
    val indicatorShown by animateFloatAsState(
        targetValue = if (selectedIndex >= 0) 1f else 0f,
        animationSpec = tween(200),
        label = "indicatorShown",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .height(BarHeight)
                .background(barColor, CircleShape)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(indicatorX.roundToPx(), 0) }
                    .padding(horizontal = (ItemWidth - IndicatorSize) / 2)
                    .size(IndicatorSize)
                    .graphicsLayer {
                        alpha = indicatorShown
                        scaleX = 0.6f + 0.4f * indicatorShown
                        scaleY = 0.6f + 0.4f * indicatorShown
                    }
                    .background(Color.White, CircleShape),
            )
            Row {
                PillItems.forEach { destination ->
                    NavButton(
                        destination = destination,
                        selected = current == destination,
                        onClick = { onSelect(destination) },
                    )
                }
            }
        }

        val searchSelected = current == NavDestination.SEARCH
        val searchColor by animateColorAsState(
            targetValue = if (searchSelected) Color.White else barColor,
            animationSpec = tween(220),
            label = "searchColor",
        )
        NavButton(
            destination = NavDestination.SEARCH,
            selected = searchSelected,
            onClick = { onSelect(NavDestination.SEARCH) },
            modifier = Modifier
                .size(BarHeight)
                .background(searchColor, CircleShape),
        )
    }
}

@Composable
private fun NavButton(
    destination: NavDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(width = ItemWidth, height = BarHeight),
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.82f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) SelectedIconColor else Color.White,
        animationSpec = tween(220),
        label = "iconColor",
    )
    val (icon, label) = when (destination) {
        NavDestination.HOME -> Icons.Outlined.Home to "Home"
        NavDestination.PLAYLISTS -> Icons.Outlined.LibraryMusic to "Library"
        NavDestination.FRIENDS -> Icons.Outlined.People to "Friends"
        NavDestination.SEARCH -> Icons.Filled.Search to "Search"
    }

    Box(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = interaction,
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconColor,
            modifier = Modifier
                .size(IconSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}