package dev.gearturner.sparklauncher.feature.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import java.text.Normalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** one letter of the fast scroller and the position, among the listed apps, of the first app under it */
internal data class FastScrollSection(val letter: String, val firstIndex: Int)

/**
 * the letter an app files under: its first character without accents, uppercased, so "Écran" sits
 * with "E" the way the collator already sorts it. digits and symbols share [OTHER_SECTION]; other
 * scripts keep their own first character.
 */
internal fun sectionLetter(label: String): String {
    val first = label.trim().firstOrNull() ?: return OTHER_SECTION
    if (!first.isLetter()) return OTHER_SECTION
    val bare = Normalizer.normalize(first.toString(), Normalizer.Form.NFD).firstOrNull { it.isLetter() } ?: first
    return bare.uppercase()
}

/**
 * the sections of an already sorted list, each starting at its first app. a letter that shows up
 * again later, as a collator can do across scripts, is not repeated, so the strip never lists it twice.
 */
internal fun fastScrollSections(labels: List<String>): List<FastScrollSection> {
    val seen = HashSet<String>()
    return labels.mapIndexedNotNull { index, label ->
        val letter = sectionLetter(label)
        if (seen.add(letter)) FastScrollSection(letter, index) else null
    }
}

/** which section a finger at [fraction] of the strip's height points at, with every letter given an equal share */
internal fun sectionAt(fraction: Float, count: Int): Int =
    (fraction.coerceIn(0f, 1f) * count).toInt().coerceAtMost(count - 1).coerceAtLeast(0)

private const val OTHER_SECTION = "#"

/**
 * where the apps start in the drawer grid, below the rows that lead a tab. the grid writes it each
 * time it lays out its items and the scroller reads it when touched, long after, so it is a plain
 * field rather than state that would make the grid recompose itself.
 */
internal class AppStart {
    var index = 0
}

/**
 * a letter strip along the drawer's end edge, as wide as the drawer inset so it never covers an icon
 * or label. touching it shows every letter and a bubble with the one under the finger, and jumps the
 * grid to that letter's first app. when untouched it only shows a thumb while the grid scrolls.
 * [appStart] holds the grid index of the first app, after the rows leading the tab.
 */
@Composable
internal fun DrawerFastScroller(
    sections: List<FastScrollSection>,
    gridState: LazyGridState,
    appStart: AppStart,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestSections by rememberUpdatedState(sections)
    var touching by remember { mutableStateOf(false) }
    var current by remember { mutableIntStateOf(0) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    var stripHeight by remember { mutableIntStateOf(0) }

    // the thumb shows while the list moves and fades a moment after it stops
    var thumbShown by remember { mutableStateOf(false) }
    LaunchedEffect(gridState.isScrollInProgress) {
        if (gridState.isScrollInProgress) {
            thumbShown = true
        } else {
            delay(LauncherTokens.FastScrollerFadeDelayMs)
            thumbShown = false
        }
    }
    // every fade here runs on the theme's effects springs, so the scroller eases like the rest of the launcher
    val motion = MaterialTheme.motionScheme
    val thumbAlpha by animateFloatAsState(
        targetValue = if (thumbShown && !touching) 1f else 0f,
        animationSpec = motion.defaultEffectsSpec(),
        label = "fast_scroll_thumb",
    )
    val progress by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val scrollable = info.totalItemsCount - info.visibleItemsInfo.size
            if (scrollable <= 0) 0f else (gridState.firstVisibleItemIndex.toFloat() / scrollable).coerceIn(0f, 1f)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val thumbHeightPx = with(density) { LauncherTokens.FastScrollerThumbHeight.toPx() }
        val bubblePx = with(density) { LauncherTokens.FastScrollerBubbleSize.toPx() }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(LauncherTokens.DrawerInset)
                .fillMaxHeight()
                .onSizeChanged { stripHeight = it.height }
                // talkback moves through the list on its own, so the strip adds no stop of its own
                .clearAndSetSemantics {}
                .pointerInput(Unit) {
                    fun jumpTo(y: Float) {
                        val all = latestSections
                        if (all.isEmpty() || size.height == 0) return
                        fingerY = y.coerceIn(0f, size.height.toFloat())
                        val index = sectionAt(fingerY / size.height, all.size)
                        if (index != current || !touching) {
                            if (index != current) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            current = index
                            scope.launch { gridState.scrollToItem(appStart.index + all[index].firstIndex) }
                        }
                    }
                    awaitEachGesture {
                        // every change is consumed, so the pager and the drawer's close gesture never see this drag
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        jumpTo(down.position.y)
                        touching = true
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                jumpTo(change.position.y)
                            }
                        } finally {
                            touching = false
                        }
                    }
                },
        ) {
            // the thumb fades out as the letters fade in, so one hands off to the other instead of swapping
            AnimatedVisibility(
                visible = touching,
                enter = fadeIn(motion.fastEffectsSpec()),
                exit = fadeOut(motion.defaultEffectsSpec()),
                modifier = Modifier.fillMaxSize(),
            ) {
                LetterColumn(sections, current, stripHeight)
            }
            if (thumbAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, ((stripHeight - thumbHeightPx).coerceAtLeast(0f) * progress).roundToInt()) }
                        .alpha(thumbAlpha)
                        .size(LauncherTokens.FastScrollerThumbWidth, LauncherTokens.FastScrollerThumbHeight)
                        .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
            }
        }
        val maxTop = (constraints.maxHeight - bubblePx).coerceAtLeast(0f)
        // the bubble grows from its own center as it fades in, and keeps its last letter while it fades out
        AnimatedVisibility(
            visible = touching && sections.isNotEmpty(),
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = LauncherTokens.FastScrollerBubbleEnterScale),
            exit = fadeOut(motion.defaultEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = LauncherTokens.FastScrollerBubbleEnterScale),
            modifier = Modifier
                .align(Alignment.TopEnd)
                // beside the finger toward the middle of the sheet, never past the grid's top or bottom
                .padding(end = LauncherTokens.DrawerInset + LauncherTokens.FastScrollerBubbleGap)
                .offset { IntOffset(0, (fingerY - bubblePx / 2f).coerceIn(0f, maxTop).roundToInt()) },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(LauncherTokens.FastScrollerBubbleSize)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .clearAndSetSemantics {},
            ) {
                Text(
                    text = sections.getOrNull(current)?.letter.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

/** every section's letter, spread over the strip so each sits where a finger would pick it */
@Composable
private fun LetterColumn(sections: List<FastScrollSection>, current: Int, stripHeight: Int) {
    if (sections.isEmpty() || stripHeight == 0) return
    val share = stripHeight.toFloat() / sections.size
    val density = LocalDensity.current
    val lineHeightPx = with(density) { MaterialTheme.typography.labelSmall.lineHeight.toPx() }
    // a crowded strip shows every other letter so they never overlap; the bubble still names each one
    val step = if (share < lineHeightPx) ((lineHeightPx / share).toInt() + 1) else 1
    Box(modifier = Modifier.fillMaxSize()) {
        sections.forEachIndexed { index, section ->
            if (index % step != 0 && index != current) return@forEachIndexed
            Text(
                text = section.letter,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                color = if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, (share * (index + 0.5f) - lineHeightPx / 2f).roundToInt()) },
            )
        }
    }
}
