package dev.practicejournal.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.practicejournal.theme.AppTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val RAYS_TAG = "lotus_rays"

/** How far the rays have grown in, from 0 to 1, so tests can tell where an animation is. */
internal val RaysProgress = SemanticsPropertyKey<Float>("RaysProgress")

/**
 * Short gold rays fanning out above a [LotusIcon] of the same size, for a lotus day that kept
 * every vow too. Draw it over the lotus, in the same box. [progress] runs from 0 (nothing) to 1
 * (settled): the rays grow outward from the lotus and fade in.
 */
@Composable
fun Rays(modifier: Modifier = Modifier, progress: Float = 1f) {
    val color = AppTheme.colors.lotusRays
    Canvas(modifier.testTag(RAYS_TAG).semantics { this[RaysProgress] = progress }) {
        // Drawn in the lotus's 100 × 100 box, scaled to the icon's size.
        // Small marks, such as a calendar cell's, keep the rays thick enough to see.
        val width = maxOf(RAY_WIDTH, MinRayWidth.toPx() * BOX / size.width)
        scale(size.width / BOX, size.height / BOX, pivot = Offset.Zero) {
            val grown = 1f - (1f - progress) * (1f - progress)
            repeat(RAY_COUNT) { i ->
                val angle = (FIRST_ANGLE + (LAST_ANGLE - FIRST_ANGLE) * i / (RAY_COUNT - 1)) * PI / 180
                // Every other ray is longer, so the fan reads as light rather than a comb.
                val length = (if (i % 2 == 0) LONG_RAY else SHORT_RAY) * grown
                val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                val start = Centre + direction * INNER_RADIUS
                drawLine(
                    color,
                    start,
                    start + direction * length,
                    strokeWidth = width,
                    cap = StrokeCap.Round,
                    alpha = progress,
                )
            }
        }
    }
}

/**
 * [Rays] that grow in for a [play] number above 0, after [startAfter] says the way is clear (it
 * suspends until then, such as until a sparkle ends), then call [onShown] with it so it's never
 * played again. Settled rays show while [play] is 0. With Android's "remove animations" on,
 * Compose jumps straight to the settled rays.
 */
@Composable
fun AnimatedRays(
    play: Int,
    modifier: Modifier = Modifier,
    startAfter: suspend () -> Unit = {},
    onShown: (Int) -> Unit = {},
) {
    val time = remember { Animatable(if (play > 0) 0f else 1f) }
    val shown by rememberUpdatedState(onShown)
    LaunchedEffect(play) {
        if (play > 0) {
            time.snapTo(0f)
            startAfter()
            time.animateTo(1f, tween(RAYS_MS, easing = FastOutSlowInEasing))
            shown(play)
        }
    }
    Rays(modifier, progress = time.value)
}

private const val BOX = 100f
private const val RAYS_MS = 900
private const val RAY_COUNT = 7
private const val FIRST_ANGLE = -150.0
private const val LAST_ANGLE = -30.0
private const val INNER_RADIUS = 40f
private const val LONG_RAY = 12f
private const val SHORT_RAY = 8f
private const val RAY_WIDTH = 3f

private val MinRayWidth = 1.5.dp

/** The rays spread from just above the leaf, under the lotus's middle. */
private val Centre = Offset(50f, 62f)
