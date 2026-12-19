package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** a section's title above its group, in the accent color; settingslib's category title */
@Composable
fun SparkSectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = SparkTokens.HeaderInset, end = SparkTokens.HeaderInset, top = 24.dp, bottom = 8.dp),
    )
}

/** settingslib's footer: an outlined info icon over secondary text, explaining the list above it */
@Composable
fun SparkFooter(text: String) = FooterNote(text, Modifier.padding(horizontal = SparkTokens.FooterStart))

/** the footer's icon and text with no inset of its own, for places that already pad their content */
@Composable
internal fun FooterNote(text: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )
    }
}

/** the message a list shows in place of its rows when it has none */
@Composable
fun SparkEmptyNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/**
 * a banner asking for something, laid out like settingslib's banner message: a small accent icon
 * over a large title, a short explanation, and a text button at the trailing edge
 */
@Composable
fun SparkBanner(
    icon: ImageVector,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        // the same lift as the rows around it
        colors = CardDefaults.cardColors(containerColor = SparkTokens.RowColor),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SparkTokens.GroupInset, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}

/** the hue a top level section takes when every section has its own, as on pixel settings' home page */
enum class SectionHue { Orange, Blue, Pink, Cyan }

/** a light fill behind a dark glyph of the same hue */
@Immutable
private class CircleTint(val container: Color, val content: Color)

// read from pixel settings' home page: a tone 80 fill behind a tone 30 glyph
private val PixelTints = mapOf(
    SectionHue.Cyan to CircleTint(Color(0xFF67D4FF), Color(0xFF004D68)),
    SectionHue.Blue to CircleTint(Color(0xFFA1C9FF), Color(0xFF04409F)),
    SectionHue.Pink to CircleTint(Color(0xFFFFAEE4), Color(0xFF8D0053)),
    SectionHue.Orange to CircleTint(Color(0xFFFFB683), Color(0xFF753403)),
)

// spark's logo orange at the same tones
private val SparkTint = CircleTint(Color(0xFFFFB693), Color(0xFF77320E))

/**
 * the icon that leads a top level section: on its own circle as pixel settings draws them, in the
 * theme color, spark's orange, or the section's own [hue], or plain, per the choices in effect
 */
@Composable
fun SparkSectionIcon(icon: ImageVector, hue: SectionHue) {
    val tint = when (SparkTokens.Choices.sectionIcons) {
        SectionIcons.ThemeCircle -> CircleTint(MaterialTheme.colorScheme.primaryFixedDim, MaterialTheme.colorScheme.onPrimaryFixedVariant)
        SectionIcons.SparkCircle -> SparkTint
        SectionIcons.PixelHues -> PixelTints.getValue(hue)
        SectionIcons.PlainIcons -> null
    }
    if (tint == null) {
        Icon(icon, contentDescription = null)
        return
    }
    Box(
        modifier = Modifier
            .size(SparkTokens.CircleIconSize)
            .background(tint.container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint.content)
    }
}

/** the way up from a page, as a filled circle or a plain icon per the choices in effect */
@Composable
fun SparkBackButton(contentDescription: String, onClick: () -> Unit) {
    val glyph = @Composable { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = contentDescription) }
    when (SparkTokens.Choices.backButton) {
        BackButton.FilledCircle -> FilledIconButton(
            onClick = onClick,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) { glyph() }
        BackButton.Plain -> IconButton(onClick = onClick) { glyph() }
    }
}

/**
 * a page's large title bar. it keeps the page color when the list scrolls under it, as settingslib's
 * does, and shows a back button only when [onBack] is given.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SparkTopBar(title: String, backDescription: String, onBack: (() -> Unit)?, scrollBehavior: TopAppBarScrollBehavior) {
    val page = SparkTokens.PageColor
    LargeFlexibleTopAppBar(
        title = { Text(title) },
        navigationIcon = { onBack?.let { SparkBackButton(backDescription, it) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
        scrollBehavior = scrollBehavior,
    )
}
