package dev.gearturner.sparklauncher.core.ui

import dev.gearturner.sparklauncher.core.design.LauncherTokens
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import dev.gearturner.sparklauncher.core.apps.DotKey
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import dev.gearturner.sparklauncher.core.design.LocalSparkNotificationDotColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import dev.gearturner.sparklauncher.core.apps.dotKey
import java.util.Locale
import java.text.NumberFormat
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.gearturner.sparklauncher.core.icons.IconRepository
import dev.gearturner.sparklauncher.core.icons.IconRequest
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.IconSource

/** provided once by the activity so every icon in the tree shares one cache */
val LocalIconRepository = staticCompositionLocalOf<IconRepository> {
    error("LocalIconRepository was not provided")
}

/** how many lines an icon label may use, from settings */
val LocalLabelLines = staticCompositionLocalOf { 1 }

/** the pixel launcher's base icon size; the user's scale setting multiplies it */
val BaseIconSize: Dp = 56.dp

enum class LabelStyle {
    /** white text with a soft shadow, readable on any wallpaper */
    OnWallpaper,
    /** theme colored text for opaque surfaces like the drawer */
    OnSurface,
    Hidden,
}

@Composable
fun rememberAppIcon(key: AppKey, size: Dp): ImageBitmap? =
    rememberIcon(IconSource.App(key), size)

@Composable
fun rememberIcon(source: IconSource, size: Dp): ImageBitmap? {
    val repository = LocalIconRepository.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val generation by repository.generation.collectAsState()
    val style = LocalIconStyle.current
    val request = remember(source, sizePx, style) { IconRequest(source, sizePx, style) }
    // seeding from the cache avoids a blank frame when scrolling back to icons already rendered
    val initial = remember(request, generation) { repository.cached(request)?.asImageBitmap() }
    return produceState(initial, request, generation) {
        value = repository.load(request)?.asImageBitmap()
    }.value
}

@Composable
fun AppIcon(
    source: IconSource,
    label: String,
    iconSize: Dp,
    labelStyle: LabelStyle,
    anchor: LaunchAnchor,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandler: IconDragHandler? = null,
    showDot: Boolean = false,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    swipeUp: (() -> Unit)? = null,
    swipeDown: (() -> Unit)? = null,
    paused: Boolean = false,
    highlighted: Boolean = false,
    labelInset: Dp = 0.dp,
) {
    val bitmap = rememberIcon(source, iconSize)
    SideEffect { anchor.icon = bitmap }
    val style = LocalIconStyle.current
    // themed icons are drawn in palette colors, so extracting an accent would just return the glyph color
    val themedDots = style.themed && style.themedFallback
    // the accent only colors the notification dot, so icons without one skip the pixel scan entirely
    val accent = remember(bitmap, themedDots, showDot) { if (themedDots || !showDot) null else bitmap?.accentColor() }
    // a shortcut counts with the app it belongs to, which is whose notifications they are
    val dotKey = when (source) {
        is IconSource.App -> source.key.dotKey
        is IconSource.Shortcut -> DotKey(source.key.packageName, source.key.userSerial)
    }
    val count = if (showDot) LocalNotificationCounts.current?.get(dotKey) else null
    LauncherTile(
        label = label,
        iconSize = iconSize,
        labelStyle = labelStyle,
        anchor = anchor,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        dragHandler = dragHandler,
        dotColor = if (showDot) accent ?: fallbackDotColor() else null,
        dotCount = count,
        accessibilityActions = accessibilityActions,
        swipeUp = swipeUp,
        swipeDown = swipeDown,
        paused = paused,
        highlighted = highlighted,
        labelInset = labelInset,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                colorFilter = if (paused) PausedFilter else null,
                modifier = Modifier.size(iconSize),
            )
        } else {
            // a neutral plate keeps the grid stable while the icon loads or if it failed to render
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .background(LauncherTokens.PlaceholderColor, rememberIconShape()),
            )
        }
    }
}

/**
 * the shared shape of everything on home: an icon area with a label, tap, long press, and drag.
 * apps draw a bitmap in it and folders draw a preview of their contents.
 */
@Composable
fun LauncherTile(
    label: String,
    iconSize: Dp,
    labelStyle: LabelStyle,
    anchor: LaunchAnchor,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandler: IconDragHandler? = null,
    dotColor: Color? = null,
    dotCount: Int? = null,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    swipeUp: (() -> Unit)? = null,
    swipeDown: (() -> Unit)? = null,
    paused: Boolean = false,
    highlighted: Boolean = false,
    labelInset: Dp = 0.dp,
    icon: @Composable () -> Unit,
) {
    // with counts on, the spoken state says how many, the way the badge shows it
    val notificationState = if (dotCount != null) {
        pluralStringResource(R.plurals.ui_notification_count, dotCount, dotCount)
    } else {
        stringResource(R.string.ui_has_notifications)
    }
    val badge = rememberDotBadge(iconSize, dotCount)
    val pausedState = stringResource(R.string.ui_paused)
    val haloColor = LauncherTokens.TopHitHaloColor
    val haloShape = rememberIconShape()
    val haptics = LocalHapticFeedback.current
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Column(
        modifier = modifier
            .onGloballyPositioned { coordinates = it }
            .iconGestures(
                coordinates = { coordinates },
                iconBounds = { anchor.boundsInRoot() },
                haptics = haptics,
                onClick = onClick,
                onLongClick = onLongClick,
                dragHandler = dragHandler,
                swipeUp = swipeUp,
                swipeDown = swipeDown,
            )
            // the custom detector replaces clickable, so tap and long press are restated for talkback
            // one talkback stop per tile: the icon and its label are read together, and a tile whose
            // label is hidden, such as in the dock, still says its name
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (labelStyle == LabelStyle.Hidden) contentDescription = label
                // a paused app says so first, since that is why tapping it will not open it
                val states = listOfNotNull(pausedState.takeIf { paused }, notificationState.takeIf { dotColor != null })
                if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
                if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
                onClick(label = label) {
                    onClick()
                    true
                }
                onLongClick {
                    onLongClick()
                    true
                }
            }
            .padding(TilePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // the anchor sits on the icon itself so the reported source bounds cover the icon, not the label
        Box(
            modifier = Modifier
                .size(iconSize)
                .launchAnchor(anchor)
                // drawn ahead of the layer below, whose alpha would otherwise clip it to the icon's bounds
                .then(if (highlighted) Modifier.topHitHalo(haloColor, haloShape, anchor, paused) else Modifier)
                .graphicsLayer { alpha = if (anchor.hidden) 0f else if (paused) LauncherTokens.PausedAlpha else 1f },
            contentAlignment = Alignment.Center,
        ) {
            // the icon is cut away around the dot so wallpaper shows through, like the pixel badge
            val hole by animateFloatAsState(if (dotColor != null) 1f else 0f, label = "dotKnockout")
            Box(
                modifier = Modifier
                    .size(iconSize)
                    // only the icon graphic hides under the floating copy while an app closes, so the
                    // badge beside it stays up and shows through the hole the copy cuts for it
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = if (anchor.coveredByFloatingIcon) 0f else 1f
                    }
                    .drawWithContent {
                        drawContent()
                        // cut to the badge's own shape, a circle for a dot and a pill for a count,
                        // growing out from the badge's center the way the dot's circle did
                        val cut = knockoutHole(
                            iconWidth = size.width,
                            badgeWidth = badge.widthPx(size.width),
                            badgeHeight = badge.heightPx(size.width),
                            gap = KNOCKOUT_GAP.toPx(),
                            progress = hole,
                        )
                        anchor.knockout = cut
                        if (cut != null) {
                            drawRoundRect(
                                color = Color.Black,
                                topLeft = Offset(cut.left * size.width, cut.top * size.width),
                                size = Size((cut.right - cut.left) * size.width, (cut.bottom - cut.top) * size.width),
                                cornerRadius = CornerRadius(cut.cornerRadius * size.width),
                                blendMode = BlendMode.Clear,
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            NotificationDot(dotColor, badge, Modifier.align(Alignment.TopEnd))
        }
        if (labelStyle != LabelStyle.Hidden) {
            Spacer(modifier = Modifier.height(6.dp))
            // the label travels with the dragged copy, so it leaves the source spot along with the icon
            // [labelInset] keeps a long label short of the tile's edge, so the widest one can end on a line the layout chose
            Box(
                modifier = Modifier
                    .padding(horizontal = labelInset)
                    .graphicsLayer { alpha = if (anchor.hidden) 0f else if (paused) LauncherTokens.PausedAlpha else 1f },
            ) {
                IconLabel(label, labelStyle)
            }
        }
    }
}

/**
 * a label on the wallpaper is drawn twice, the way the pixel launcher does it: a wide, soft ambient
 * shadow under a tight key shadow. one shadow alone either smears or vanishes on bright wallpapers.
 */
@Composable
internal fun IconLabel(label: String, style: LabelStyle) {
    val base = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
    val lines = LocalLabelLines.current
    if (style != LabelStyle.OnWallpaper) {
        Text(
            text = label,
            style = base.copy(color = MaterialTheme.colorScheme.onSurface),
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        return
    }
    val density = LocalDensity.current
    val ambient = with(density) {
        Shadow(color = Color.Black.copy(alpha = AMBIENT_SHADOW_ALPHA), offset = Offset.Zero, blurRadius = 4.dp.toPx())
    }
    val key = with(density) {
        Shadow(color = Color.Black.copy(alpha = KEY_SHADOW_ALPHA), offset = Offset(0f, 0.75.dp.toPx()), blurRadius = 1.5.dp.toPx())
    }
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = label,
            // both layers share the weight so their glyphs sit exactly on top of each other
            style = base.copy(color = Color.White, shadow = ambient, fontWeight = FontWeight.Medium),
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            style = base.copy(color = Color.White, shadow = key, fontWeight = FontWeight.Medium),
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * the size of an icon's notification badge: the pixel dot, or with a count, a pill as tall as the dot
 * (never shorter than a readable line) and as wide as its number needs, never narrower than it is tall
 */
@Immutable
internal class DotBadge(val text: String?, private val iconSizePx: Float, private val textWidthPx: Float, private val textHeightPx: Float, private val minHeightPx: Float, private val paddingPx: Float) {
    fun heightPx(iconWidth: Float = iconSizePx): Float {
        val dot = iconWidth * DOT_FRACTION
        return if (text == null) dot else maxOf(dot, minHeightPx, textHeightPx)
    }

    fun widthPx(iconWidth: Float = iconSizePx): Float {
        val height = heightPx(iconWidth)
        return if (text == null) height else maxOf(height, textWidthPx + paddingPx * 2)
    }
}

@Composable
private fun rememberDotBadge(iconSize: Dp, count: Int?): DotBadge {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = countTextStyle()
    val text = count?.let(::notificationCountText)
    return remember(text, iconSize, density, style) {
        val measured = text?.let { measurer.measure(it, style, maxLines = 1) }
        with(density) {
            DotBadge(
                text = text,
                iconSizePx = iconSize.toPx(),
                textWidthPx = measured?.size?.width?.toFloat() ?: 0f,
                textHeightPx = measured?.size?.height?.toFloat() ?: 0f,
                minHeightPx = LauncherTokens.NotificationCountMinHeight.toPx(),
                paddingPx = LauncherTokens.NotificationCountPadding.toPx(),
            )
        }
    }
}

/** what a count badge reads: the number in the user's digits, stopping at 99+ so the pill stays small */
internal fun notificationCountText(count: Int, locale: Locale = Locale.getDefault()): String {
    val format = NumberFormat.getIntegerInstance(locale)
    return if (count > MAX_SHOWN_COUNT) format.format(MAX_SHOWN_COUNT) + "+" else format.format(count)
}

/** a badge's number, measured and drawn in the same style so the pill fits it exactly */
@Composable
private fun countTextStyle(): TextStyle = MaterialTheme.typography.labelSmall.copy(fontSize = LauncherTokens.NotificationCountTextSize)

/** black or white, whichever reads better on the badge's color, like the pixel's number badges */
internal fun countTextColor(badge: Color): Color = if (badge.luminance() > COUNT_TEXT_LUMINANCE_SPLIT) Color.Black else Color.White

/**
 * the pixel style dot at an icon's top right corner, or with a count the pill that holds it. it keeps
 * its last color while fading out, so it does not flash to another color as it disappears.
 */
@Composable
private fun NotificationDot(color: Color?, badge: DotBadge, modifier: Modifier) {
    var lastColor by remember { mutableStateOf(color ?: Color.Transparent) }
    if (color != null) lastColor = color
    val density = LocalDensity.current
    AnimatedVisibility(
        visible = color != null,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(with(density) { badge.widthPx().toDp() }, with(density) { badge.heightPx().toDp() })
                .graphicsLayer {
                    shadowElevation = 2.dp.toPx()
                    shape = CircleShape
                    clip = true
                }
                .background(lastColor, CircleShape),
        ) {
            badge.text?.let { count ->
                Text(
                    text = count,
                    style = countTextStyle(),
                    color = countTextColor(lastColor),
                    maxLines = 1,
                )
            }
        }
    }
}

/** the dot color for tiles with no color of their own, such as folders and themed icons */
@Composable
fun fallbackDotColor(): Color = LocalSparkNotificationDotColor.current

/** apps with a notification dot, by package and profile; empty while dots are off or access is missing */
val LocalNotificationDots = compositionLocalOf<Set<DotKey>> { emptySet() }

/** how many notifications each app has, or null while counts are off and badges stay plain dots */
val LocalNotificationCounts = compositionLocalOf<Map<DotKey, Int>?> { null }

private const val DOT_FRACTION = 0.27f
private const val MAX_SHOWN_COUNT = 99
// the material guidance split: lighter colors take dark text
private const val COUNT_TEXT_LUMINANCE_SPLIT = 0.5f
private val KNOCKOUT_GAP = 3.dp
private const val AMBIENT_SHADOW_ALPHA = 0.6f
private const val KEY_SHADOW_ALPHA = 0.85f

// greys a paused app out while keeping its shape and contrast, so it is still recognizable
private val PausedFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(LauncherTokens.PausedIconSaturation) })

/**
 * a solid halo in the icon's own shape, reaching [LauncherTokens.TopHitHaloSpread] past it on every
 * side, so it marks the icon alone and no label can cover it. it fades with the icon it surrounds.
 */
private fun Modifier.topHitHalo(color: Color, shape: Shape, anchor: LaunchAnchor, paused: Boolean): Modifier = drawBehind {
    val alpha = if (anchor.hidden || anchor.coveredByFloatingIcon) 0f else if (paused) LauncherTokens.PausedAlpha else 1f
    if (alpha == 0f) return@drawBehind
    val spread = LauncherTokens.TopHitHaloSpread.toPx()
    val outline = shape.createOutline(Size(size.width + spread * 2f, size.height + spread * 2f), layoutDirection, this)
    translate(-spread, -spread) { drawOutline(outline, color, alpha = alpha) }
}

/** the room a tile keeps around its icon and label on every side */
val TilePadding: Dp = 4.dp
