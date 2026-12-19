package dev.gearturner.sparklauncher.core.ui

import dev.gearturner.sparklauncher.core.design.SparkSymbols
import android.graphics.Rect as AndroidRect
import androidx.compose.ui.platform.LocalView

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import dev.gearturner.sparklauncher.core.design.LauncherTokens

import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MenuItemColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import dev.gearturner.sparklauncher.core.design.MenuActions
import dev.gearturner.sparklauncher.core.design.MenuColors
import dev.gearturner.sparklauncher.core.design.MenuDestructive
import dev.gearturner.sparklauncher.core.design.MenuRowGap
import dev.gearturner.sparklauncher.core.design.MenuRowHeight
import dev.gearturner.sparklauncher.core.design.groupShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import dev.gearturner.sparklauncher.core.design.SparkTokens
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.model.AppKey
import dev.gearturner.sparklauncher.core.model.AppShortcut
import dev.gearturner.sparklauncher.core.model.IconSource

/** which section of a menu an action sits in; destructive actions get their own, error colored group */
enum class MenuGroup { Primary, Destructive }

@Immutable
data class MenuAction(
    val label: String,
    val icon: ImageVector,
    val group: MenuGroup = MenuGroup.Primary,
    val onClick: () -> Unit,
)

/** one row of a menu, either an app shortcut or an action */
internal sealed interface MenuEntry {
    data class Shortcut(val shortcut: AppShortcut) : MenuEntry
    data class Action(val action: MenuAction) : MenuEntry
}

/**
 * splits a menu into its visual groups: shortcuts, then everyday actions, then destructive ones.
 * empty groups are dropped so the rounded group shapes are computed from what is actually shown.
 */
internal fun groupMenu(shortcuts: List<AppShortcut>, actions: List<MenuAction>): List<List<MenuEntry>> =
    listOf(
        shortcuts.map(MenuEntry::Shortcut),
        actions.filter { it.group == MenuGroup.Primary }.map(MenuEntry::Action),
        actions.filter { it.group == MenuGroup.Destructive }.map(MenuEntry::Action),
    ).filter { it.isNotEmpty() }

/**
 * the long press menu shared by home, drawer, folders, widgets, and empty space, in the grouped
 * material 3 expressive style. shortcuts load when the menu opens because apps change them often
 * and the query is cheap.
 */
@Composable
fun ItemMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: List<MenuAction>,
    owner: AppKey? = null,
    loadShortcuts: (suspend () -> List<AppShortcut>)? = null,
    onShortcutClick: (AppShortcut) -> Unit = {},
    onPinShortcut: ((AppShortcut) -> Unit)? = null,
    iconBounds: (() -> Rect?)? = null,
) {
    val latestIconBounds by rememberUpdatedState(iconBounds)
    var shortcuts by remember { mutableStateOf<List<AppShortcut>>(emptyList()) }
    // the menu is only handed over once its rows are known, so it is placed once at its real size
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (!expanded) {
            // the rows stay as they are while the menu fades out, so it closes where it stood
            ready = false
            return@LaunchedEffect
        }
        // cleared as it opens, so a reopened menu never flashes the previous app's shortcuts
        shortcuts = emptyList()
        val load = loadShortcuts
        if (load == null) {
            ready = true
            return@LaunchedEffect
        }
        coroutineScope {
            val pending = async { load() }
            val early = withTimeoutOrNull(LauncherTokens.MenuShortcutWaitMs) { pending.await() }
            if (early != null) shortcuts = early
            ready = true
            // a slow app still gets its shortcuts, at the cost of the menu growing once they arrive
            if (early == null) shortcuts = pending.await()
        }
    }
    val shown = expanded && ready
    val groups = groupMenu(shortcuts, actions)
    val density = LocalDensity.current
    val view = LocalView.current
    val placement = remember(density, view) {
        ItemMenuPlacement(
            marginPx = with(density) { MenuMargin.roundToPx() },
            gapPx = with(density) { MenuGap.roundToPx() },
            minScrollPx = with(density) { LauncherTokens.MenuMinScrollHeight.roundToPx() },
            iconBounds = { latestIconBounds?.invoke() },
            // the launcher draws edge to edge, but the system keeps menus out of the status and
            // navigation bars, so the room a menu has is the visible frame, not the whole window
            visibleArea = {
                val frame = AndroidRect().also(view::getWindowVisibleDisplayFrame)
                val window = IntArray(2).also(view::getLocationOnScreen)
                IntRect(frame.left - window[0], frame.top - window[1], frame.right - window[0], frame.bottom - window[1])
            },
        )
    }
    val model = MenuModel(groups, owner, onDismiss, onShortcutClick, onPinShortcut)
    val host = LocalMenuHost.current
    if (host != null) {
        HostedItemMenu(host, shown, onDismiss, placement, model, iconBounds = { latestIconBounds?.invoke() })
        return
    }
    // without a host, such as in previews, the menu falls back to a popup window. a drag that starts
    // as it opens would reverse its open spring mid flight, so while dragging it is left out entirely
    if (LocalDragController.current?.isDragging == true) return
    DropdownMenuPopup(expanded = shown, onDismissRequest = onDismiss, popupPositionProvider = placement) {
        MenuItems(model)
    }
}

/**
 * everything a menu shows, as plain data. the host draws from this rather than from a composable
 * lambda, because compose keeps one lambda instance and swaps its body, which the host cannot see
 * change; shortcuts that load after the menu opens would then never appear.
 */
@Immutable
internal data class MenuModel(
    val groups: List<List<MenuEntry>>,
    val owner: AppKey?,
    val onDismiss: () -> Unit,
    val onShortcutClick: (AppShortcut) -> Unit,
    val onPinShortcut: ((AppShortcut) -> Unit)?,
)

/** the menu's rows in their groups: shortcuts, then everyday actions, then destructive ones */
@Composable
internal fun MenuItems(model: MenuModel) {
    val groups = model.groups
    val style = rememberMenuStyle()
    groups.forEachIndexed { groupIndex, entries ->
        if (groupIndex > 0) Spacer(Modifier.height(if (style.tiled) TiledGroupSpacing else MenuDefaults.GroupSpacing))
        // tiled rows each carry their own fill, so the group around them is only a frame
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(groupIndex, groups.size),
            containerColor = if (style.tiled) Color.Transparent else style.container,
            tonalElevation = if (style.tiled) 0.dp else MenuDefaults.TonalElevation,
            shadowElevation = if (style.tiled) 0.dp else MenuDefaults.ShadowElevation,
            contentPadding = if (style.tiled) PaddingValues(0.dp) else MenuDefaults.DropdownMenuGroupContentPadding,
        ) {
            if (style.iconRow && entries.isEveryday()) {
                ActionIconRow(entries.map { (it as MenuEntry.Action).action }, model.onDismiss)
                return@DropdownMenuGroup
            }
            entries.forEachIndexed { index, entry ->
                if (style.tiled && index > 0) Spacer(Modifier.height(SparkTokens.SegmentGap))
                // settings' segment corners: the group's own at its ends, small where rows meet
                val shape = if (style.tiled) groupShapes(index, entries.size, SparkTokens.OuterCorner).shape else MenuDefaults.itemShape(index, entries.size).shape
                when (entry) {
                    is MenuEntry.Shortcut -> ShortcutItem(entry.shortcut, shape, style, model.owner, model.onDismiss, model.onShortcutClick, model.onPinShortcut)
                    is MenuEntry.Action -> ActionItem(entry.action, shape, style, model.onDismiss)
                }
            }
        }
    }
}

/** the menu values from the design choices in effect, resolved once per menu */
@Immutable
internal class MenuStyle(
    val container: Color,
    val items: MenuItemColors,
    val destructive: MenuItemColors,
    val rowHeight: Dp,
    val iconRow: Boolean,
    val tiled: Boolean,
) {
    /** the fill a row draws under itself; only tiled rows have one, joined rows show their group's */
    // a style's value for one row, meant to be chained by the row itself, not a modifier factory
    @Suppress("ModifierFactoryExtensionFunction")
    fun rowFill(shape: Shape): Modifier = if (tiled) Modifier.background(container, shape) else Modifier
}

@Composable
private fun rememberMenuStyle(): MenuStyle {
    val choices = SparkTokens.Choices
    val vibrant = choices.menuColors == MenuColors.Vibrant
    val container = when (choices.menuColors) {
        MenuColors.Standard -> MenuDefaults.groupStandardContainerColor
        MenuColors.Vibrant -> MenuDefaults.groupVibrantContainerColor
        MenuColors.Lifted -> SparkTokens.RowColor
    }
    val items = if (vibrant) MenuDefaults.itemVibrantColors() else MenuDefaults.itemColors()
    val destructive = when (choices.menuDestructive) {
        MenuDestructive.Plain -> items
        MenuDestructive.ErrorColor -> {
            val error = MaterialTheme.colorScheme.error
            if (vibrant) MenuDefaults.itemVibrantColors(textColor = error, leadingIconColor = error) else MenuDefaults.itemColors(textColor = error, leadingIconColor = error)
        }
    }
    val rowHeight = when (choices.menuRowHeight) {
        MenuRowHeight.Standard -> MenuRowStandard
        MenuRowHeight.Tall -> MenuRowTall
    }
    return MenuStyle(
        container = container,
        items = items,
        destructive = destructive,
        rowHeight = rowHeight,
        iconRow = choices.menuActions == MenuActions.IconRow,
        tiled = choices.menuRowGap == MenuRowGap.Gap,
    )
}

/** true for the group of everyday actions, the one an icon row can stand in for */
private fun List<MenuEntry>.isEveryday(): Boolean =
    all { it is MenuEntry.Action && it.action.group == MenuGroup.Primary }

/**
 * everyday actions as one row of icon buttons, as the pixel launcher shows app info and widgets.
 * the icons alone carry no words, so each button names its action for talkback.
 */
@Composable
private fun ActionIconRow(actions: List<MenuAction>, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            IconButton(onClick = {
                onDismiss()
                action.onClick()
            }) {
                Icon(action.icon, contentDescription = action.label)
            }
        }
    }
}

/**
 * hands the menu to the window's [MenuHost]. an empty marker takes the place the popup used to, so
 * the menu is placed against the same parent: the item the menu belongs to.
 */
@Composable
private fun HostedItemMenu(
    host: MenuHost,
    expanded: Boolean,
    onDismiss: () -> Unit,
    placement: ItemMenuPlacement,
    model: MenuModel,
    iconBounds: () -> Rect?,
) {
    val menu = remember(host) { host.newMenu() }
    Box(
        modifier = Modifier.onGloballyPositioned { coordinates ->
            val parent = coordinates.parentLayoutCoordinates ?: coordinates
            if (parent.isAttached) {
                // the item and its icon are read together, in window pixels and through any scale or
                // slide above them, so the two edges the menu is placed against always agree
                val corners = listOf(
                    parent.localToWindow(Offset.Zero),
                    parent.localToWindow(Offset(parent.size.width.toFloat(), parent.size.height.toFloat())),
                )
                val item = IntRect(
                    corners.minOf { it.x }.roundToInt(),
                    corners.minOf { it.y }.roundToInt(),
                    corners.maxOf { it.x }.roundToInt(),
                    corners.maxOf { it.y }.roundToInt(),
                )
                val rootOrigin = parent.findRootCoordinates().localToWindow(Offset.Zero)
                val iconTop = iconBounds()?.let { (it.top + rootOrigin.y).roundToInt() }
                menu.anchor = itemArea(item, iconTop)
            }
        },
    )
    // applied right after composition, in the same frame the popup used to appear in. only changes
    // are applied, so a menu the host dropped for a drag is not shown again while its owner catches up
    val applied = remember(menu) { BooleanArray(1) }
    SideEffect {
        menu.model = model
        menu.onDismiss = onDismiss
        menu.placement = placement
        if (applied[0] != expanded) {
            applied[0] = expanded
            if (expanded) host.show(menu) else host.hide(menu)
        }
    }
    DisposableEffect(host, menu) {
        onDispose { host.remove(menu) }
    }
}

@Composable
private fun ShortcutItem(
    shortcut: AppShortcut,
    shape: Shape,
    style: MenuStyle,
    owner: AppKey?,
    onDismiss: () -> Unit,
    onClick: (AppShortcut) -> Unit,
    onPin: ((AppShortcut) -> Unit)?,
) {
    val icon = rememberIcon(IconSource.Shortcut(shortcut.key, owner), MenuIconSize)
    val label = if (shortcut.isEnabled) shortcut.menuLabel else stringResource(R.string.ui_shortcut_disabled, shortcut.shortLabel)
    DropdownMenuItem(
        onClick = {
            onDismiss()
            onClick(shortcut)
        },
        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        shape = shape,
        modifier = style.rowFill(shape).heightIn(min = style.rowHeight),
        colors = style.items,
        enabled = shortcut.isEnabled,
        leadingIcon = {
            if (icon != null) Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(MenuIconSize))
        },
        trailingContent = onPin?.takeIf { shortcut.isEnabled }?.let { pin ->
            {
                IconButton(onClick = {
                    onDismiss()
                    pin(shortcut)
                }) {
                    Icon(SparkSymbols.PushPin, contentDescription = stringResource(R.string.ui_pin_shortcut, shortcut.shortLabel))
                }
            }
        },
    )
}

@Composable
private fun ActionItem(action: MenuAction, shape: Shape, style: MenuStyle, onDismiss: () -> Unit) {
    val colors = if (action.group == MenuGroup.Destructive) style.destructive else style.items
    DropdownMenuItem(
        onClick = {
            onDismiss()
            action.onClick()
        },
        text = { Text(action.label) },
        shape = shape,
        modifier = style.rowFill(shape).heightIn(min = style.rowHeight),
        leadingIcon = { Icon(action.icon, contentDescription = null) },
        colors = colors,
    )
}

private val MenuIconSize = 24.dp
private val MenuRowStandard = 48.dp
private val MenuRowTall = 56.dp

// tiled rows sit 2dp apart, so groups need a wider gap to still read as groups
private val TiledGroupSpacing = 8.dp
private val MenuMargin = 8.dp
private val MenuGap = 4.dp

/**
 * the part of an item a menu is placed against. a grid cell reaches well above its icon, so with the
 * icon's top known the menu measures from there, which leaves room for it above icons lower on the page
 */
internal fun itemArea(item: IntRect, iconTop: Int?): IntRect =
    if (iconTop == null) item else IntRect(item.left, iconTop.coerceIn(item.top, item.bottom), item.right, item.bottom)

/** where a menu goes and how tall it may be; shorter than its rows when it scrolls */
internal data class MenuSpot(val offset: IntOffset, val height: Int)

/**
 * where a long press menu goes relative to the item it belongs to, in window pixels. like the pixel
 * launcher it sits above the item, lined up with the item's leading edge and slid inward to stay on
 * screen. a menu too tall for the room above opens beside the item instead, then below it. one that
 * fits whole nowhere takes the roomier of above and below and scrolls, and it only covers the item
 * when even that room is under [minScrollPx].
 */
internal fun menuSpot(
    anchor: IntRect,
    area: IntRect,
    content: IntSize,
    marginPx: Int,
    gapPx: Int,
    minScrollPx: Int,
    rtl: Boolean = false,
): MenuSpot {
    val minX = area.left + marginPx
    val maxX = (area.right - marginPx - content.width).coerceAtLeast(minX)
    val leading = if (rtl) anchor.right - content.width else anchor.left
    val trailing = if (rtl) anchor.left else anchor.right - content.width
    val x = when {
        leading in minX..maxX -> leading
        trailing in minX..maxX -> trailing
        // wider than either alignment allows, so it starts as close to the item's leading edge as it can
        else -> leading.coerceIn(minX, maxX)
    }
    val highest = area.top + marginPx
    val bottomEdge = area.bottom - marginPx
    // a menu taller than the whole screen scrolls wherever it goes
    val fitted = content.height.coerceAtMost((bottomEdge - highest).coerceAtLeast(0))
    val lowest = (bottomEdge - fitted).coerceAtLeast(highest)
    val above = anchor.top - gapPx - content.height
    val below = anchor.bottom + gapPx
    if (above >= highest) return MenuSpot(IntOffset(x, above), content.height)
    // beside the item, on whichever side has room, starting level with the item's top
    val besideY = anchor.top.coerceIn(highest, lowest)
    val start = anchor.left - gapPx - content.width
    val end = anchor.right + gapPx
    val sides = if (rtl) listOf(end, start) else listOf(start, end)
    sides.firstOrNull { it >= minX && it + content.width <= area.right - marginPx }?.let { return MenuSpot(IntOffset(it, besideY), fitted) }
    if (below + content.height <= bottomEdge) return MenuSpot(IntOffset(x, below), content.height)
    // too tall to fit whole above or below, so it fills the roomier side and scrolls the rest
    val roomAbove = anchor.top - gapPx - highest
    val roomBelow = bottomEdge - below
    if (maxOf(roomAbove, roomBelow) >= minOf(minScrollPx, content.height)) {
        return if (roomAbove >= roomBelow) {
            val height = content.height.coerceAtMost(roomAbove)
            MenuSpot(IntOffset(x, anchor.top - gapPx - height), height)
        } else {
            MenuSpot(IntOffset(x, below), content.height.coerceAtMost(roomBelow))
        }
    }
    // an item nearly as tall as the screen leaves no usable room, so the menu overlaps it as little as it can
    val y = if (anchor.top - area.top > area.bottom - anchor.bottom) highest else lowest
    return MenuSpot(IntOffset(x, y), fitted)
}

/** [menuSpot]'s position alone, for a popup window that sizes itself */
internal fun menuPosition(
    anchor: IntRect,
    area: IntRect,
    content: IntSize,
    marginPx: Int,
    gapPx: Int,
    rtl: Boolean = false,
    minScrollPx: Int = 0,
): IntOffset = menuSpot(anchor, area, content, marginPx, gapPx, minScrollPx, rtl).offset

/**
 * feeds [menuSpot] to the menu and grows the menu out of the item it opened from. the host hands it
 * an item already narrowed to its icon; the popup used without a host narrows it here with [iconBounds].
 */
internal class ItemMenuPlacement(
    private val marginPx: Int,
    private val gapPx: Int,
    private val minScrollPx: Int,
    private val iconBounds: () -> Rect?,
    private val visibleArea: () -> IntRect,
) : DropdownMenuPopupPositionProvider {
    override var transformOrigin: TransformOrigin = TransformOrigin.Center
        private set

    /** the spot for a menu of natural size [content] beside [item], which also sets where it grows from */
    fun spot(item: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, content: IntSize): MenuSpot {
        val area = visibleArea().takeIf { it.width > 0 && it.height > 0 } ?: IntRect(IntOffset.Zero, windowSize)
        val spot = menuSpot(item, area, content, marginPx, gapPx, minScrollPx, layoutDirection == LayoutDirection.Rtl)
        if (content.width > 0 && spot.height > 0) {
            val pivotX = (item.center.x - spot.offset.x).toFloat() / content.width
            val pivotY = if (spot.offset.y + spot.height <= item.top) 1f else 0f
            transformOrigin = TransformOrigin(pivotX.coerceIn(0f, 1f), pivotY)
        }
        return spot
    }

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val item = itemArea(anchorBounds, iconBounds()?.top?.roundToInt())
        return spot(item, windowSize, layoutDirection, popupContentSize).offset
    }
}
