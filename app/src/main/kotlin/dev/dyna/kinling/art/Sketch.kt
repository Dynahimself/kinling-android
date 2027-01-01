package dev.dyna.kinling.art

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P

internal fun tint(c: Int, other: Int, amount: Float) = ColorUtils.blendARGB(c, other, amount)

internal fun fade(c: Int, alpha: Int) = ColorUtils.setAlphaComponent(c, alpha)

internal fun wash(top: Int, bottom: Int, start: Float, end: Float) =
    LinearGradient(0f, start, 0f, end, top, bottom, Shader.TileMode.CLAMP)

/** A pool of light around the origin, gone at [reach]. */
internal fun pool(color: Int, alpha: Int, reach: Float) =
    RadialGradient(0f, 0f, reach, fade(color, alpha), fade(color, 0), Shader.TileMode.CLAMP)

/**
 * A lamp in a dark room, laid over a finished scene: [near] is what it leaves of the colours in the middle, [far] what
 * is left of them in the corners. Everything keeps its own colour and its outline, there is only less light on it.
 */
internal class Lamplight(private val near: Int, private val far: Int, private val x: Float, private val y: Float, private val reach: Float) {
    private val middle = tint(near, far, .52f)
    val shader = RadialGradient(x, y, reach, intArrayOf(near, middle, far), floatArrayOf(.12f, .52f, 1f), Shader.TileMode.CLAMP)
    private val paint =
        Paint().apply {
            shader = this@Lamplight.shader
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
    // The same light in rings, for things that move through the finished scene and can't be painted over.
    private val rings =
        Array(RINGS + 1) {
            val d = it / RINGS.toFloat()
            LightingColorFilter(if (d < .52f) tint(near, middle, ((d - .12f) / .4f).coerceIn(0f, 1f)) else tint(middle, far, (d - .52f) / .48f), 0)
        }

    fun fall(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) = canvas.drawRect(left, top, right, bottom, paint)

    /** What it leaves of the colours at one place. */
    fun at(px: Float, py: Float): ColorFilter =
        rings[(kotlin.math.hypot(px - x, py - y) / reach * RINGS + .5f).toInt().coerceAtMost(RINGS)]

    private companion object {
        const val RINGS = 24
    }
}

// SVG paths describe the unposed pieces. Parse each literal once, never transform the shared path.
private val outlines = java.util.concurrent.ConcurrentHashMap<String, Path>()

internal fun outline(d: String): Path =
    outlines[d] ?: PathParser.createPathFromPathData(d)!!.also { outlines[d] = it }

/**
 * One sketch per composition or bitmap job. Coordinates are local to each illustration. A [scene] brings its own light and
 * its own ground, so its outlines stay dark. Everything else stands straight on the page, which may be dark itself.
 */
internal open class Sketch(val p: Palette, scene: Boolean = false) {
    lateinit var c: Canvas
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    val candy = p.roomStyle == RoomStyle.Candy
    val botanical = p.roomStyle == RoomStyle.Botanical
    val ink = p.paints.pen.toArgb()
    val sage = p.paints.sage.toArgb()
    val butter = p.paints.butter.toArgb()
    val peach = p.paints.peach.toArgb()
    val sky = p.paints.sky.toArgb()
    val rose = p.paints.rose.toArgb()
    val lilac = p.paints.lavender.toArgb()
    val card = p.paints.card.toArgb()
    val rim = if (p.isDark && !scene) p.paints.rim.toArgb() else if (candy) ink else P.umber
    val line = if (candy) 5f else if (botanical) 2.4f else 3.4f
    /** The light that falls on whatever is painted next, or null where a colour shows as it is. */
    var glaze: ColorFilter? = null

    private fun brush(color: Int, width: Float = 0f, shader: Shader? = null): Paint {
        paint.shader = shader
        paint.colorFilter = glaze
        paint.color = color
        paint.style = if (width == 0f) Paint.Style.FILL else Paint.Style.STROKE
        paint.strokeWidth = width
        return paint
    }

    inline fun at(
        x: Float,
        y: Float,
        sx: Float = 1f,
        sy: Float = sx,
        angle: Float = 0f,
        draw: () -> Unit,
    ) {
        c.save()
        c.translate(x, y)
        if (angle != 0f) c.rotate(angle)
        c.scale(sx, sy)
        draw()
        c.restore()
    }

    inline fun both(draw: () -> Unit) {
        draw()
        at(0f, 0f, -1f, 1f) { draw() }
    }

    fun oval(
        x: Float,
        y: Float,
        rx: Float,
        ry: Float,
        color: Int,
        border: Int = 0,
        weight: Float = line,
        shader: Shader? = null,
    ) {
        c.drawOval(x - rx, y - ry, x + rx, y + ry, brush(color, shader = shader))
        if (border != 0) c.drawOval(x - rx, y - ry, x + rx, y + ry, brush(border, weight))
    }

    fun box(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
        color: Int,
        border: Int = 0,
        weight: Float = line,
        shader: Shader? = null,
    ) {
        c.drawRoundRect(x, y, x + w, y + h, r, r, brush(color, shader = shader))
        if (border != 0) c.drawRoundRect(x, y, x + w, y + h, r, r, brush(border, weight))
    }

    /** Part of an ellipse's edge, from [start] degrees. [square] ends meet a second arc without a bump. */
    fun arc(
        x: Float,
        y: Float,
        rx: Float,
        ry: Float,
        start: Float,
        sweep: Float,
        color: Int,
        weight: Float,
        shader: Shader? = null,
        square: Boolean = false,
    ) {
        val brush = brush(color, weight, shader)
        if (square) brush.strokeCap = Paint.Cap.BUTT
        c.drawArc(x - rx, y - ry, x + rx, y + ry, start, sweep, false, brush)
        brush.strokeCap = Paint.Cap.ROUND
    }

    fun shape(
        d: String,
        color: Int,
        border: Int = 0,
        weight: Float = line,
        shader: Shader? = null,
    ) {
        shape(outline(d), color, border, weight, shader)
    }

    fun shape(
        path: Path,
        color: Int,
        border: Int = 0,
        weight: Float = line,
        shader: Shader? = null,
    ) {
        c.drawPath(path, brush(color, shader = shader))
        if (border != 0) c.drawPath(path, brush(border, weight))
    }

    fun stroke(d: String, color: Int, weight: Float = 3f) =
        c.drawPath(outline(d), brush(color, weight))

    fun stroke(path: Path, color: Int, weight: Float) = c.drawPath(path, brush(color, weight))

    /** The same stroke somewhere else. */
    fun stroke(d: String, x: Float, y: Float, color: Int, weight: Float) = at(x, y) { stroke(d, color, weight) }

    /** The same stroke, lowered to [y]. Saves a canvas transform for a single line. */
    fun stroke(d: String, y: Float, color: Int, weight: Float) = at(0f, y) { stroke(d, color, weight) }

    fun dash(x: Float, y: Float, xx: Float, yy: Float, color: Int, weight: Float = 3f) =
        c.drawLine(x, y, xx, yy, brush(color, weight))

    /** [count] separate lines in one go, four numbers each. */
    fun lines(ends: FloatArray, count: Int, color: Int, weight: Float) =
        c.drawLines(ends, 0, count * 4, brush(color, weight))

    /** [count] round dots in one go, two numbers each. */
    fun dots(centers: FloatArray, count: Int, color: Int, weight: Float) =
        c.drawPoints(centers, 0, count * 2, brush(color, weight))

    fun heart(x: Float, y: Float, s: Float, color: Int, angle: Float = 0f, border: Int = 0) {
        at(x, y, s, angle = angle) {
            shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", color, border, 2f)
            stroke("M-9,-3 Q-8,-7 -5,-7", fade(P.icing, 200), 2f)
        }
    }

    fun star(
        x: Float,
        y: Float,
        s: Float,
        color: Int = P.lemon,
        angle: Float = 0f,
        border: Int = 0,
    ) {
        at(x, y, s, angle = angle) {
            shape(
                "M-3,-11 Q0,-18 3,-11 L6,-5 L12,-4 Q19,-3 13,3 L8,7 L9,13 Q10,19 4,16 L0,13 L-6,16 Q-12,19 -10,12 L-9,7 L-14,2 Q-20,-4 -13,-5 L-6,-6Z",
                color,
                border,
                2.5f,
            )
            stroke("M-3,-4 L0,-10", fade(P.icing, 190), 2.3f)
        }
    }

    fun shine(x: Float, y: Float, s: Float, color: Int = P.icing) {
        at(x, y, s) { shape("M0,-15 Q2,-2 11,0 Q2,2 0,15 Q-2,2 -11,0 Q-2,-2 0,-15Z", color) }
    }

    fun leaf(x: Float, y: Float, s: Float, angle: Float, color: Int = P.grass, border: Int = 0) {
        at(x, y, s, angle = angle) {
            shape("M0,1 Q-22,-19 0,-37 Q21,-15 0,1Z", color, border, 2.4f)
            stroke("M0,0 Q-3,-20 0,-26 M-1,-9 L6,-17", fade(P.moss, 190), 2f)
        }
    }

    fun daisy(x: Float, y: Float, s: Float, color: Int = P.icing) {
        at(x, y, s) {
            for (i in 0..5) at(0f, 0f, angle = i * 60f) {
                oval(0f, -9f, 5.8f, 9f, color, fade(P.crust, 100), 1f)
            }
            oval(0f, 0f, 6f, 6f, P.marigold)
            oval(-2f, -2f, 2f, 2f, P.lemon)
        }
    }

    fun bubble(x: Float, y: Float, s: Float) {
        at(x, y, s) {
            oval(0f, 0f, 14f, 14f, fade(P.dew, 110), P.icing, 2.4f)
            stroke("M-9,-3 Q-7,-10 -1,-10", P.icing, 3.5f)
            stroke("M3,10 Q8,9 10,3", rose, 3f)
        }
    }
}
