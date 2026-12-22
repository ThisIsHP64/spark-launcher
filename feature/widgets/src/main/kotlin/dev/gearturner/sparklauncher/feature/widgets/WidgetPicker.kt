package dev.gearturner.sparklauncher.feature.widgets

import dev.gearturner.sparklauncher.core.design.SparkSymbols
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import dev.gearturner.sparklauncher.core.design.SparkSearchField
import androidx.compose.material3.MotionScheme
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import dev.gearturner.sparklauncher.core.ui.sheetTopShape
import dev.gearturner.sparklauncher.core.ui.rememberScreenCorners
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import dev.gearturner.sparklauncher.core.ui.LargeSheetMaxWidth
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gearturner.sparklauncher.core.design.LauncherTokens
import dev.gearturner.sparklauncher.core.model.Span
import dev.gearturner.sparklauncher.core.model.defaultSpan
import dev.gearturner.sparklauncher.core.ui.DragController
import dev.gearturner.sparklauncher.core.ui.DragOrigin
import dev.gearturner.sparklauncher.core.ui.DragPayload
import dev.gearturner.sparklauncher.core.ui.DragSession
import dev.gearturner.sparklauncher.core.ui.IconDragHandler
import dev.gearturner.sparklauncher.core.ui.LocalDragController
import dev.gearturner.sparklauncher.core.ui.WidgetPickerController
import dev.gearturner.sparklauncher.core.ui.iconGestures
import dev.gearturner.sparklauncher.core.ui.rememberAppIcon

private val PreviewBox = 160.dp

/** the space above the header row and between it and the search field */
private val HeaderGap = 8.dp


// the standard scheme for this one surface, as material allows: its springs barely overshoot, so the
// sheet never lifts back into view as it closes the way the expressive springs would
private val SheetMotion = MotionScheme.standard()

/**
 * lists every widget by app. tapping one adds it to the first free spot; long pressing and
 * dragging carries it onto home. it lives in the launcher window, not a dialog, so a drag that
 * starts here can end on the home screen.
 */
@Composable
fun WidgetPicker(
    viewModel: WidgetPickerViewModel,
    controller: WidgetPickerController,
    blurBehind: Boolean,
    onAdd: (WidgetProvider, Span) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dragController = LocalDragController.current
    val draggingFromPicker = dragController?.session?.origin == DragOrigin.WidgetPicker
    // the sheet slides up from the bottom on open and back down on close, faster on the way out so
    // dismissing never feels sluggish
    val progress = controller.progress
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(controller.isOpen) {
        if (controller.isOpen) {
            progress.animateTo(1f, SheetMotion.defaultSpatialSpec())
        } else {
            // every way out closes the picker first, including lifting a widget onto home, so the
            // search keyboard goes with it instead of covering the grid the widget is dropped on
            focusManager.clearFocus(force = true)
            keyboard?.hide()
            progress.animateTo(0f, SheetMotion.fastSpatialSpec())
        }
    }
    // a widget lifted out of the picker closes it at once, so the sheet never slides past the drag
    LaunchedEffect(draggingFromPicker) { if (draggingFromPicker) progress.snapTo(0f) }
    // a widget being dragged out still belongs to its card, so the picker stays composed but hidden;
    // otherwise it stays composed only until its closing slide has finished
    if (!controller.isOpen && !draggingFromPicker && progress.value == 0f) return
    val content by viewModel.content.collectAsStateWithLifecycle()
    val groups = content.groups
    val creators = content.creators
    val listState = rememberLazyListState()
    // a lazy list keeps its first visible item in view when the items change, so the leftover
    // results shown for a moment on reopening would leave it partway down the full list. new
    // results for a different filter or search start from the top instead; an app installed while
    // browsing changes neither, so it leaves the scroll alone
    LaunchedEffect(content.packageFilter, content.query) { listState.requestScrollToItem(0) }
    val search = rememberTextFieldState()
    LaunchedEffect(controller.packageFilter) { viewModel.setPackageFilter(controller.packageFilter) }
    LaunchedEffect(search) { snapshotFlow { search.text.toString() }.collect(viewModel::setQuery) }
    BackHandler(enabled = controller.isOpen) { controller.close() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    // on a wide screen the sheet is capped and centered, with home showing at its sides
    val narrow = maxWidth > LargeSheetMaxWidth
    if (narrow && controller.isOpen && !draggingFromPicker) {
        // home beside the sheet stays out of reach while it is open; a tap there closes the picker
        Box(modifier = Modifier.fillMaxSize().pointerInput(controller) { detectTapGestures { controller.close() } })
    }
    // the sheet's top corners while it slides, and always when it is narrower than the screen
    val density = LocalDensity.current
    val corner = MaterialTheme.shapes.extraLarge.topStart.toPx(Size.Unspecified, density)
    val screenCorners = rememberScreenCorners()
    // a surface sets the theme's text color and swallows touches, so nothing behind it reacts. it
    // shares the drawer's material: a see through tint over the blurred wallpaper and home, and
    // solid when the system is not blurring anything behind it
    Surface(
        color = LauncherTokens.drawerSheetColor(blurBehind),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .align(Alignment.TopCenter)
            // a narrow sheet floats over home rather than replacing it, so it stops below the status bar
            // instead of running up behind the clock and icons; this also covers the content's own
            // status bar padding, which then has nothing left to add
            .then(if (narrow) Modifier.windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top)) else Modifier)
            .widthIn(max = LargeSheetMaxWidth)
            .fillMaxSize()
            .graphicsLayer {
                translationY = (1f - progress.value.coerceIn(0f, 1f)) * size.height
                alpha = if (draggingFromPicker) 0f else 1f
                shape = sheetTopShape(narrow, corner, screenCorners, translationY)
                clip = true
            },
    ) {
    Column(modifier = Modifier.statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // equal space above and below, so the title and close button sit centered between the
                // top of the sheet and the top of the search field
                .padding(start = 20.dp, end = 8.dp, top = HeaderGap, bottom = HeaderGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.widget_picker_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = controller::close) {
                Icon(SparkSymbols.Close, contentDescription = stringResource(R.string.widget_picker_close))
            }
        }
        SparkSearchField(
            state = search,
            placeholder = stringResource(R.string.widget_picker_search),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        )
        if (groups.isEmpty() && creators.isEmpty()) {
            Text(
                stringResource(R.string.widget_picker_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(32.dp),
            )
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(creators, key = { "create:${it.key}" }) { provider ->
                CreateWidgetCard(provider, controller, onAdd)
            }
            items(groups, key = { "${it.appLabel}:${it.widgets.first().key}" }) { group ->
                WidgetGroupRow(group, controller, dragController, onAdd)
            }
        }
    }
    }
    }
}

@Composable
private fun WidgetGroupRow(
    group: WidgetGroup,
    controller: WidgetPickerController,
    dragController: DragController?,
    onAdd: (WidgetProvider, Span) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            group.appKey?.let { key ->
                rememberAppIcon(key, 32.dp)?.let { Image(it, contentDescription = null, modifier = Modifier.size(32.dp)) }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(group.appLabel, style = MaterialTheme.typography.titleMedium)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(group.widgets, key = { it.key.toString() }) { provider ->
                WidgetCard(provider, controller, dragController, onAdd)
            }
        }
    }
}

@Composable
private fun WidgetCard(
    provider: WidgetProvider,
    controller: WidgetPickerController,
    dragController: DragController?,
    onAdd: (WidgetProvider, Span) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val cellWidth = controller.cellWidthDp.takeIf { it > 0f } ?: DEFAULT_CELL_DP
    val cellHeight = controller.cellHeightDp.takeIf { it > 0f } ?: DEFAULT_CELL_DP
    val span = pickerSpan(provider, controller)
    val fullWidth = (cellWidth * span.x).dp
    val fullHeight = (cellHeight * span.y).dp
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var previewBounds by remember { mutableStateOf<Rect?>(null) }
    val picture = rememberPreviewPicture(provider)
    val addLabel = stringResource(R.string.widget_picker_add, provider.label)
    val dragHandler = remember(dragController, provider, span, fullWidth, fullHeight, picture) {
        dragController?.let {
            pickerDragHandler(
                dragController = it,
                picker = controller,
                payload = DragPayload.NewWidget(provider.key, span.x, span.y),
                // a box as long as the widget's longest side leaves the lifted copy at full size
                preview = { WidgetPreview(provider, fullWidth, fullHeight, maxOf(fullWidth, fullHeight), picture) },
                fullSize = { with(density) { Size(fullWidth.toPx(), fullHeight.toPx()) } },
            )
        }
    }
    Column(
        modifier = Modifier
            .width(PreviewBox + 16.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.largeIncreased)
            .onGloballyPositioned { coordinates = it }
            .iconGestures(
                coordinates = { coordinates },
                iconBounds = { previewBounds },
                haptics = haptics,
                onClick = { onAdd(provider, span) },
                onLongClick = {},
                dragHandler = dragHandler,
            )
            .semantics {
                onClick(label = addLabel) {
                    onAdd(provider, span)
                    true
                }
            }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(PreviewBox)
                .onGloballyPositioned { previewBounds = it.boundsInRoot() },
            contentAlignment = Alignment.Center,
        ) {
            WidgetPreview(provider, fullWidth, fullHeight, PreviewBox, picture)
        }
        Spacer(modifier = Modifier.size(8.dp))
        Text(provider.label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            stringResource(R.string.widget_picker_span, span.x, span.y),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        provider.description?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * an entry for gemini's widget that is built from scratch in its own setup screen. tapping it places
 * the widget the usual way, which opens that setup screen, and backing out of the screen leaves
 * nothing on home. the text is fixed rather than the provider's own label and description.
 */
@Composable
private fun CreateWidgetCard(
    provider: WidgetProvider,
    controller: WidgetPickerController,
    onAdd: (WidgetProvider, Span) -> Unit,
) {
    val createLabel = stringResource(R.string.widget_picker_create)
    Surface(
        onClick = { onAdd(provider, pickerSpan(provider, controller)) },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.largeIncreased,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { onClick(label = createLabel) { onAdd(provider, pickerSpan(provider, controller)); true } },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                SparkSymbols.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(createLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.widget_picker_create_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** the cells a widget takes when added from the picker, from its own size and the home grid */
private fun pickerSpan(provider: WidgetProvider, controller: WidgetPickerController): Span {
    val cellWidth = controller.cellWidthDp.takeIf { it > 0f } ?: DEFAULT_CELL_DP
    val cellHeight = controller.cellHeightDp.takeIf { it > 0f } ?: DEFAULT_CELL_DP
    return defaultSpan(provider.sizeSpec, cellWidth, cellHeight, controller.columns.coerceAtLeast(1), controller.rows.coerceAtLeast(1))
}

/** dragging a widget hides the picker so home is there to drop on, and lifts it at its real size */
private fun pickerDragHandler(
    dragController: DragController,
    picker: WidgetPickerController,
    payload: DragPayload.NewWidget,
    preview: @Composable () -> Unit,
    fullSize: () -> Size,
): IconDragHandler = object : IconDragHandler {
    override fun onDragStart(fingerInRoot: Offset, iconBoundsInRoot: Rect) {
        picker.close()
        val size = fullSize()
        dragController.start(
            DragSession(
                payload = payload,
                origin = DragOrigin.WidgetPicker,
                icon = null,
                preview = preview,
                sizePx = size,
                // centered under the finger, since the card is far smaller than the placed widget
                grabOffset = Offset(size.width / 2f, size.height / 2f),
                fingerInRoot = fingerInRoot,
            ),
        )
    }

    override fun onDragMove(fingerInRoot: Offset) = dragController.move(fingerInRoot)

    override fun onDragEnd() = dragController.drop {}

    override fun onDragCancel() = dragController.cancel()
}

private const val DEFAULT_CELL_DP = 90f
