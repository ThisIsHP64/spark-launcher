package dev.gearturner.sparklauncher.feature.onboarding

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.SparkSymbols
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.sin

/** runs from 0 to 1 over and over, or rests at [still] when system animations are off */
@Composable
internal fun rememberLoop(durationMs: Int, still: Float): State<Float> {
    val loop = remember { Animatable(0f) }
    LaunchedEffect(durationMs, still) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            loop.snapTo(still)
            return@LaunchedEffect
        }
        while (true) {
            loop.snapTo(0f)
            loop.animateTo(1f, tween(durationMs, easing = LinearEasing))
        }
    }
    return loop.asState()
}

/** a patch of home where one app after another gets a dot, or with [counts] its number of notifications */
@Composable
internal fun DotsArt(counts: Boolean) {
    val loop = rememberLoop(DOTS_MS, still = 0.8f)
    val colors = sketchColors()
    val dot = MaterialTheme.colorScheme.error
    // flipping the switch grows the dots already showing into numbers, and back
    val numbered by animateFloatAsState(if (counts) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "counts")
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onError)
    val numbers = remember(measurer, style) {
        DOTTED.mapValues { measurer.measure(NumberFormat.getIntegerInstance().format(it.value.count), style) }
    }
    Canvas(
        modifier = Modifier
            .size(width = 280.dp, height = 210.dp)
            .clip(RoundedCornerShape(36.dp)),
    ) {
        drawRect(colors.wallpaper)
        val cell = size.width / COLUMNS
        val radius = cell * ICON_RADIUS
        repeat(DOT_ROWS * COLUMNS) { index ->
            val row = index / COLUMNS
            val at = Offset(cell * (index % COLUMNS + 0.5f), size.height * (row + 0.5f) / DOT_ROWS)
            drawCircle(colors.icons[(row * 2 + index % COLUMNS) % colors.icons.size], radius, at)
            val pop = DOTTED[index]?.let { dotSize(loop.value, it.start) } ?: 0f
            if (pop > 0f) {
                val corner = at + Offset(radius, -radius) * 0.72f
                // a gap of wallpaper keeps the dot apart from its icon, as on home
                val gap = radius * 0.14f * pop
                val number = numbers.getValue(index)
                val plain = radius * 0.68f
                val tall = number.size.height + 2.dp.toPx()
                val wide = maxOf(tall, number.size.width + 9.dp.toPx())
                val pill = Size(plain + (wide - plain) * numbered, plain + (tall - plain) * numbered) * pop
                drawPill(colors.wallpaper, corner, Size(pill.width + gap * 2f, pill.height + gap * 2f))
                drawPill(dot, corner, pill)
                val textAlpha = numbered.coerceIn(0f, 1f)
                if (textAlpha > 0f) {
                    scale(pop * numbered, pivot = corner) {
                        drawText(number, topLeft = corner - Offset(number.size.width / 2f, number.size.height / 2f), alpha = textAlpha)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPill(color: Color, center: Offset, size: Size) =
    drawRoundRect(color, center - Offset(size.width / 2f, size.height / 2f), size, CornerRadius(size.minDimension / 2f))

/** a dot landing at [start] of the loop, a little too large for a moment, and leaving with the others */
private fun dotSize(t: Float, start: Float): Float {
    val landing = span(t, start, start + 0.08f)
    return (landing + 0.35f * sin(PI.toFloat() * landing)) * (1f - ease(span(t, 0.9f, 0.98f)))
}

/** a name typing itself into search while the people it could be narrow down */
@Composable
internal fun ContactsArt() {
    val loop = rememberLoop(CONTACTS_MS, still = 0.5f)
    val typed by remember { derivedStateOf { typedQuery(loop.value) } }
    val matches = matchingNames(typed)
    val colors = sketchColors()
    Column(
        // the bar's radius plus its inset, so the corners are concentric as in the drawer
        modifier = Modifier
            .size(width = 280.dp, height = 224.dp)
            .background(colors.sheet, RoundedCornerShape(BarHeight / 2 + BarInset))
            .padding(BarInset),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .background(colors.searchBar, CircleShape)
                .padding(horizontal = 16.dp),
        ) {
            Icon(SparkSymbols.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(typed, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.width(1.dp))
            Box(
                Modifier
                    .size(width = 2.dp, height = 22.dp)
                    .background(colors.dock),
            )
        }
        Spacer(Modifier.height(BarInset))
        val motion = MaterialTheme.motionScheme
        NAMES.forEachIndexed { index, name ->
            AnimatedVisibility(
                visible = name in matches,
                enter = expandVertically(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                PersonRow(
                    name = name,
                    top = if (name == matches.firstOrNull()) 16.dp else 4.dp,
                    bottom = if (name == matches.lastOrNull()) 16.dp else 4.dp,
                    colors = colors,
                    avatar = colors.icons[index % colors.icons.size],
                )
            }
        }
    }
}

@Composable
private fun PersonRow(name: String, top: Dp, bottom: Dp, colors: SketchColors, avatar: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(bottom = 2.dp)
            .fillMaxWidth()
            .height(44.dp)
            .background(colors.searchBar, RoundedCornerShape(top, top, bottom, bottom))
            .padding(horizontal = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .background(avatar, CircleShape),
        ) {
            Icon(SparkSymbols.Person, contentDescription = null, tint = colors.searchBar, modifier = Modifier.size(18.dp))
        }
        Text(name, style = MaterialTheme.typography.bodyMedium)
    }
}

/** how much of the name has been typed [t] of the way through the loop */
internal fun typedQuery(t: Float): String = if (t >= CLEARED_AT) "" else QUERY.take(TYPED_AT.count { t >= it })

/** search shows nothing until there is something to look for */
internal fun matchingNames(query: String): List<String> =
    if (query.isEmpty()) emptyList() else NAMES.filter { it.contains(query, ignoreCase = true) }

/** the two things the service is for, one after the other: the screen locking, then recent apps */
@Composable
internal fun ServiceArt() {
    val loop = rememberLoop(SERVICE_MS, still = 0.3f)
    val colors = sketchColors()
    val scrim = MaterialTheme.colorScheme.scrim
    Box(contentAlignment = Alignment.Center, modifier = Modifier.phoneFrame(ServicePhone, colors)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(colors.wallpaper)
            drawHome(colors)
            drawRecents(colors, recentsShown(loop.value))
            drawRect(scrim, alpha = 0.88f * lockShown(loop.value))
        }
        Icon(
            SparkSymbols.Lock,
            contentDescription = null,
            // the scrim is black in both themes
            tint = Color.White,
            modifier = Modifier
                .size(44.dp)
                .graphicsLayer {
                    val shown = lockShown(loop.value)
                    alpha = shown
                    scaleX = 0.7f + 0.3f * shown
                    scaleY = 0.7f + 0.3f * shown
                },
        )
    }
}

private fun lockShown(t: Float): Float = ease(span(t, 0.1f, 0.18f)) * (1f - ease(span(t, 0.4f, 0.48f)))

private fun recentsShown(t: Float): Float = ease(span(t, 0.56f, 0.66f)) * (1f - ease(span(t, 0.9f, 1f)))

/** three apps side by side, rising into place over a dimmed home */
private fun DrawScope.drawRecents(colors: SketchColors, shown: Float) {
    if (shown <= 0f) return
    drawRect(colors.sheet, alpha = shown)
    val card = Size(size.width * 0.62f, size.height * 0.56f)
    val corner = CornerRadius(size.width * 0.08f)
    val y = (size.height - card.height) / 2f + size.height * 0.25f * (1f - shown)
    val icon = size.width * 0.06f
    for (side in -1..1) {
        val x = (size.width - card.width) / 2f + side * (card.width + size.width * 0.06f)
        drawRoundRect(colors.card, Offset(x, y), card, corner, alpha = shown)
        drawCircle(colors.icons[side + 1], icon, Offset(x + card.width / 2f, y - icon * 1.6f), alpha = shown)
        repeat(4) { line ->
            val bar = Size(card.width * (if (line % 2 == 0) 0.7f else 0.5f), size.height * 0.018f)
            val at = Offset(x + card.width * 0.12f, y + card.height * (0.14f + 0.13f * line))
            drawRoundRect(colors.line, at, bar, CornerRadius(bar.height / 2f), alpha = shown)
        }
    }
}

private const val DOTS_MS = 4_000
private const val DOT_ROWS = 3

private class SampleDot(val start: Float, val count: Int)

// which icons get a dot, counted along the rows, when in the loop each lands, and the number it would show
private val DOTTED = mapOf(5 to SampleDot(0.12f, 3), 3 to SampleDot(0.3f, 12), 8 to SampleDot(0.46f, 1))

private const val CONTACTS_MS = 5_000
private const val QUERY = "ali"
private const val CLEARED_AT = 0.92f
private val TYPED_AT = listOf(0.12f, 0.34f, 0.58f)
private val NAMES = listOf("Alex", "Alina", "Sam")
private val BarHeight = 48.dp
private val BarInset = 12.dp

private const val SERVICE_MS = 5_600
private val ServicePhone = 260.dp
