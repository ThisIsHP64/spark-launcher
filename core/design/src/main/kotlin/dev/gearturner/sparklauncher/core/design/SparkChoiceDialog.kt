package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale

/** one option in a [SparkChoiceDialog] or a radio group; [leading] is an optional icon, such as an app icon */
@Immutable
class Choice<T>(
    val value: T,
    val label: String,
    val supporting: String? = null,
    val leading: (@Composable () -> Unit)? = null,
)

/**
 * a single choice picker. in settings it follows the design choices in effect; on the launcher's own
 * surfaces it is material 3 expressive's segmented tiles. long lists get a filter field so a choice
 * among a hundred apps is a few letters away. [note] explains the list in the footer style, such as
 * why it is empty.
 */
@Composable
fun <T> SparkChoiceDialog(
    title: String,
    choices: List<Choice<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    searchable: Boolean = choices.size > SEARCH_THRESHOLD,
    note: String? = null,
    surface: SparkSurface = SparkSurface.Settings,
) {
    val launcher = surface == SparkSurface.Launcher
    val rows = if (launcher) DialogList.Segmented else SparkTokens.Choices.dialogList
    val search = rememberTextFieldState()
    AlertDialog(
        onDismissRequest = onDismiss,
        // the settings page and row colors, so the options stand off the dialog the way settings rows
        // stand off their page, in light and dark alike
        containerColor = SparkTokens.PageColor,
        title = { Text(title) },
        text = {
            Column {
                if (searchable) {
                    SparkSearchField(
                        state = search,
                        placeholder = stringResource(R.string.design_choice_search),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                val shown = filterChoices(choices, search.text.toString())
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(if (launcher) ListItemDefaults.SegmentedGap else SparkTokens.SegmentGap),
                    modifier = Modifier.heightIn(max = MAX_LIST_HEIGHT),
                ) {
                    itemsIndexed(shown) { index, choice ->
                        val isSelected = choice.value == selected
                        if (rows == DialogList.Plain) {
                            PlainChoiceRow(choice, isSelected) { onSelect(choice.value) }
                            return@itemsIndexed
                        }
                        // the row handles the tap, so the radio button only shows the state
                        val radio: @Composable () -> Unit = { RadioButton(selected = isSelected, onClick = null) }
                        SegmentedListItem(
                            selected = isSelected,
                            onClick = { onSelect(choice.value) },
                            // settings shares its groups' corners and selection treatment; the launcher
                            // keeps material's corners and fill without their morph
                            shapes = if (launcher) steadyShapes(index, shown.size) else rememberGroupShapes(index, shown.size),
                            colors = if (launcher) ListItemDefaults.segmentedColors(containerColor = SparkTokens.RowColor) else groupRowColors(),
                            // the radio leads, unless the choice brings its own icon for that spot
                            leadingContent = choice.leading ?: radio,
                            trailingContent = if (choice.leading != null) radio else null,
                            supportingContent = choice.supporting?.let { text -> { Text(text) } },
                        ) {
                            Text(choice.label)
                        }
                    }
                }
                note?.let { FooterNote(it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.design_close)) } },
    )
}

/**
 * one option as the platform's single choice list draws it in settings: the radio button first, then
 * any icon, then the text, with the whole row as the touch target
 */
@Composable
private fun <T> PlainChoiceRow(choice: Choice<T>, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PLAIN_ROW_MIN_HEIGHT)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        // the row handles the tap, so the radio button only shows the state
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(16.dp))
        choice.leading?.let { icon ->
            icon()
            Spacer(Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(choice.label, style = MaterialTheme.typography.bodyLarge)
            choice.supporting?.let { text ->
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** keeps the original order, which callers have already sorted the way they want it shown */
internal fun <T> filterChoices(choices: List<Choice<T>>, query: String): List<Choice<T>> {
    val needle = query.trim().lowercase(Locale.ROOT)
    if (needle.isEmpty()) return choices
    return choices.filter { needle in it.label.lowercase(Locale.ROOT) }
}

private const val SEARCH_THRESHOLD = 12
private val PLAIN_ROW_MIN_HEIGHT = 48.dp
private val MAX_LIST_HEIGHT = 480.dp
