package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * the values of spark's design language. each one either has a single source, noted beside it, or
 * comes from the [DesignChoices] in effect where the references disagree.
 */
object SparkTokens {
    /** where segments meet inside a group; settingslib and material 3 expressive agree */
    val InnerCorner: Dp = 4.dp

    /** the gap between segments of a group; settingslib and material 3 expressive agree */
    val SegmentGap: Dp = ListItemDefaults.SegmentedGap

    /** how far a group sits in from the page edge; settingslib's list item padding */
    val GroupInset: Dp = 16.dp

    /** where section headers start; measured from pixel settings */
    val HeaderInset: Dp = 24.dp

    /** settingslib's icon frame, for icons that sit on their own circle */
    val CircleIconSize: Dp = 40.dp

    /** settingslib starts its radio buttons 20dp in, where the list's own start padding is 16dp */
    val RadioInset: Dp = 4.dp

    /** the minimum touch target; material 3 expressive */
    val TouchTarget: Dp = 48.dp

    val Choices: DesignChoices
        @Composable @ReadOnlyComposable get() = LocalDesignChoices.current

    val PageColor: Color
        @Composable @ReadOnlyComposable get() = when (Choices.rowColors) {
            RowColors.Lifted -> MaterialTheme.colorScheme.surfaceContainer
            RowColors.Material -> MaterialTheme.colorScheme.surface
        }

    val RowColor: Color
        @Composable @ReadOnlyComposable get() = when (Choices.rowColors) {
            RowColors.Lifted -> MaterialTheme.colorScheme.surfaceBright
            RowColors.Material -> MaterialTheme.colorScheme.surfaceContainer
        }

    /**
     * a neutral mark on a settings row, such as an icon placeholder or an unselected shape. the
     * surface containers sit too close to the row color in dark mode to show, so this is the
     * variant tone, which stands off the row in both themes
     */
    val MarkColor: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant

    val RowMinHeight: Dp
        @Composable @ReadOnlyComposable get() = rowMinHeight(Choices.rowHeight)

    val OuterCorner: Dp
        @Composable @ReadOnlyComposable get() = outerCorner(Choices.groupCorners)

    val FooterStart: Dp
        @Composable @ReadOnlyComposable get() = when (Choices.footerInset) {
            FooterInset.WithHeaders -> HeaderInset
            FooterInset.Edge -> GroupInset
        }
}

internal fun rowMinHeight(height: RowHeight): Dp = when (height) {
    RowHeight.Roomy -> 72.dp
    RowHeight.Compact -> 56.dp
}

internal fun outerCorner(corners: GroupCorners): Dp = when (corners) {
    GroupCorners.Medium -> 20.dp
    GroupCorners.Small -> 16.dp
    GroupCorners.Large -> 28.dp
}

/**
 * the corners for the segment at [index] of [count]: [outer] at the group's outer edges and [inner]
 * where segments meet. [pressed] is the shape a press morphs to and [selected] the shape of a chosen
 * row; either left null keeps the segment's own shape in that state.
 */
fun groupShapes(
    index: Int,
    count: Int,
    outer: Dp,
    inner: Dp = SparkTokens.InnerCorner,
    pressed: Shape? = null,
    selected: Shape? = null,
): ListItemShapes {
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    val active = pressed ?: shape
    return ListItemShapes(
        shape = shape,
        selectedShape = selected ?: shape,
        pressedShape = active,
        focusedShape = active,
        hoveredShape = active,
        draggedShape = active,
    )
}

/** [groupShapes] for the choices in effect, so a press morphs only when the language says so */
@Composable
fun rememberGroupShapes(index: Int, count: Int): ListItemShapes {
    val choices = SparkTokens.Choices
    val outer = outerCorner(choices.groupCorners)
    val round = RoundedCornerShape(outer)
    val pressed = if (choices.pressShape == PressShape.Morph) round else null
    // material's filled selection also rounds the chosen row fully; the flat fill keeps the segment's corners
    val selected = if (choices.selectedRow == SelectedRow.Filled) round else null
    return groupShapes(index, count, outer, pressed = pressed, selected = selected)
}

/**
 * material 3 expressive's segmented corners, held in every state. spark never morphs a row: holding,
 * focusing, or choosing one keeps its segment's corners, on any surface.
 */
@Composable
fun steadyShapes(index: Int, count: Int): ListItemShapes {
    val shape = ListItemDefaults.segmentedShapes(index, count).shape
    return ListItemShapes(
        shape = shape,
        selectedShape = shape,
        pressedShape = shape,
        focusedShape = shape,
        hoveredShape = shape,
        draggedShape = shape,
    )
}

/** where a row's icon and control sit, per the choices in effect */
val RowAlignment: Alignment.Vertical
    @Composable get() = when (SparkTokens.Choices.controlAlignment) {
        ControlAlignment.Centered -> Alignment.CenterVertically
        ControlAlignment.TopWhenTall -> ListItemDefaults.verticalAlignment()
    }

/**
 * the colors of a group's rows. a selected row either keeps the plain row's look, so its radio
 * button alone shows the choice, or takes material's filled selection. [container] lets a surface
 * with its own row color, such as a dialog, keep it while sharing the selection treatment.
 */
@Composable
fun groupRowColors(container: Color = SparkTokens.RowColor): ListItemColors {
    val normal = ListItemDefaults.segmentedColors(containerColor = container)
    return when (SparkTokens.Choices.selectedRow) {
        SelectedRow.Filled, SelectedRow.FilledFlat -> normal
        SelectedRow.RadioOnly -> ListItemDefaults.segmentedColors(
            containerColor = container,
            selectedContainerColor = container,
            selectedContentColor = normal.contentColor,
            selectedLeadingContentColor = normal.leadingContentColor,
            selectedTrailingContentColor = normal.trailingContentColor,
            selectedOverlineContentColor = normal.overlineContentColor,
            selectedSupportingContentColor = normal.supportingContentColor,
        )
    }
}
