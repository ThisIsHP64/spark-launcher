package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** sparks flying out from the center as [progress] goes from 0 to 1; nothing shows at either end */
@Composable
internal fun SparkBurst(progress: () -> Float, modifier: Modifier = Modifier) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
    Canvas(modifier = modifier) {
        val t = progress()
        if (t <= 0f || t >= 1f) return@Canvas
        val reach = size.minDimension / 2f
        repeat(SPARKS) { index ->
            // every other spark stays shorter, so the ring reads as a burst rather than a wheel
            val far = if (index % 2 == 0) 1f else 0.88f
            val angle = 2 * PI * index / SPARKS
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            // the tail leaves later than the tip, so each spark stretches and then burns out
            val tip = reach * far * (START + (1 - START) * t)
            val tail = reach * far * (START + (1 - START) * t * t)
            drawLine(
                color = colors[index % colors.size],
                start = center + direction * tail,
                end = center + direction * tip,
                strokeWidth = SparkStroke.toPx() * (1f - t * 0.6f),
                cap = StrokeCap.Round,
                alpha = 1f - t * t,
            )
        }
    }
}

/**
 * the picture at the top of the first and last pages: [content] springs up on a slowly turning
 * expressive shape and lets off a burst of sparks as it lands
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SparkHero(size: Dp = 280.dp, content: @Composable () -> Unit) {
    val entrance = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { entrance.animateTo(1f, spring) }
    LaunchedEffect(Unit) { burst.animateTo(1f, tween(BURST_MS, delayMillis = BURST_DELAY_MS, easing = FastOutSlowInEasing)) }
    val turn by rememberInfiniteTransition(label = "hero").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(TURN_MS, easing = LinearEasing)),
        label = "turn",
    )
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        SparkBurst({ burst.value }, Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .size(size * 0.6f)
                .graphicsLayer {
                    scaleX = entrance.value
                    scaleY = entrance.value
                    rotationZ = turn
                }
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie12Sided.toShape()),
        )
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = entrance.value
                scaleY = entrance.value
                rotationZ = (1f - entrance.value) * -START_TILT
            },
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

private const val SPARKS = 16

// sparks begin at the edge of the shape they fly out from
private const val START = 0.6f
private const val START_TILT = 60f
private const val BURST_MS = 900
private const val BURST_DELAY_MS = 180
private const val TURN_MS = 40_000
private val SparkStroke = 6.dp
