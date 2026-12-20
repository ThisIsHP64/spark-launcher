package dev.gearturner.sparklauncher.core.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlyphExtractorTest {

    private val size = 100

    private fun icon(background: Int, draw: Canvas.() -> Unit = {}): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).apply {
                drawColor(background)
                draw()
            }
        }

    private fun Canvas.block(color: Int, l: Float, t: Float, r: Float, b: Float) =
        drawRect(l, t, r, b, Paint().apply { this.color = color })

    @Test
    fun lightTextOnALightTileBecomesAGlyph() {
        // like 2048: white marks on a yellow tile, which a darkness rule would erase
        val tile = icon(Color.rgb(237, 194, 46)) { block(Color.WHITE, 30f, 40f, 70f, 60f) }
        val glyph = GlyphExtractor.extract(tile)
        assertNotNull(glyph)
        assertTrue(Color.alpha(glyph!!.getPixel(50, 50)) > 200)
        assertTrue(Color.alpha(glyph.getPixel(20, 20)) < 10)
    }

    @Test
    fun brightShapesOnADarkBackdropBecomeAGlyph() {
        val art = icon(Color.rgb(16, 20, 40)) { block(Color.rgb(60, 140, 255), 35f, 35f, 65f, 65f) }
        assertNotNull(GlyphExtractor.extract(art))
    }

    @Test
    fun aPlainTileHasNoGlyph() {
        assertNull(GlyphExtractor.extract(icon(Color.rgb(90, 90, 200))))
    }

    @Test
    fun artworkThatDiffersFromItsEdgeAlmostEverywhereIsRejected() {
        // a thin frame around a full bleed picture, as busy game icons often are
        val busy = icon(Color.rgb(20, 120, 60)) { block(Color.rgb(250, 240, 230), 14f, 14f, 86f, 86f) }
        assertNull(GlyphExtractor.extract(busy))
    }

    @Test
    fun duotoneMapsBrightAreasToTheGlyphColorAndDarkAreasToThePlate() {
        val art = icon(Color.rgb(20, 60, 140)) { block(Color.WHITE, 30f, 30f, 70f, 70f) }
        val plate = Color.rgb(30, 30, 40)
        val glyph = Color.rgb(200, 220, 255)
        val result = GlyphExtractor.duotone(art, plate, glyph)
        assertNotNull(result)
        assertTrue(result!!.getPixel(50, 50) == glyph)
        assertTrue(result.getPixel(5, 5) == plate)
    }

    @Test
    fun flatIconsAreNotDuotoned() {
        assertNull(GlyphExtractor.duotone(icon(Color.rgb(90, 90, 200)), Color.BLACK, Color.WHITE))
    }

    private fun Canvas.stroke(color: Int, width: Float, x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(
            x1, y1, x2, y2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                strokeWidth = width
                strokeCap = Paint.Cap.ROUND
            },
        )

    @Test
    fun aLoneShapeOnATransparentCanvasIsItsOwnGlyph() {
        // like a legacy phone icon: a shaded blue handset with no tile, whose bands sit close to its own fill
        val handset = icon(Color.TRANSPARENT) {
            stroke(Color.rgb(14, 171, 244), 24f, 15f, 85f, 85f, 15f)
            stroke(Color.rgb(10, 120, 200), 8f, 30f, 70f, 70f, 30f)
        }
        val glyph = GlyphExtractor.extract(handset)
        assertNotNull(glyph)
        assertTrue(Color.alpha(glyph!!.getPixel(50, 50)) > 200)
        // the lighter and darker bands stay solid instead of leaving only an outline
        assertTrue(Color.alpha(glyph.getPixel(40, 60)) > 200)
        assertTrue(Color.alpha(glyph.getPixel(10, 10)) < 10)
    }

    @Test
    fun aMarkInsideATransparentCutoutStillWinsOverItsShape() {
        // a round logo with a white mark on a transparent canvas: only the mark is lifted out
        val logo = icon(Color.TRANSPARENT) {
            drawCircle(50f, 50f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 100, 220) })
            block(Color.WHITE, 44f, 25f, 56f, 75f)
        }
        val glyph = GlyphExtractor.extract(logo)
        assertNotNull(glyph)
        assertTrue(Color.alpha(glyph!!.getPixel(50, 50)) > 200)
        assertTrue(Color.alpha(glyph.getPixel(25, 50)) < 10)
    }

    @Test
    fun anEmptyCanvasHasNoGlyph() {
        assertNull(GlyphExtractor.extract(icon(Color.TRANSPARENT)))
    }

    @Test
    fun anOpaqueTileKeepsUsingItsEdgeColor() {
        // a dark mark on an opaque tile is judged against the tile, not treated as a cutout shape
        val tile = icon(Color.rgb(240, 240, 240)) { block(Color.rgb(20, 20, 20), 35f, 35f, 65f, 65f) }
        val glyph = GlyphExtractor.extract(tile)
        assertNotNull(glyph)
        assertTrue(Color.alpha(glyph!!.getPixel(50, 50)) > 200)
        assertTrue(Color.alpha(glyph.getPixel(10, 10)) < 10)
    }

    // a foreground layer is drawn on transparency, with the background layer kept apart
    private fun layer(draw: Canvas.() -> Unit): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { Canvas(this).draw() }

    @Test
    fun aWhiteLogoOnItsOwnLayerBecomesTheGlyph() {
        // like alexa and zoom: a white mark whose gradient background lives on the other layer
        val glyph = GlyphExtractor.foregroundGlyph(layer { block(Color.WHITE, 30f, 40f, 70f, 60f) })
        assertNotNull(glyph)
        assertTrue(Color.alpha(glyph!!.getPixel(50, 50)) > 200)
        assertTrue(Color.alpha(glyph.getPixel(20, 20)) < 10)
    }

    @Test
    fun softEdgesOnASingleColorLogoStillCount() {
        val round = layer { drawCircle(50f, 50f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }) }
        assertNotNull(GlyphExtractor.foregroundGlyph(round))
    }

    @Test
    fun aForegroundInSeveralColorsIsLeftToTheFullIconGuess() {
        val art = layer {
            block(Color.rgb(230, 40, 40), 20f, 30f, 50f, 70f)
            block(Color.rgb(40, 90, 230), 50f, 30f, 80f, 70f)
        }
        assertNull(GlyphExtractor.foregroundGlyph(art))
    }

    @Test
    fun anEmptyForegroundHasNoGlyph() {
        assertNull(GlyphExtractor.foregroundGlyph(layer {}))
    }

    @Test
    fun aForegroundThatFillsTheIconIsNotAGlyph() {
        assertNull(GlyphExtractor.foregroundGlyph(layer { drawColor(Color.WHITE) }))
    }

    @Test
    fun aForegroundWithItsOwnTileIsReadAlone() {
        // like mint: a green tile with a white mark that stops just short of the edge, over a bright background layer
        val tiled = layer {
            block(Color.rgb(142, 185, 151), 2f, 2f, 98f, 98f)
            block(Color.WHITE, 35f, 35f, 65f, 65f)
        }
        assertTrue(GlyphExtractor.ownsTile(tiled))
        val glyph = GlyphExtractor.extract(tiled)
        assertNotNull(glyph)
        assertTrue(Color.alpha(glyph!!.getPixel(50, 50)) > 200)
        // the sliver where the background layer would show is transparent here, so it adds no outline
        assertTrue(Color.alpha(glyph.getPixel(1, 50)) < 10)
    }

    @Test
    fun aLogoOnTransparencyDoesNotOwnATile() {
        assertFalse(GlyphExtractor.ownsTile(layer { block(Color.WHITE, 30f, 40f, 70f, 60f) }))
    }

    @Test
    fun aGlowingShapeIsRecoloredWholeInsteadOfLifted() {
        // like lmsa: a light glow fading into a dark tile, which would lift out as a blotchy fill
        val tile = Color.rgb(30, 35, 50)
        val glow = icon(tile) {
            val shader = RadialGradient(50f, 50f, 28f, Color.rgb(230, 230, 255), tile, Shader.TileMode.CLAMP)
            drawCircle(50f, 50f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
        }
        assertNull(GlyphExtractor.extract(glow))
        assertNotNull(GlyphExtractor.duotone(glow, Color.BLACK, Color.WHITE))
    }

    @Test
    fun aThinLineLogoIsStillLifted() {
        // a flat logo is only half strength along its smoothed edges, however thin its lines
        val rings = icon(Color.rgb(30, 90, 200)) {
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            drawCircle(50f, 50f, 14f, pen)
            drawCircle(50f, 50f, 24f, pen)
        }
        assertNotNull(GlyphExtractor.extract(rings))
    }

    @Test
    fun aFlatPaleTileBesideASolidOneIsStillLifted() {
        // like translate: a pale tile lifts at half strength, but evenly, so it is a logo and not a glow
        val tiles = icon(Color.WHITE) {
            block(Color.rgb(50, 130, 250), 25f, 30f, 52f, 65f)
            block(Color.rgb(187, 222, 251), 48f, 38f, 75f, 72f)
        }
        assertNotNull(GlyphExtractor.extract(tiles))
    }
}
