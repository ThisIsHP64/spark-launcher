package dev.gearturner.sparklauncher.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.gearturner.sparklauncher.core.design.SparkTokens
import dev.gearturner.sparklauncher.core.model.HomeMode

/** picks how home works, each choice showing itself in motion */
@Composable
internal fun LayoutPage(selected: HomeMode, onSelect: (HomeMode) -> Unit) {
    OnboardingPage(stringResource(R.string.onboarding_layout_title), stringResource(R.string.onboarding_layout_body)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LayoutCard(
                title = stringResource(R.string.onboarding_layout_drawer),
                summary = stringResource(R.string.onboarding_layout_drawer_summary),
                selected = selected == HomeMode.DRAWER,
                onClick = { onSelect(HomeMode.DRAWER) },
                modifier = Modifier.weight(1f),
            ) { t, colors -> drawDrawerSketch(t, colors) }
            LayoutCard(
                title = stringResource(R.string.onboarding_layout_home_only),
                summary = stringResource(R.string.onboarding_layout_home_only_summary),
                selected = selected == HomeMode.HOME_ONLY,
                onClick = { onSelect(HomeMode.HOME_ONLY) },
                modifier = Modifier.weight(1f),
            ) { t, colors -> drawAllAppsSketch(t, colors) }
        }
    }
}

@Composable
private fun LayoutCard(
    title: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    sketch: DrawScope.(progress: Float, colors: SketchColors) -> Unit,
) {
    val shape = MaterialTheme.shapes.extraLarge
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else SparkTokens.RowColor,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "layout card",
    )
    Surface(
        color = color,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        shape = shape,
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SketchPhone(sketch)
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(summary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            // the card handles the tap, so the button only shows the state
            RadioButton(selected = selected, onClick = null)
        }
    }
}

/**
 * a tiny phone looping through what its layout does. the loop turns around at its far end, which is
 * also where it rests when system animations are off, so the still picture shows the difference too
 */
@Composable
private fun SketchPhone(sketch: DrawScope.(progress: Float, colors: SketchColors) -> Unit) {
    val colors = sketchColors()
    val progress by rememberInfiniteTransition(label = "layout sketch").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = LOOP_MS
                0f at LOOP_MS / 4 using FastOutSlowInEasing
                1f at LOOP_MS * 3 / 4
            },
            RepeatMode.Reverse,
        ),
        label = "sketch",
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.8f)
            .aspectRatio(PHONE_ASPECT)
            .clip(PhoneShape),
    ) {
        drawRect(colors.wallpaper)
        sketch(progress, colors)
    }
}

/** every app already on home, spread over pages that slide by */
private fun DrawScope.drawAllAppsSketch(progress: Float, colors: SketchColors) {
    drawIcons(colors, rows = 0..4, shift = -progress * size.width)
    drawIcons(colors, rows = 0..4, shift = (1f - progress) * size.width, colorOffset = 1)
    drawDock(colors)
}

private const val LOOP_MS = 2_400
