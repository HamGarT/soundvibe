package com.hamgar.soundvibe.feature.nowplaying.song

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamgar.soundvibe.core.designsystem.theme.jetBrainsMonoFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/* ── Paleta, 1:1 con el HTML ──────────────────────────────────────────────── */
private val PlinthTop = Color(0xFF26262D)
private val PlinthMid = Color(0xFF1D1D23)
private val PlinthLow = Color(0xFF141419)
private val WellLight = Color(0xFF34343C)
private val WellMid = Color(0xFF26262D)
private val WellDark = Color(0xFF1E1E24)
private val RecordBase = Color(0xFF0F0F12)
private val GrooveLine = Color.White.copy(alpha = 0.075f)
private val LabelWhite = Color(0xFFE8E8EC)
private val SpindleWhite = Color(0xFFE7E7EA)
private val ChromeLight = Color(0xFF8A8B93)
private val ChromeMid = Color(0xFF55565E)
private val ChromeDark = Color(0xFF4D4E56)
private val ChromeBright = Color(0xFF7E7F87)
private val KnobLight = Color(0xFF6A6B73)
private val KnobMid = Color(0xFF45464E)
private val KnobDark = Color(0xFF3A3B42)
private val PivotInner = Color(0xFF5E5F67)
private val Etch = Color(0xFFC6C6D4).copy(alpha = 0.24f)
private val CapText = Color(0xFF6F7078)

/* ── CSS Shadow Modifier ──────────────────────────────────────────────────── */
/**
 * A CSS `box-shadow: offsetX offsetY blurRadius color` on a rounded rect.
 *
 * Delegates to [dropShadow], which is the cross-platform shadow primitive. The obvious
 * implementation — `Paint.asFrameworkPaint().setShadowLayer(...)` — cannot be used here:
 * `NativePaint` is an `expect` class, so `setShadowLayer` exists only on Android. It
 * resolves fine when compiling the Android target and then breaks the iOS build, which is
 * the kind of failure that only shows up on a Mac.
 *
 * [dropShadow] also differs from [androidx.compose.ui.draw.shadow] in the way this design
 * needs: it renders no single light source, so the shadow stays put instead of shifting
 * with the deck's position on screen.
 */
fun Modifier.drawCssShadow(
    color: Color,
    alpha: Float,
    offsetY: Dp,
    blurRadius: Dp,
    cornerRadius: Dp,
    // Every shadow in the deck is straight-down (`box-shadow: 0 Ypx Blur` in the HTML),
    // so the horizontal offset defaults out of the way.
    offsetX: Dp = 0.dp,
): Modifier = dropShadow(
    shape = RoundedCornerShape(cornerRadius),
    shadow = Shadow(
        radius = blurRadius,
        color = color,
        offset = DpOffset(offsetX, offsetY),
        alpha = alpha,
    ),
)

/**
 * Tocadiscos. Todo está trazado sobre una rejilla de 334×334 (la misma del HTML)
 * y escalado por [size], así que las posiciones son los mismos números del CSS.
 *
 * @param armRestAngle grados del brazo en reposo, sobre el descanso.
 * @param armPlayAngle grados del brazo apoyado en el disco. Más negativo = más
 *        cerca del centro del vinilo.
 * @param spinPlatter si el plato gira durante la reproducción. Sólo afecta al disco: el
 *        brazo sigue bajando y subiendo con [isPlaying], porque eso indica el estado del
 *        transporte y no es decoración.
 * @param coverArt slot para la carátula; se recorta en círculo dentro de la etiqueta.
 */
@Composable
fun Turntable(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 334.dp,
    armRestAngle: Float = 6f,
    armPlayAngle: Float = -22f,
    spinPlatter: Boolean = true,
    coverArt: (@Composable () -> Unit)? = null,
) {
    val scale = size.value / 334f
    fun u(v: Float): Dp = (v * scale).dp

    val transition = rememberInfiniteTransition(label = "turntable")

    val spin = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "platter",
    )

    val frozen = remember { mutableFloatStateOf(0f) }

    val armAngle by animateFloatAsState(
        targetValue = if (isPlaying) armPlayAngle else armRestAngle,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "tonearm",
    )

    Box(modifier.size(size)) {

        /* Plinto, textura, pozo del plato, logo y pivote: todo estático. */
        Canvas(Modifier.fillMaxSize()) { drawDeck() }

        /* Disco — la única capa que gira. */
        Box(
            Modifier
                .offset(x = u(32f), y = u(38f))
                .size(u(252f))
                .drawCssShadow(
                    color = Color.Black,
                    alpha = 0.5f,
                    offsetY = u(6f),
                    blurRadius = u(14f),
                    cornerRadius = u(126f)
                )
                .graphicsLayer {
                    // Freezing rather than resetting: the record stops where it was instead
                    // of snapping back to zero.
                    if (isPlaying && spinPlatter) frozen.floatValue = spin.value
                    rotationZ = frozen.floatValue
                }
                .clip(CircleShape),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawRecordSurface() }

            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(u(98f))
                    .clip(CircleShape)
                    .background(LabelWhite)
                    .border(u(1f), Color.White.copy(alpha = 0.22f), CircleShape)
            ) {
                coverArt?.invoke()

                Box(
                    Modifier
                        .matchParentSize()
                        .border(u(1f), Color.Black.copy(alpha = 0.06f), CircleShape)
                )
            }

            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(u(12f))
                    .clip(CircleShape)
                    .background(SpindleWhite)
                    .drawCssShadow(color = Color.Black, alpha = 0.45f, offsetY = u(1f), blurRadius = u(2f), cornerRadius = u(6f)),
            )
        }

        /* Reflejo fijo: hermano del disco en el HTML, NO rota con él. */
        Canvas(
            Modifier
                .offset(x = u(32f), y = u(38f))
                .size(u(252f)),
        ) {
            drawCircle(
                brush = cssLinearGradient(
                    angleDeg = 128f,
                    stops = arrayOf(
                        0f to Color.White.copy(alpha = 0.10f),
                        0.18f to Color.White.copy(alpha = 0.10f),
                        0.42f to Color.Transparent,
                        0.62f to Color.Transparent,
                        0.88f to Color.White.copy(alpha = 0.09f),
                    ),
                    size = this.size,
                ),
                radius = this.size.minDimension / 2f,
            )
        }

        Tonearm(armAngle = armAngle, u = ::u)

        PowerControl(
            u = ::u,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = u(22f), bottom = u(22f)),
        )

        PitchFader(
            u = ::u,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = u(22f), bottom = u(22f)),
        )
    }
}

/* ── Chasis ───────────────────────────────────────────────────────────────── */
private fun DrawScope.drawDeck() {
    val k = size.width / 334f
    fun p(v: Float) = v * k
    val corner = CornerRadius(p(20f))

    drawRoundRect(
        brush = cssLinearGradient(
            angleDeg = 158f,
            stops = arrayOf(0f to PlinthTop, 0.38f to PlinthMid, 1f to PlinthLow),
            size = size,
        ),
        cornerRadius = corner,
    )

    val clip = Path().apply {
        addRoundRect(RoundRect(Rect(Offset.Zero, size), corner))
    }
    clipPath(clip) {
        rotate(degrees = 22f) {
            var x = -size.width
            while (x < size.width * 2f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.035f),
                    start = Offset(x, -size.height),
                    end = Offset(x, size.height * 2f),
                    strokeWidth = p(1f),
                )
                drawLine(
                    color = Color.Black.copy(alpha = 0.125f),
                    start = Offset(x + p(1f), -size.height),
                    end = Offset(x + p(1f), size.height * 2f),
                    strokeWidth = p(1f),
                )
                x += p(2f)
            }
        }
    }

    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.13f),
            0.05f to Color.Transparent,
        ),
        cornerRadius = corner,
        style = Stroke(width = p(1.5f)),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.90f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.45f),
        ),
        cornerRadius = corner,
    )

    drawLogo(::p)

    val wellCenter = Offset(p(158f), p(164f))
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(0f to WellLight, 0.78f to WellMid, 1f to WellDark),
            center = Offset(p(136.6f), p(126.5f)),
            radius = p(150f),
        ),
        radius = p(134f),
        center = wellCenter,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(0.84f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)),
            center = wellCenter,
            radius = p(134f),
        ),
        radius = p(134f),
        center = wellCenter,
    )

    drawPivot(::p)
}

private fun DrawScope.drawLogo(p: (Float) -> Float) {
    val w = p(1.4f)
    drawCircle(
        color = Etch,
        radius = p(13f),
        center = Offset(p(31f), p(29f)),
        style = Stroke(width = w),
    )

    val x = p(24f)
    val y = p(22f)
    val d = p(14f)
    val r = d / 2f
    val nick = p(2f)
    val drop = Path().apply {
        moveTo(x, y + r)
        arcTo(
            rect = Rect(Offset(x, y), Size(d, d)),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 270f,
            forceMoveTo = false,
        )
        lineTo(x + nick, y + d)
        lineTo(x, y + d - nick)
        close()
    }
    drawPath(drop, Etch, style = Stroke(width = w))
}

private fun DrawScope.drawPivot(p: (Float) -> Float) {
    drawRoundRect(
        brush = Brush.horizontalGradient(
            0f to ChromeDark,
            0.5f to ChromeBright,
            1f to ChromeDark,
        ),
        topLeft = Offset(p(264f), p(6f)),
        size = Size(p(14f), p(26f)),
        cornerRadius = CornerRadius(p(4f)),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(0f to KnobLight, 0.70f to KnobMid, 1f to KnobDark),
            center = Offset(p(267f), p(39f)),
            radius = p(26f),
        ),
        radius = p(20f),
        center = Offset(p(272f), p(46f)),
    )
    drawCircle(color = PivotInner, radius = p(6f), center = Offset(p(272f), p(46f)))
}

/* ── Vinilo ───────────────────────────────────────────────────────────────── */
private fun DrawScope.drawRecordSurface() {
    val radius = size.minDimension / 2f
    val c = center

    drawCircle(RecordBase, radius = radius, center = c)

    val spacing = radius * (3.4f / 126f)
    val stroke = radius * (1f / 126f)
    var r = spacing
    while (r < radius) {
        drawCircle(GrooveLine, radius = r, center = c, style = Stroke(width = stroke))
        r += spacing
    }

    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color(0x803A3A42),
                0.22f to Color(0x803A3A42),
                0.55f to Color(0x470C0C0F),
                1f to Color(0x731C1C22),
            ),
            center = Offset(size.width * 0.38f, size.height * 0.30f),
            radius = size.width * 0.934f,
        ),
        radius = radius,
        center = c,
    )
}

/* ── Brazo ────────────────────────────────────────────────────────────────── */
@Composable
private fun Tonearm(armAngle: Float, u: (Float) -> Dp) {
    Box(
        Modifier
            .offset(x = u(269f), y = u(46f))
            .requiredSize(width = u(6f), height = u(186f))
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0f)
                rotationZ = armAngle
            },
    ) {
        Box(
            Modifier
                .offset(x = u(0.5f))
                .requiredSize(width = u(5f), height = u(150f))
                .drawCssShadow(color = Color.Black, alpha = 0.22f, offsetY = u(2f), blurRadius = u(5f), cornerRadius = u(3f))
                .clip(RoundedCornerShape(u(3f)))
                .background(
                    Brush.horizontalGradient(
                        0f to ChromeMid,
                        0.45f to ChromeLight,
                        1f to ChromeDark,
                    )
                ),
        )
        Box(
            Modifier
                .offset(x = u(-7f), y = u(150f))
                .requiredSize(width = u(20f), height = u(34f))
                .drawCssShadow(color = Color.Black, alpha = 0.28f, offsetY = u(3f), blurRadius = u(6f), cornerRadius = u(4f))
                .clip(
                    RoundedCornerShape(
                        topStart = u(4f),
                        topEnd = u(4f),
                        bottomStart = u(3f),
                        bottomEnd = u(3f),
                    )
                )
                .background(Brush.verticalGradient(listOf(Color(0xFF7C7D85), Color(0xFF4E4F57)))),
        )
        Box(
            Modifier
                .offset(x = u(1f), y = u(184f))
                .requiredSize(width = u(4f), height = u(9f))
                .background(ChromeDark),
        )
    }
}

/* ── Controles ────────────────────────────────────────────────────────────── */
@Composable
private fun PowerControl(u: (Float) -> Dp, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(u(5f)),
    ) {
        Box(
            Modifier
                .size(u(22f))
                .drawCssShadow(color = Color.Black, alpha = 0.16f, offsetY = u(1f), blurRadius = u(2f), cornerRadius = u(11f))
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF4A4B52), Color(0xFF33343A)))),
        )
        Box(
            Modifier
                .size(width = u(15f), height = u(40f))
                .drawCssShadow(color = Color.Black, alpha = 0.3f, offsetY = u(2f), blurRadius = u(4f), cornerRadius = u(8f))
                .clip(RoundedCornerShape(u(8f)))
                .background(Brush.verticalGradient(listOf(Color(0xFF585960), Color(0xFF3C3D44)))),
        )
        val caps = jetBrainsMonoFamily()
        Row(horizontalArrangement = Arrangement.spacedBy(u(10f))) {
            Text("OFF", color = CapText, fontSize = (u(7f).value).sp, fontFamily = caps)
            Text("ON", color = CapText, fontSize = (u(7f).value).sp, fontFamily = caps)
        }
    }
}

@Composable
private fun PitchFader(u: (Float) -> Dp, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier
                .size(width = u(20f), height = u(56f))
                .drawCssShadow(color = Color.Black, alpha = 0.3f, offsetY = u(2f), blurRadius = u(4f), cornerRadius = u(5f))
                .clip(RoundedCornerShape(u(5f)))
                .background(Brush.verticalGradient(listOf(Color(0xFF4A4B52), Color(0xFF2F3037)))),
        ) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = u(9f))
                    .size(width = u(14f), height = u(5f))
                    .clip(RoundedCornerShape(u(2f)))
                    .background(ChromeLight),
            )
        }
        Spacer(Modifier.width(u(5f)))
        Column(
            Modifier.height(u(52f)).padding(vertical = u(4f)),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(2) {
                Box(Modifier.size(u(4f)).clip(CircleShape).background(ChromeLight))
            }
        }
    }
}

/* ── Utilidad ─────────────────────────────────────────────────────────────── */
private fun cssLinearGradient(
    angleDeg: Float,
    stops: Array<Pair<Float, Color>>,
    size: Size,
): Brush {
    val a = (angleDeg * PI / 180f).toFloat()
    val dx = sin(a)
    val dy = -cos(a)
    val length = abs(size.width * dx) + abs(size.height * dy)
    val c = Offset(size.width / 2f, size.height / 2f)
    val half = Offset(dx * length / 2f, dy * length / 2f)
    return Brush.linearGradient(colorStops = stops, start = c - half, end = c + half)
}