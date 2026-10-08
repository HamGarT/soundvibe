package com.hamgar.soundvibe.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors

/** The destinations the bar offers, in the order they are drawn. */
enum class NavDestination { HOME, PLAYLISTS, SEARCH, FRIENDS, SETTINGS }

private val BarHeight = 58.dp

/**
 * The app's primary navigation, along the bottom.
 *
 * It used to be a row of text links at the top of Home, which meant navigation only existed on
 * one screen: from Songs or Playlists the only way across was back to Home first. A bar that
 * persists turns those into siblings you can reach from anywhere, which is what they always
 * were.
 *
 * Five destinations. Settings joined them when Home's header was emptied out: the gear used
 * to be a circle up there, and with nothing left at the top it needed somewhere to live that
 * was reachable from everywhere. Top songs keeps its way in through Home's own section for it,
 * which is a better door anyway — it shows the ranking rather than just naming it.
 *
 * Search sits dead centre because it is the one tab the others revolve around: the device's
 * own library lives behind Library, buddies behind Friends, and the whole internet sits one
 * tap behind the middle slot. Songs moved out of the bar and into Library — a local library is
 * something you browse, not a place you navigate to, so it is reached from where the rest of
 * the library is.
 *
 * Drawn rather than taken from `NavigationBar`: Material's sits on a filled surface of its own
 * and this one has to stay transparent, because the ambient glow behind the whole app is
 * painted at the root and a solid bar would cut a rectangle out of it.
 */
@Composable
fun BottomNavBar(
    current: NavDestination?,
    onSelect: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // A wash rather than a solid fill, for the glow: enough separation that content
            // scrolling underneath does not collide with the labels.
            .background(SoundvibeColors.Surface.copy(alpha = 0.94f))
            // The navigation bar, not `safeDrawing`: `safeDrawing` also includes the IME, and
            // this bar is the Scaffold's bottomBar, so a keyboard opening would inflate the
            // bar — and with it the Scaffold's contentPadding — by the keyboard's height. The
            // screens that take the IME themselves (Online search) already imePadding, so the
            // keyboard would be counted twice and could leave them less room than their own
            // pinned header and field need. The bar belongs on the system bar, not the keyboard.
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(BarHeight),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavDestination.entries.forEach { destination ->
                NavItem(
                    destination = destination,
                    selected = destination == current,
                    onClick = { onSelect(destination) },
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    destination: NavDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) SoundvibeColors.TextPrimary else SoundvibeColors.TextMuted

    // No ripple: the bar sits on a translucent wash over the glow, and Material's indication
    // paints a hard circle that reads as a smudge against it. The icon and label lighting up
    // is the feedback.
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            // Tighter than it was: with five across, 14dp a side overflowed a narrow phone.
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NavGlyph(destination = destination, color = color, selected = selected)
        Text(
            text = when (destination) {
                NavDestination.HOME -> "Home"
                NavDestination.PLAYLISTS -> "Library"
                NavDestination.SEARCH -> "Search"
                NavDestination.FRIENDS -> "Friends"
                NavDestination.SETTINGS -> "Settings"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
            color = color,
        )
    }
}

/**
 * The bar's icons.
 *
 * The four content tabs are drawn here rather than in `Glyphs.kt` because they only make sense as
 * a set: they share a stroke weight and an optical size, and that consistency is what makes a nav
 * bar read as one control rather than four unrelated marks.
 *
 * Search is the exception — it is Material's `Search`, pulled from `material-icons-extended`.
 * The mark is so conventional (a lens and a handle) that a hand-drawn version would have to copy
 * it stroke for stroke; the real one ships perfectly weighted, tints to the same colour and stays
 * recognisably the same icon everywhere else in the app.
 *
 * The selected one is filled, not merely tinted. Colour alone is a weak signal at this size
 * and disappears entirely for anyone who cannot separate the two greys.
 */
@Composable
private fun NavGlyph(destination: NavDestination, color: Color, selected: Boolean, size: Dp = 22.dp) {
    if (destination == NavDestination.SEARCH) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(size),
        )
        return
    }
    Canvas(modifier = Modifier.size(size)) {
        val stroke = Stroke(width = this.size.minDimension * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (destination) {
            NavDestination.HOME -> drawHouse(color, stroke, selected)
            NavDestination.PLAYLISTS -> drawCrate(color, stroke, selected)
            NavDestination.FRIENDS -> drawPeople(color, stroke, selected)
            NavDestination.SETTINGS -> drawGear(color, stroke, selected)
        }
    }
}

private fun DrawScope.drawHouse(color: Color, stroke: Stroke, selected: Boolean) {
    val w = size.width
    val h = size.height
    val roof = Path().apply {
        moveTo(w * 0.10f, h * 0.46f)
        lineTo(w * 0.50f, h * 0.12f)
        lineTo(w * 0.90f, h * 0.46f)
        lineTo(w * 0.90f, h * 0.88f)
        lineTo(w * 0.10f, h * 0.88f)
        close()
    }
    drawPath(roof, color = color, style = if (selected) androidx.compose.ui.graphics.drawscope.Fill else stroke)
    if (!selected) {
        // The doorway, only on the outline: filled, the shape reads as a house already and a
        // hole in it would just look like a notch.
        drawLine(
            color = color,
            start = Offset(w * 0.40f, h * 0.88f),
            end = Offset(w * 0.40f, h * 0.60f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.60f, h * 0.88f),
            end = Offset(w * 0.60f, h * 0.60f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.40f, h * 0.60f),
            end = Offset(w * 0.60f, h * 0.60f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawCrate(color: Color, stroke: Stroke, selected: Boolean) {
    val w = size.width
    val h = size.height
    // Three stacked records seen edge-on, which is what a crate of them looks like.
    val ys = listOf(h * 0.26f, h * 0.50f, h * 0.74f)
    ys.forEachIndexed { index, y ->
        val inset = w * (0.12f + index * 0.02f)
        if (selected && index == ys.lastIndex) {
            drawRoundRect(
                color = color,
                topLeft = Offset(inset, y - h * 0.07f),
                size = Size(w - inset * 2f, h * 0.14f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.07f),
            )
        } else {
            drawLine(
                color = color,
                start = Offset(inset, y),
                end = Offset(w - inset, y),
                strokeWidth = stroke.width * if (selected) 1.6f else 1f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawPeople(color: Color, stroke: Stroke, selected: Boolean) {
    val w = size.width
    val h = size.height
    val fill = androidx.compose.ui.graphics.drawscope.Fill

    // Front figure.
    if (selected) {
        drawCircle(color = color, radius = w * 0.15f, center = Offset(w * 0.40f, h * 0.32f))
    } else {
        drawCircle(color = color, radius = w * 0.15f, center = Offset(w * 0.40f, h * 0.32f), style = stroke)
    }
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = selected,
        topLeft = Offset(w * 0.14f, h * 0.56f),
        size = Size(w * 0.52f, h * 0.42f),
        style = if (selected) fill else stroke,
    )

    // The one behind, drawn lighter so the pair has depth rather than reading as one blob.
    val behind = color.copy(alpha = 0.55f)
    drawCircle(color = behind, radius = w * 0.12f, center = Offset(w * 0.72f, h * 0.34f), style = stroke)
    drawArc(
        color = behind,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.56f, h * 0.58f),
        size = Size(w * 0.40f, h * 0.36f),
        style = stroke,
    )
}

/**
 * A gear.
 *
 * The shared [SettingsGlyph] was tried here first and read as a *sun*: its teeth are straight
 * lines radiating from a small ring, and lines that leave a gap before the body are rays. What
 * makes a gear a gear is that the teeth are stubby blocks growing straight out of a solid rim,
 * with a hole through the middle.
 *
 * The body is a thick ring rather than a filled disc even when selected, because the hole has
 * to survive: punching one out of a fill would mean either a clearing blend layer or painting
 * the background colour into it, and the bar sits on a translucent wash over the glow, so
 * there is no background colour to paint.
 */
private fun DrawScope.drawGear(color: Color, stroke: Stroke, selected: Boolean) {
    val centre = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension / 2f

    val toothWidth = radius * 0.30f
    val toothHeight = radius * 0.36f
    repeat(8) { index ->
        rotate(degrees = index * 45f, pivot = centre) {
            drawRoundRect(
                color = color,
                // Overlapping the rim on purpose: a tooth that merely touches it leaves a
                // seam at this size, and a seam is what made the other one look like rays.
                topLeft = Offset(centre.x - toothWidth / 2f, centre.y - radius * 0.96f),
                size = Size(toothWidth, toothHeight),
                cornerRadius = CornerRadius(toothWidth * 0.28f),
            )
        }
    }

    // The rim. Its stroke width is what carries selection — heavy enough to read as solid when
    // selected, a plain outline when not.
    val rimRadius = radius * 0.52f
    drawCircle(
        color = color,
        radius = rimRadius,
        center = centre,
        style = Stroke(width = if (selected) radius * 0.40f else stroke.width * 1.15f),
    )

    if (!selected) {
        // The bore, which the heavy rim already implies once filled.
        drawCircle(color = color, radius = radius * 0.24f, center = centre, style = stroke)
    }
}
