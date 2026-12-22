package dev.gearturner.sparklauncher.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

/**
 * spark's glyph on its own, the app tile cut into an s with a spark hole at the end of each slit, in
 * the theme's primary color or the launcher icon's fire gradient, per the design choices in effect.
 * the slits and holes stay clear so the page shows through them, as the gradient does on the icon.
 */
@Composable
fun SparkGlyph(size: Dp, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val gradient = SparkTokens.Choices.logoFill == LogoFill.Fire
    val outline = remember { PathParser().parsePathString(GLYPH_PATH).toPath() }
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / GLYPH_SPAN
        // the brush is read in icon units too, since it is drawn inside the same transform as the path
        val fill = if (gradient) {
            // the launcher icon's fire, corner to corner across the tile
            Brush.linearGradient(
                0f to Color(0xFFFFC233),
                0.5f to Color(0xFFFF6B1A),
                1f to Color(0xFFD3300C),
                start = Offset(GLYPH_LEFT, GLYPH_TOP),
                end = Offset(GLYPH_LEFT + GLYPH_SPAN, GLYPH_TOP + GLYPH_SPAN),
            )
        } else {
            SolidColor(primary)
        }
        withTransform({
            scale(unit, unit, pivot = Offset.Zero)
            translate(-GLYPH_LEFT, -GLYPH_TOP)
        }) {
            drawPath(outline, fill)
        }
    }
}

/**
 * the tile's outline on the 108 unit adaptive icon canvas, copied from ic_launcher_foreground.xml and
 * art/spark-launcher-icon.svg so all three draw one shape; the slits are traced into the outline, so
 * no edge has to meet another
 */
private const val GLYPH_PATH =
    "M40,30 H68 A10,10 0 0 1 78,40 V41 H52.6 A5.5,5.5 0 1 0 52.6,48 H78 V68 A10,10 0 0 1 68,78 " +
        "H40 A10,10 0 0 1 30,68 V67 H55.4 A5.5,5.5 0 1 0 55.4,60 H30 V40 A10,10 0 0 1 40,30 Z"

// the tile's square on that canvas, which the glyph is cropped to
private const val GLYPH_LEFT = 30f
private const val GLYPH_TOP = 30f
private const val GLYPH_SPAN = 48f
