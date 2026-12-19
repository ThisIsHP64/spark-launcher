package dev.gearturner.sparklauncher.feature.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.floor

private val DotSize = 6.dp
private val DotGap = 6.dp
private const val TrackAlpha = 0.45f

/**
 * the span the pill covers, as dot indices, at a pager [position] across [pageCount] pages.
 * like the drawer's profile toggle, the leading edge reaches the next dot during the first half
 * of a swipe and the trailing edge catches up during the second, so halfway it covers both dots.
 */
internal fun indicatorSpan(position: Float, pageCount: Int): Pair<Float, Float> {
    if (pageCount <= 1) return 0f to 0f
    val p = position.coerceIn(0f, (pageCount - 1).toFloat())
    // the last page counts as the end of the final pair, so the pill rests there instead of overrunning
    val from = floor(p).toInt().coerceAtMost(pageCount - 2)
    val f = p - from
    val start = from + (f * 2f - 1f).coerceIn(0f, 1f)
    val end = from + (f * 2f).coerceIn(0f, 1f)
    return start to end
}

/** home's indicator, white so it shows on any wallpaper */
@Composable
internal fun PageIndicator(pagerState: PagerState) {
    // read lazily so swiping redraws the pill without recomposing the home screen every frame
    PageIndicator(
        pageCount = pagerState.pageCount,
        currentPage = pagerState.currentPage,
        position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
        active = Color.White,
        track = Color.White.copy(alpha = TrackAlpha),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}

/**
 * dots with a pill that stretches toward the next page as it swipes, shared by home and folders so
 * paging reads the same in both. [position] is read while drawing, so a swipe only redraws it.
 */
@Composable
internal fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    position: () -> Float,
    active: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return
    val description = stringResource(R.string.workspace_page_indicator, currentPage + 1, pageCount)
    Box(
        modifier = modifier
            .height(DotSize)
            .semantics { contentDescription = description }
            .drawBehind {
                val count = pageCount
                val dot = DotSize.toPx()
                val pitch = dot + DotGap.toPx()
                val left = (size.width - (count * dot + (count - 1) * DotGap.toPx())) / 2f
                val corner = CornerRadius(dot / 2f)
                // positions are worked out left to right, then mirrored so the pill follows the pager in rtl
                val rtl = layoutDirection == LayoutDirection.Rtl
                fun x(l: Float, r: Float) = if (rtl) size.width - r else l
                repeat(count) { i ->
                    val l = left + i * pitch
                    drawRoundRect(track, Offset(x(l, l + dot), 0f), Size(dot, dot), corner)
                }
                val (start, end) = indicatorSpan(position(), count)
                val l = left + start * pitch
                val r = left + end * pitch + dot
                drawRoundRect(active, Offset(x(l, r), 0f), Size(r - l, dot), corner)
            },
    )
}
