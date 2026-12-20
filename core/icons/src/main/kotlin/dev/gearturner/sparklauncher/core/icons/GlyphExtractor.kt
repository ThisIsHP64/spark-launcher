package dev.gearturner.sparklauncher.core.icons

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.sqrt

/**
 * builds a monochrome glyph for apps that ship none. the icon's background color is estimated
 * from a ring just inside its edge, and pixels that clearly differ from it become the glyph:
 * white text on a yellow tile, or bright shapes on a dark backdrop. icons drawn straight onto a
 * transparent canvas, like a lone handset, have no tile to estimate, so their opaque shape is the
 * glyph unless something inside it clearly contrasts with its fill. icons with no distinct logo,
 * or whose logo is glowing or shaded art, yield nothing from [extract], and [duotone] recolors
 * them as a whole instead. an adaptive icon
 * whose foreground layer is a single flat color is read from that layer first by [foregroundGlyph],
 * since its logo is already separated from a background the ring estimate could misjudge, and a
 * foreground that paints its own tile is read alone when [ownsTile] says so.
 */
internal object GlyphExtractor {

    /** extracted glyphs are drawn at this share of the icon, about where monochrome layers sit */
    const val GLYPH_SCALE = 0.78f

    // color distance on a 0 to 441 scale; below LOW is background, above HIGH is fully glyph
    private const val LOW = 48f
    private const val HIGH = 128f

    // a glyph thinner than this is lost noise, and one wider covers so much it reads as a blob
    private const val MIN_COVERAGE = 0.03f
    private const val MAX_COVERAGE = 0.42f

    private const val RING_INSET = 0.12f
    private const val MIN_SAMPLES = 8

    // an icon whose edge ring is less opaque than this has no tile, only a shape on transparency
    private const val MAX_CUTOUT_RING = 0.5f

    // a silhouette must fill a sensible share of the canvas; alpha below the floor is a soft shadow
    private const val MIN_SILHOUETTE = 0.03f
    private const val MAX_SILHOUETTE = 0.6f
    private const val SILHOUETTE_ALPHA_FLOOR = 40

    fun extract(source: Bitmap): Bitmap? {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        // a cutout's ring only grazes its shape, so the shape's dominant color stands in for a tile
        val cutout = isCutout(pixels, width, height)
        val background = (if (cutout) dominantColor(pixels) else backgroundColor(pixels, width, height)) ?: return null
        val bgR = Color.red(background)
        val bgG = Color.green(background)
        val bgB = Color.blue(background)

        val out = IntArray(pixels.size)
        val strengths = FloatArray(pixels.size)
        var coverage = 0f
        var visible = 0
        var strong = 0
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p)
            if (a == 0) continue
            visible++
            val dr = (Color.red(p) - bgR).toFloat()
            val dg = (Color.green(p) - bgG).toFloat()
            val db = (Color.blue(p) - bgB).toFloat()
            val distance = sqrt(dr * dr + dg * dg + db * db)
            if (a >= OPAQUE_ENOUGH && distance >= HIGH) strong++
            val strength = ((distance - LOW) / (HIGH - LOW)).coerceIn(0f, 1f) * (a / 255f)
            if (strength > 0f) {
                out[i] = Color.argb((strength * 255).toInt(), 255, 255, 255)
                strengths[i] = strength
                coverage += strength
            }
        }
        if (visible == 0) return null
        // shading inside a lone shape is not a logo, so without a strongly contrasting mark the shape itself is the glyph
        if (cutout && strong < visible * MIN_COVERAGE) return silhouette(pixels, width, height)
        val ratio = coverage / visible
        if (ratio < MIN_COVERAGE || ratio > MAX_COVERAGE) return null
        // glowing or shaded art lifts out as a blotchy fill, and reads better recolored whole by [duotone]
        if (isSoftArt(strengths, width, height)) return null
        return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * true when much of a glyph sits in wide areas of half strength that fade from pixel to pixel,
     * the mark of glows and glassy shading. a flat logo is only half strength along its smoothed
     * edge, a pixel or so wide, and a flat pale tile, like translate's, is half strength but even
     * throughout; only a fading area whose whole neighborhood is half strength belongs to artwork.
     */
    private fun isSoftArt(strengths: FloatArray, width: Int, height: Int): Boolean {
        var touched = 0
        var fading = 0
        for (i in strengths.indices) if (strengths[i] > 0f) touched++
        if (touched == 0) return false
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                if (isHalf(strengths[y * width + x]) && fadesAround(strengths, width, x, y)) fading++
            }
        }
        return fading > touched * SOFT_ART_SHARE
    }

    /** true when the whole neighborhood is half strength and its strengths spread past [FADE_SPREAD] */
    private fun fadesAround(strengths: FloatArray, width: Int, x: Int, y: Int): Boolean {
        var low = 1f
        var high = 0f
        for (dy in -1..1) {
            for (dx in -1..1) {
                val strength = strengths[(y + dy) * width + x + dx]
                if (!isHalf(strength)) return false
                if (strength < low) low = strength
                if (strength > high) high = strength
            }
        }
        return high - low > FADE_SPREAD
    }

    private fun isHalf(strength: Float): Boolean = strength > HALF_LOW && strength < HALF_HIGH

    /**
     * the shape of an adaptive icon's foreground layer as a white mask, when everything solid on it
     * is one color, like a white logo over a gradient background. null when the layer holds
     * artwork in several colors, is empty, or covers too much of the icon to read as a glyph.
     */
    fun foregroundGlyph(layer: Bitmap): Bitmap? {
        val width = layer.width
        val height = layer.height
        val pixels = IntArray(width * height)
        layer.getPixels(pixels, 0, width, 0, 0, width, height)
        val fill = dominantColor(pixels) ?: return null
        var solid = 0
        var matching = 0
        for (p in pixels) {
            if (Color.alpha(p) < OPAQUE_ENOUGH) continue
            solid++
            val dr = (Color.red(p) - Color.red(fill)).toFloat()
            val dg = (Color.green(p) - Color.green(fill)).toFloat()
            val db = (Color.blue(p) - Color.blue(fill)).toFloat()
            if (sqrt(dr * dr + dg * dg + db * db) < LOW) matching++
        }
        if (matching < solid * SINGLE_COLOR_SHARE) return null
        return silhouette(pixels, width, height)
    }

    /** the icon's opaque shape as a white mask, or null when it is too faint or too large to be a glyph */
    private fun silhouette(pixels: IntArray, width: Int, height: Int): Bitmap? {
        val out = IntArray(pixels.size)
        val strengths = FloatArray(pixels.size)
        var coverage = 0f
        for (i in pixels.indices) {
            val alpha = Color.alpha(pixels[i])
            val strength = ((alpha - SILHOUETTE_ALPHA_FLOOR) / (255f - SILHOUETTE_ALPHA_FLOOR)).coerceIn(0f, 1f)
            if (strength > 0f) {
                out[i] = Color.argb((strength * 255).toInt(), 255, 255, 255)
                coverage += strength
            }
        }
        val share = coverage / pixels.size
        if (share < MIN_SILHOUETTE || share > MAX_SILHOUETTE) return null
        return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * redraws a whole picture in the theme's two icon colors, for artwork icons with no single
     * logo to lift out. brightness is stretched across the icon's own range, so bright areas take
     * the glyph color and dark areas the plate color. returns null for icons with too little
     * contrast to read, which then keep their original colors.
     */
    fun duotone(source: Bitmap, plate: Int, glyph: Int): Bitmap? {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        var min = 1f
        var max = 0f
        val luminance = FloatArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            if (Color.alpha(p) < OPAQUE_ENOUGH) {
                luminance[i] = -1f
                continue
            }
            val l = (0.2126f * Color.red(p) + 0.7152f * Color.green(p) + 0.0722f * Color.blue(p)) / 255f
            luminance[i] = l
            if (l < min) min = l
            if (l > max) max = l
        }
        if (max - min < MIN_DUOTONE_RANGE) return null
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val l = luminance[i]
            // transparent corners stay plate colored, since the shape mask trims them anyway
            val t = if (l < 0f) 0f else ((l - min) / (max - min)).let { it * it }
            out[i] = blend(plate, glyph, t)
        }
        return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun blend(from: Int, to: Int, t: Float): Int = Color.rgb(
        (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt(),
        (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt(),
        (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt(),
    )

    /**
     * the median color of opaque pixels on a square ring just inside the edge. the median ignores
     * a logo that happens to touch the ring, where an average would be pulled toward it.
     */
    private fun backgroundColor(pixels: IntArray, width: Int, height: Int): Int? {
        val reds = ArrayList<Int>()
        val greens = ArrayList<Int>()
        val blues = ArrayList<Int>()
        val walked = walkRing(pixels, width, height) { p ->
            if (Color.alpha(p) >= OPAQUE_ENOUGH) {
                reds += Color.red(p)
                greens += Color.green(p)
                blues += Color.blue(p)
            }
        }
        if (!walked || reds.size < MIN_SAMPLES) return null
        return Color.rgb(reds.median(), greens.median(), blues.median())
    }

    /**
     * true when a foreground layer paints its own solid tile across the visible icon, so the
     * background layer only shows where the tile falls short of the edge. reading the glyph from
     * such a layer alone keeps that sliver of background from turning into an outline.
     */
    fun ownsTile(layer: Bitmap): Boolean {
        val width = layer.width
        val height = layer.height
        val pixels = IntArray(width * height)
        layer.getPixels(pixels, 0, width, 0, 0, width, height)
        var total = 0
        var opaque = 0
        val walked = walkRing(pixels, width, height) { p ->
            total++
            if (Color.alpha(p) >= OPAQUE_ENOUGH) opaque++
        }
        return walked && opaque >= total * OWN_TILE_RING
    }

    /** true when most of the edge ring is transparent, meaning the icon is a bare shape with no tile behind it */
    private fun isCutout(pixels: IntArray, width: Int, height: Int): Boolean {
        var total = 0
        var opaque = 0
        val walked = walkRing(pixels, width, height) { p ->
            total++
            if (Color.alpha(p) >= OPAQUE_ENOUGH) opaque++
        }
        return walked && opaque < total * MAX_CUTOUT_RING
    }

    /** visits the pixels on a square ring just inside the edge; false when the icon is too small to have one */
    private inline fun walkRing(pixels: IntArray, width: Int, height: Int, visit: (Int) -> Unit): Boolean {
        val inset = (minOf(width, height) * RING_INSET).toInt()
        val left = inset
        val top = inset
        val right = width - 1 - inset
        val bottom = height - 1 - inset
        if (right <= left || bottom <= top) return false
        for (x in left..right) {
            visit(pixels[top * width + x])
            visit(pixels[bottom * width + x])
        }
        for (y in top + 1 until bottom) {
            visit(pixels[y * width + left])
            visit(pixels[y * width + right])
        }
        return true
    }

    /** the median color of every opaque pixel, which is the fill of a lone shape however much of it the ring touches */
    private fun dominantColor(pixels: IntArray): Int? {
        val reds = IntArray(COLOR_LEVELS)
        val greens = IntArray(COLOR_LEVELS)
        val blues = IntArray(COLOR_LEVELS)
        var count = 0
        for (p in pixels) {
            if (Color.alpha(p) < OPAQUE_ENOUGH) continue
            reds[Color.red(p)]++
            greens[Color.green(p)]++
            blues[Color.blue(p)]++
            count++
        }
        if (count < MIN_SAMPLES) return null
        return Color.rgb(reds.median(count), greens.median(count), blues.median(count))
    }

    private fun IntArray.median(count: Int): Int {
        var seen = 0
        for (level in indices) {
            seen += this[level]
            if (seen > count / 2) return level
        }
        return lastIndex
    }

    private fun ArrayList<Int>.median(): Int {
        sort()
        return this[size / 2]
    }

    private const val OPAQUE_ENOUGH = 200

    // a few stray pixels of another color, such as a soft edge baked into the art, still count as one color
    private const val SINGLE_COLOR_SHARE = 0.95f

    // a tile may have a logo crossing the ring here and there, but must otherwise close it all the way around
    private const val OWN_TILE_RING = 0.9f

    // fading soft areas measured 0% on flat logos, 4 to 6% on translate's pale tile, and 17 to 18% on lmsa's glow
    private const val SOFT_ART_SHARE = 0.10f
    // the spread of strengths across a neighborhood beyond which it fades rather than sits flat
    private const val FADE_SPREAD = 0.04f
    private const val HALF_LOW = 0.15f
    private const val HALF_HIGH = 0.85f
    private const val COLOR_LEVELS = 256

    // below this brightness spread a duotone would be a flat plate, so the original is kept
    private const val MIN_DUOTONE_RANGE = 0.2f
}
