// the row builders are lowercase on purpose: like item {} in a lazy list they read as a description of
// the group's rows, not as standalone components
@file:Suppress("ComposableNaming")

package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

/** one segment of a [SparkGroup]; [key] keeps its state attached to it when entries above come and go */
class SparkGroupEntry internal constructor(val key: Any?, val content: @Composable (ListItemShapes) -> Unit)

/**
 * collects the segments of a group in order. the group, not the caller, works out which segment is
 * first, middle, or last, so a row shown only sometimes still gets the right corners.
 *
 * segments must be added from composable code. compose only redraws a stored composable lambda
 * when it was remembered in a composition; one built in plain code skips its redraw because its
 * only parameter, the shape, never changes, and the values it captured go stale.
 */
class SparkGroupScope {
    private val collected = mutableListOf<SparkGroupEntry>()
    val entries: List<SparkGroupEntry> get() = collected

    /** adds a segment drawn by [content], which receives the corner shapes for its place in the group */
    fun entry(key: Any? = null, content: @Composable (ListItemShapes) -> Unit) {
        collected += SparkGroupEntry(key, content)
    }
}

/**
 * a segmented list: separate segments with a small gap, the group's outer corners rounder than the
 * ones where segments meet. its colors, corners, and row sizes come from [SparkTokens].
 *
 * inline so [build] runs as part of the caller rather than as a lambda of its own. compose redraws a
 * changed lambda on its own, which would add a row that just appeared to a list the group had already
 * laid out, and the row would stay missing until something else redrew the whole group.
 */
@Composable
inline fun SparkGroup(build: @Composable SparkGroupScope.() -> Unit) {
    val entries = SparkGroupScope().apply { build() }.entries
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SparkTokens.GroupInset),
        verticalArrangement = Arrangement.spacedBy(SparkTokens.SegmentGap),
    ) {
        entries.forEachIndexed { index, entry ->
            val shapes = rememberGroupShapes(index, entries.size)
            key(entry.key ?: index) { entry.content(shapes) }
        }
    }
}

/** every group row takes at least the language's row height */
// one shared modifier rows start from, not a factory chained onto a caller's modifier
@Suppress("ModifierFactoryExtensionFunction")
val RowModifier: Modifier
    @Composable get() = Modifier.heightIn(min = SparkTokens.RowMinHeight)

/** a row that opens a page or a picker; [leading] replaces the plain [icon] when given */
@Composable
fun SparkGroupScope.link(
    title: String,
    summary: String?,
    icon: ImageVector? = null,
    key: Any? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) = entry(key) { shapes -> LinkRow(title, summary, shapes, icon, leading, onClick) }

/** the row behind [link], for segments that keep state of their own around it */
@Composable
fun LinkRow(
    title: String,
    summary: String?,
    shapes: ListItemShapes,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = groupRowColors(),
        modifier = RowModifier,
        verticalAlignment = RowAlignment,
        leadingContent = leading ?: icon?.let { { Icon(it, contentDescription = null) } },
        supportingContent = summary?.let { { Text(it) } },
    ) { Text(title) }
}

/** a row that only shows something, optionally with its own trailing control such as a button */
@Composable
fun SparkGroupScope.info(
    title: String,
    summary: String?,
    icon: ImageVector? = null,
    key: Any? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) = entry(key) { shapes -> InfoRow(title, summary, shapes, icon, leading, trailing) }

/** the row behind [info], for segments that keep state of their own around it */
@Composable
fun InfoRow(
    title: String,
    summary: (@Composable () -> Unit)?,
    shapes: ListItemShapes,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    SegmentedListItem(
        shapes = shapes,
        colors = groupRowColors(),
        modifier = RowModifier,
        verticalAlignment = RowAlignment,
        leadingContent = leading,
        trailingContent = trailing,
        supportingContent = summary,
    ) { Text(title) }
}

@Composable
private fun InfoRow(
    title: String,
    summary: String?,
    shapes: ListItemShapes,
    icon: ImageVector?,
    leading: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
) = InfoRow(
    title = title,
    summary = summary?.let { { Text(it) } },
    shapes = shapes,
    leading = leading ?: icon?.let { { Icon(it, contentDescription = null) } },
    trailing = trailing,
)

/**
 * a row with a switch where the whole row is the touch target. the checkable list item would fill
 * and round every row that is on, as if selected, and announce a checkbox, so this uses the plain
 * clickable item and describes itself as a switch.
 */
@Composable
fun SparkGroupScope.toggle(
    title: String,
    summary: String?,
    checked: Boolean,
    enabled: Boolean = true,
    key: Any? = null,
    onChange: (Boolean) -> Unit,
) = entry(key) { shapes -> ToggleRow(title, summary, checked, shapes, enabled, onChange) }

/** the row behind [toggle], for segments that keep state of their own around the switch */
@Composable
fun ToggleRow(
    title: String,
    summary: String?,
    checked: Boolean,
    shapes: ListItemShapes,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    SegmentedListItem(
        onClick = { onChange(!checked) },
        shapes = shapes,
        enabled = enabled,
        colors = groupRowColors(),
        modifier = RowModifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        verticalAlignment = RowAlignment,
        // the row handles the tap, so the switch only shows the state
        trailingContent = { SparkSwitch(checked, enabled) },
        supportingContent = summary?.let { { Text(it) } },
    ) { Text(title) }
}

/** the language's switch, its thumb icons per the choices in effect */
@Composable
fun SparkSwitch(checked: Boolean, enabled: Boolean = true, onCheckedChange: ((Boolean) -> Unit)? = null) {
    val icon = when (SparkTokens.Choices.switchThumb) {
        SwitchThumb.CheckAndCross -> if (checked) SparkSymbols.Check else SparkSymbols.Close
        SwitchThumb.CheckOnly -> if (checked) SparkSymbols.Check else null
        SwitchThumb.Plain -> null
    }
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        thumbContent = icon?.let { glyph ->
            { Icon(glyph, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
        },
    )
}

/** a single choice as one radio row per option, each read as a radio button by talkback */
@Composable
fun <T> SparkGroupScope.choices(options: List<Choice<T>>, selected: T, onSelect: (T) -> Unit) {
    options.forEach { option ->
        entry(key = option.value) { shapes ->
            val isSelected = option.value == selected
            SegmentedListItem(
                selected = isSelected,
                onClick = { onSelect(option.value) },
                shapes = shapes,
                colors = groupRowColors(),
                modifier = RowModifier,
                verticalAlignment = RowAlignment,
                // the row handles the tap, so the radio button only shows the state
                leadingContent = {
                    RadioButton(selected = isSelected, onClick = null, modifier = Modifier.padding(start = SparkTokens.RadioInset))
                },
                supportingContent = option.supporting?.let { { Text(it) } },
            ) { Text(option.label) }
        }
    }
}

/** a segment for controls that are not list rows, such as previews, sliders, and steppers */
@Composable
fun SparkGroupScope.panel(key: Any? = null, content: @Composable ColumnScope.() -> Unit) = entry(key) { shapes ->
    Surface(
        shape = shapes.shape,
        color = SparkTokens.RowColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp), content = content)
    }
}
