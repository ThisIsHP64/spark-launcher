package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** the search field's height, which the drawer also rounds its sheet corners from */
val SparkSearchFieldHeight: Dp = 56.dp

/** the shape every spark text field takes: a pill */
val SparkFieldShape: Shape = CircleShape

/** the fill every spark text field takes, a step above the page and dialog colors so it reads as a field */
val SparkFieldColor: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerHighest

/**
 * the one text field for typing a name, the same filled pill as [SparkSearchField] without the
 * glyph or clear button. [placeholder] shows while it is empty.
 */
@Composable
fun SparkTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    TextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        placeholder = { Text(placeholder) },
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        shape = SparkFieldShape,
        colors = fieldColors(),
        modifier = modifier
            .fillMaxWidth()
            .height(SparkSearchFieldHeight),
    )
}

@Composable
private fun fieldColors() = TextFieldDefaults.colors(
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    focusedContainerColor = SparkFieldColor,
    unfocusedContainerColor = SparkFieldColor,
)

/**
 * how far the search glass moves right so the space on either side of it looks even. the eye
 * measures from the round lens, not the thin handle that reaches past it, so the lens is centered
 * between the field's edge and the text
 */
private val GlyphShift: Dp = 5.dp

/**
 * the one search field everywhere in spark: a filled pill with no underline, a search glyph, and
 * a clear button once something is typed. [onSubmit], when given, makes the keyboard's action key
 * submit, as the drawer opens its top result; otherwise the action key just closes the keyboard.
 */
@Composable
fun SparkSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null,
) {
    TextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        placeholder = { Text(placeholder) },
        // material centers the glyph in a 48dp slot and starts the text past it, which leaves the
        // lens 15dp from the edge but 25dp from the text; the shift balances the two
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.offset(x = GlyphShift)) },
        trailingIcon = {
            if (state.text.isNotEmpty()) {
                IconButton(onClick = { state.clearText() }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.design_clear_search))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = if (onSubmit != null) ImeAction.Go else ImeAction.Done),
        onKeyboardAction = onSubmit?.let { submit -> { submit() } },
        shape = SparkFieldShape,
        colors = fieldColors(),
        modifier = modifier
            .fillMaxWidth()
            .height(SparkSearchFieldHeight),
    )
}
