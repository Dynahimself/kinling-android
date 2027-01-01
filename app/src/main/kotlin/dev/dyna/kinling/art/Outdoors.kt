package dev.dyna.kinling.art

import android.graphics.*
import dev.dyna.kinling.net.Room
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

internal const val TAU = 6.2831855f

/** What is left of a number after its whole part. Keeps a loop going forever. */
internal fun frac(v: Float) = v - floor(v)

/** From 0 to 1 and gentle at both ends. */
internal fun ease(v: Float) = v.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

internal fun mix(a: Float, b: Float, part: Float) = a + (b - a) * part

internal fun veil(color: Int, amount: Float) = fade(color, (amount * 255).toInt().coerceIn(0, 255))

/**
 * The sky, the wind and the weather. Where everything is follows from the time alone, so the same moment always looks
 * the same, and a frame has nothing to remember and nothing to allocate.
 */
internal open class Outdoors(room: Room, light: Daylight, p: Palette, weather: SpaceWeather, decor: RoomDecor) : Backdrop(room, light, p, weather, decor) {
    protected var t = 0f
    private val nobody = RoomImpulse()
    protected var impulse = nobody
        private set
    /** How hard somebody just pushed the air around. */
    private var push = 0f
    private val force = floatArrayOf(1f, .7f, .82f, .5f)[weather.ordinal]

    private val spots = FloatArray(4 * 40)
    private val xs = FloatArray(STEPS + 1)
    private val ys = FloatArray(STEPS + 1)
    private val band = Path()
    protected var penX = 0f
    protected var penY = 0f

    private val glow = pool(P.lemon, 190, 60f)
    private val moonlight = pool(P.icing, 120, 60f)
    private val fluff = RadialGradient(0f, 0f, 60f, intArrayOf(P.icing, fade(P.icing, 190), fade(P.icing, 0)), floatArrayOf(0f, .36f, 1f), Shader.TileMode.CLAMP)
    private val trail = LinearGradient(0f, 0f, 92f, 0f, fade(P.icing, 235), fade(P.icing, 0), Shader.TileMode.CLAMP)
    private val cloud = tint(if (night) tint(P.twilight, P.icing, .34f) else if (evening) tint(peach, P.icing, .5f) else P.icing, P.slate,
        if (rainy) (if (night) .3f else .26f) else 0f)
    private val belly = tint(cloud, if (night) P.night else if (evening) P.dusk else if (rainy) P.slate else P.denim, if (rainy) .34f else .26f)
    private val blossoms = intArrayOf(P.pink, tint(P.pink, P.icing, .42f), tint(P.pink, P.icing, .72f))
    private val leaves = intArrayOf(P.grass, P.lime, P.marigold)
    private val drop = if (night) tint(P.denim, P.icing, .5f) else tint(P.slate, P.icing, if (p.isDark) .7f else .28f)

    fun now(time: Float, tapped: RoomImpulse?) {
        t = time
        impulse = tapped ?: nobody
        impulse.settle(time)
        push = impulse.energy(if (yard) RoomProp.TREE else RoomProp.WINDOW)
    }

    /** How hard it blows at [x]: about half on average, past one in a gust. It gets to the left of a room first. */
    protected fun wind(x: Float): Float {
        val at = t - x * .0021f
        val u = frac(at / 8.3f + .6f)
        val gust = if (u < .32f) sin(u / .32f * PI.toFloat()).let { it * it } else 0f
        return (.42f + .22f * sin(at * .83f) + .14f * sin(at * 1.97f + 1.3f) + .62f * gust) * force + push * (1.35f + .4f * sin(at * 11f))
    }

    // -- Brushes ------------------------------------------------------------------------------

    /** One stroke that swells and tapers through [count] + 1 places, which [pen] visits one by one. */
    protected inline fun swoosh(count: Int, width: Float, color: Int, border: Int = 0, shader: Shader? = null, pen: (Float) -> Unit) {
        for (i in 0..count) {
            pen(i / count.toFloat())
            place(i)
        }
        ribbon(count, width, color, border, shader)
    }

    protected fun place(i: Int) {
        xs[i] = penX
        ys[i] = penY
    }

    /** The [i]th place along the outline: up one side of the stroke, and back down the other. */
    private fun side(i: Int, count: Int, width: Float) {
        val k = if (i <= count) i else count * 2 - i
        val from = max(0, k - 1)
        val to = min(count, k + 1)
        val dx = xs[to] - xs[from]
        val dy = ys[to] - ys[from]
        val reach = width * sin(PI.toFloat() * k / count) / max(.001f, hypot(dx, dy)) * if (i <= count) 1 else -1
        penX = xs[k] - dy * reach
        penY = ys[k] + dx * reach
    }

    protected fun ribbon(count: Int, width: Float, color: Int, border: Int, shader: Shader?) {
        band.rewind()
        side(0, count, width)
        band.moveTo(penX, penY)
        side(1, count, width)
        for (i in 2..count * 2) {
            val x = penX
            val y = penY
            side(i, count, width)
            band.quadTo(x, y, (x + penX) / 2, (y + penY) / 2)
        }
        band.close()
        shape(band, color, border, 1.5f, shader)
    }

    protected fun halo(x: Float, y: Float, s: Float, amount: Float) =
        at(x, y, s) { oval(0f, 0f, 60f, 60f, veil(P.icing, amount), shader = glow) }

    /** A seed on its parachute. */
    private fun seed(x: Float, y: Float, s: Float, angle: Float, amount: Float) = at(x, y, s, angle = angle) {
        stroke("M0,11 L0,0 M0,0 L-9,-6 M0,0 L-5,-10 M0,0 L0,-11.5 M0,0 L5,-10 M0,0 L9,-6", veil(P.icing, amount), 1.7f)
        oval(0f, 11.5f, 1.8f, 3f, veil(P.crust, amount))
    }

    /** Far away its faint outline is thinner than a hair, and costs as much as the petal. */
    protected fun petal(x: Float, y: Float, s: Float, angle: Float, flip: Float, hue: Int, amount: Float, far: Boolean = false) =
        at(x, y, s * flip, s, angle) { shape(PETAL, veil(blossoms[hue % 3], amount), if (far) 0 else veil(P.berry, amount * .34f), 1.3f) }

    protected fun greenery(x: Float, y: Float, s: Float, angle: Float, flip: Float, hue: Int, amount: Float) =
        at(x, y, s * flip, s, angle) {
            shape("M0,17 Q-19,0 0,-18 Q19,2 0,17Z", veil(leaves[hue % 3], amount), veil(P.moss, amount * .7f), 1.6f)
            stroke("M0,14 Q-2,0 0,-9", veil(P.moss, amount * .7f), 1.6f)
        }

    protected fun flake(x: Float, y: Float, s: Float, angle: Float, amount: Float) =
        at(x, y, s, angle = angle) { stroke(FLAKE, veil(P.icing, amount), 2f) }

    /** A warm little light that breathes: a wide glow, and a seed of light in it. */
    protected fun firefly(x: Float, y: Float, s: Float, beat: Float) {
        shining()
        val on = .28f + .72f * beat * beat
        halo(x, y, .34f * s, on)
        oval(x, y, 2.7f * s, 2.7f * s, veil(P.icing, .45f + .55f * beat))
        oval(x, y, 1.9f * s, 1.9f * s, veil(P.lemon, .6f + .4f * beat))
    }

    // -- Behind the window, or above the hills ------------------------------------------------

    /** Painted before the walls, which cover everything but the window or the sky. */
    fun behind() {
        glaze = if (yard) null else pane()
        if (yard) box(-180f, -120f, 980f, 460f, 0f, sky, shader = skyLight)
        else box(180f, 32f, 240f, 174f, 0f, sky, shader = skyLight)
        if (late) stars()
        val x = if (yard) 356f else 350f
        val y = if (yard) 62f else 78f
        outside(x, y)
        if (night) moon(x, y) else sun(x, y)
        if (late && !rainy && !snowy) shootingStar()
        clouds()
        if (yard) {
            outside(300f, 120f)
            fallBehind(-180f, -30f, 960f, 250f, 2f)
        } else {
            outside(300f, 120f)
            hills()
            fallBehind(178f, 26f, 244f, 182f, 1f)
            if (rainy) drops()
        }
        shining()
    }

    private fun pane(): ColorFilter? {
        outside(300f, 120f)
        return glaze
    }

    private fun stars() {
        val count = (if (yard) 34 else 20) / if (rainy) 3 else 1
        for (i in 0 until count) {
            val x = if (yard) -60f + i * 163 % 720 else 190f + i * 83 % 220
            val y = if (yard) -6f + i * 67 % 128 else 41f + i * 37 % 76
            val twinkle = .5f + .5f * sin(t * (1.1f + i % 5 * .34f) + i * 2.4f)
            outside(x, y)
            shine(x, y, (.2f + i % 4 * .07f) * (.72f + .4f * twinkle), veil(if (i % 3 == 0) butter else P.icing, (if (night) .42f else .26f) + .5f * twinkle))
        }
    }

    /** Once in a while, and gone in a second. Worth a wish. */
    private fun shootingStar() {
        val u = (t % 11f - 3.4f) / 1.15f
        if (u !in 0f..1f) return
        val turn = (t / 11f).toInt() % 3
        // Past the moon, never across it: one wouldn't see the star for the light.
        val x = (if (yard) 348f - turn * 58 else 322f - turn * 14) - u * (if (yard) 190f else 120f)
        val y = (if (yard) 4f else 42f) + turn * 7 + u * (if (yard) 74f else 52f)
        val amount = sin(u * PI.toFloat())
        shining()
        at(x, y, if (yard) 1f else .84f, angle = -21f) {
            shape("M0,-2.2 L92,0 L0,2.2 Q-3.4,0 0,-2.2Z", veil(P.icing, amount), shader = trail)
            shine(0f, 0f, .62f, veil(P.icing, amount))
        }
    }

    private fun moon(x: Float, y: Float) {
        at(x, y, 1.7f) { oval(0f, 0f, 60f, 60f, veil(P.icing, (if (rainy) .34f else .62f) + .1f * sin(t * .7f)), shader = moonlight) }
        at(x, y, angle = 3f * sin(t * .35f)) {
            shape("M10,-26 C-28,-35 -40,24 2,28 Q21,30 29,9 C7,21 -12,-10 10,-26Z", if (rainy) tint(butter, P.denim, .4f) else butter)
            stroke("M-15,-8 Q-17,12 -1,20", fade(P.icing, 130), 3f)
            oval(-9f, 9f, 2.6f, 2.6f, fade(P.marigold, 70))
            oval(-3f, 17f, 1.8f, 1.8f, fade(P.marigold, 70))
        }
    }

    private fun sun(x: Float, y: Float) {
        // Rain and snow leave a pale disc behind the clouds.
        val pale = rainy || snowy
        val warm = if (evening) P.coral else P.lemon
        at(x, y, 1.45f + .09f * sin(t * .9f)) { oval(0f, 0f, 60f, 60f, veil(P.icing, if (pale) .34f else .72f), shader = glow) }
        if (!pale) at(x, y, angle = t * 5f) {
            val reach = 1f + .035f * sin(t * 1.7f)
            at(0f, 0f, reach) { stroke(RAYS, if (evening) P.coral else P.lemon, 4f) }
            at(0f, 0f, 1.12f, angle = 15f) { stroke(RAYS, veil(if (evening) P.coral else P.lemon, .42f), 2.4f) }
        }
        at(x, y) {
            oval(0f, 0f, 25f, 25f, if (pale) tint(warm, skyTop, .36f) else warm, if (pale) 0 else P.icing, 2f)
            stroke("M-15,-8 Q-9,-17 2,-17", veil(P.icing, if (pale) .3f else .8f), 3f)
            if (candy) {
                both { oval(10f, 0f, 2f, 4f * if (t % 5.3f in 4.9f..5.06f) .15f else 1f, ink) }
                stroke("M-4,3 Q0,9 4,3", ink, 2f)
            }
        }
    }

    /** Two layers. The small ones further up take their time. */
    private fun clouds() {
        val more = if (rainy || snowy) 2 else 0
        val count = (if (yard) 7 else 4) + more
        val from = if (yard) -300f else 110f
        val span = if (yard) 1200f else 380f
        for (i in 0 until count) {
            val far = i % 2 == 1
            val s = (if (yard) 1f else .74f) * if (far) .62f + i % 3 * .07f else .84f + i % 3 * .11f
            val x = from + frac(i * .3819f + .1f + t * (if (far) 3.2f else 5.6f) * (.55f + force * .5f) / span) * span
            val y = if (yard) (if (far) 44f + i * 29 % 38 else 92f + i * 23 % 30) else if (far) 64f + i * 7 % 15 else 88f + i * 11 % 26
            val amount = (if (far) .62f else .93f) * if (night) (if (far) .5f else .78f) else 1f
            outside(x, y)
            at(x, y + 1.6f * sin(t * .4f + i), if (i % 4 == 2) -s else s, s) {
                shape(if (i % 3 == 1) SMALL_CLOUD else CLOUD, veil(cloud, amount))
                shape(if (i % 3 == 1) SMALL_SHADE else SHADE, veil(belly, amount * .7f))
            }
        }
    }

    /** Whatever falls or drifts in the distance. [crowd] is how much there is of it. */
    private fun fallBehind(x: Float, y: Float, b: Float, h: Float, crowd: Float) {
        when (weather) {
            SpaceWeather.BREEZY -> if (!yard) {
                windLine(196f, 76f, 210f, 6.4f, 0f, 2.3f)
                windLine(188f, 112f, 220f, 7.9f, .48f, 1.9f)
                seeds(5, x, y + 8, b, h - 20, .84f, .1f)
            }
            SpaceWeather.RAINY -> {
                falling()
                rain((17 * crowd).toInt(), x, y, b, h, 15f, 1.5f, veil(drop, .5f), 1.5f, .2f)
                if (!yard) rain(15, x, y, b, h, 25f, 1.9f, veil(drop, .82f), 2.3f, .7f)
            }
            SpaceWeather.PETALS ->
                if (late) { if (!yard) fireflies(8, x + 14, y + 16, b - 28, h - 40, .8f, .3f) }
                else petals((if (yard) 8 else 13), x, y, b, h, if (yard) .46f else .78f, .3f)
            SpaceWeather.SNOWY -> {
                falling()
                snow((16 * crowd).toInt(), x, y, b, h, 2.6f, .05f, .7f, .1f)
                if (!yard) {
                    snow(13, x, y, b, h, 4.8f, .075f, .95f, .4f)
                    flakes(5, x, y, b, h, .78f, .6f)
                }
            }
        }
    }

    /** A gust one can see: it draws itself through the air, turns a loop and lets go. */
    protected fun windLine(x: Float, y: Float, reach: Float, every: Float, phase: Float, width: Float, strength: Float = 1f, at: Float = -1f) {
        val u = if (at >= 0) at else frac(t / every + phase) * 1.9f
        if (u >= 1f) return
        val amount = sin(u * PI.toFloat()) * strength
        swoosh(STEPS, width, veil(P.icing, amount * .86f)) { k ->
            val s = u * 1.35f - .35f + k * .44f
            val turn = ease((s - .5f) / .26f) * TAU
            val loop = reach * .062f
            penX = x + s * reach + sin(turn) * loop
            penY = y + sin(s * 5.2f) * reach * .035f - (1 - cos(turn)) * loop
        }
    }

    protected fun seeds(count: Int, x: Float, y: Float, b: Float, h: Float, s: Float, seed: Float) {
        for (i in 0 until count) {
            val a = frac(i * .618034f + seed)
            val u = frac(a + t * (.045f + .02f * frac(i * .414f)) * (.7f + force * .4f))
            val rise = frac(i * .7549f + seed)
            val px = x - 20 + u * (b + 40)
            val py = y + rise * h - 24 * sin(u * 5f + i) - 10 * wind(px)
            outside(px, py)
            seed(px, py, s * (.8f + .35f * rise), 24f + 15 * sin(t * 1.3f + i * 2), min(1f, min(u, 1 - u) * 10) * .96f)
        }
    }

    protected fun petals(count: Int, x: Float, y: Float, b: Float, h: Float, s: Float, seed: Float) {
        for (i in 0 until count) {
            val a = frac(i * .618034f + seed)
            val e = frac(i * .7549f + seed * 1.7f)
            val u = frac(e + t * (.052f + .03f * a))
            val px = x + frac(a + u * .55f) * b + 15 * sin(t * (.8f + .5f * e) + i * 1.9f)
            val py = y + u * h + 7 * sin(t * 1.7f + i)
            outside(px, py)
            petal(px, py, s * (.75f + .5f * a), i * 67f + t * (26 + 30 * e), cos(t * (1.1f + a) + i * 1.3f).let { if (abs(it) < .22f) .22f else it }, i,
                min(1f, min(u, 1 - u) * 9), s < .6f)
        }
    }

    protected fun fireflies(count: Int, x: Float, y: Float, b: Float, h: Float, s: Float, seed: Float) {
        for (i in 0 until count) {
            val a = frac(i * .618034f + seed)
            val e = frac(i * .7549f + seed * 2.1f)
            val px = x + a * b + 24 * sin(t * (.33f + .2f * e) + i * 2.1f) + 9 * sin(t * .9f + i)
            val py = y + e * h + 17 * sin(t * (.41f + .2f * a) + i * 1.3f)
            firefly(px, py, s * (.8f + .45f * e), .5f + .5f * sin(t * (1.3f + .8f * a) + i * 2.7f))
        }
    }

    protected fun rain(count: Int, x: Float, y: Float, b: Float, h: Float, length: Float, pace: Float, color: Int, width: Float, seed: Float) {
        val lean = .15f + .07f * wind(300f)
        for (i in 0 until count) {
            val u = frac(i * .7549f + seed * 2.3f + t * pace * (.86f + .28f * frac(i * .414f)))
            val px = x - h * lean + (i + frac(i * .618034f + seed)) / count * (b + h * lean) + u * h * lean
            val py = y - length + u * (h + length)
            spots[i * 4] = px
            spots[i * 4 + 1] = py
            spots[i * 4 + 2] = px + length * lean
            spots[i * 4 + 3] = py + length
        }
        lines(spots, count, color, width)
    }

    protected fun snow(count: Int, x: Float, y: Float, b: Float, h: Float, width: Float, pace: Float, amount: Float, seed: Float) {
        for (i in 0 until count) {
            val a = frac(i * .618034f + seed)
            val u = frac(i * .7549f + seed * 1.9f + t * pace * (.8f + .5f * a))
            spots[i * 2] = x + frac(a + u * .16f * (1 + force)) * b + 7 * sin(t * (.7f + a) + i)
            spots[i * 2 + 1] = y - 8 + u * (h + 16)
        }
        dots(spots, count, veil(P.icing, amount), width)
    }

    protected fun flakes(count: Int, x: Float, y: Float, b: Float, h: Float, s: Float, seed: Float) {
        for (i in 0 until count) {
            val a = frac(i * .618034f + seed)
            val u = frac(i * .7549f + seed * 1.3f + t * (.055f + .025f * a))
            val px = x + frac(a + u * .2f) * b + 13 * sin(t * (.6f + .4f * a) + i * 1.7f)
            val py = y + u * h
            falling()
            flake(px, py, s * (.75f + .5f * a), t * (18 + 22 * a) * (if (i % 2 == 0) 1 else -1) + i * 40, min(1f, min(u, 1 - u) * 9))
        }
    }

    /** They gather on the glass, grow too heavy and run. */
    private fun drops() {
        for (i in 0..15) {
            val a = frac(i * .618034f + .13f)
            val x = 192f + a * 216f
            val u = frac(i * .7549f + t * (.05f + .035f * frac(i * .414f)) * (1 + push * .6f))
            val from = 44f + frac(i * .4677f) * 92f
            val run = ((u - .7f) / .3f).coerceAtLeast(0f)
            val size = (1.9f + 2.5f * min(1f, u / .7f)) * if (i % 3 == 0) 1.2f else 1f
            val y = from + run * run * (206f - from)
            val sway = if (run > 0) 1.5f * sin(y * .16f + i) else 0f
            if (run > 0) dash(x, max(from, y - 40 * run), x + sway, y - size, veil(P.icing, .42f), size * .8f)
            oval(x + sway, y, size * .84f, size * 1.16f, veil(tint(P.dew, P.icing, .3f), .78f), veil(P.slate, .5f), 1f)
            oval(x + sway - size * .28f, y - size * .4f, size * .26f, size * .34f, P.icing)
        }
    }

    // -- The whole yard -----------------------------------------------------------------------

    /** Across the lawn and everything that stands on it. */
    protected fun weatherInTheYard() {
        outside(300f, 250f)
        when (weather) {
            SpaceWeather.BREEZY -> {
                windLine(64f, 150f, 430f, 7.2f, .02f, 3f, .8f)
                windLine(20f, 262f, 470f, 9.4f, .5f, 3.2f, .8f)
                windLine(150f, 322f, 400f, 8.1f, .78f, 2.6f, .62f)
                seeds(10, -90f, 76f, 780f, 300f, 1.15f, .2f)
            }
            SpaceWeather.RAINY -> {
                falling()
                ripples()
                rain(34, -180f, -30f, 960f, 440f, 27f, 1.25f, veil(drop, .62f), 2f, .4f)
                rain(22, -180f, -30f, 960f, 480f, 42f, 1.5f, veil(P.icing, .52f), 2.8f, .9f)
                splashes()
            }
            SpaceWeather.PETALS -> if (!late) petals(20, -160f, -20f, 920f, 470f, .84f, .7f)
            SpaceWeather.SNOWY -> {
                falling()
                snow(40, -180f, -20f, 960f, 480f, 4.6f, .05f, .92f, .3f)
                snow(20, -180f, -20f, 960f, 480f, 8f, .066f, .94f, .8f)
                flakes(9, -140f, -20f, 880f, 480f, 1.15f, .5f)
            }
        }
        shining()
    }

    private fun ripples() {
        for (i in 0 until PUDDLES.size / 3) if (!taken || i * 3 != DRY) for (k in 0..2) {
            val beat = t * (.62f + .07f * i) + k * .333f + i * .21f
            val u = frac(beat)
            val turn = floor(beat)
            val reach = PUDDLES[i * 3 + 2]
            val x = PUDDLES[i * 3] + (frac(turn * .618f + k * .37f + i * .2f) - .5f) * reach * .8f
            val y = PUDDLES[i * 3 + 1] + (frac(turn * .7549f + k * .3f) - .5f) * reach * .16f
            val r = reach * (.06f + .36f * u)
            arc(x, y, r, r * .27f, 0f, 360f, veil(P.icing, (1 - u) * .95f), 2.4f)
            if (u < .2f) dash(x, y - 2, x, y - 10 * sin(u * 15.7f) - 2, veil(P.icing, .9f), 2.2f)
        }
    }

    private fun splashes() {
        for (i in 0..8) {
            val beat = t * 1.9f + i * .618f
            val u = frac(beat) * 2.2f
            if (u >= 1f) continue
            val x = -40f + frac(floor(beat) * .7549f + i * .414f) * 680f
            at(x, 290f + frac(floor(beat) * .618f + i * .31f) * 140f, .5f + .7f * u) {
                stroke("M-3,0 Q-8,-9 -12,-5 M3,0 Q8,-9 12,-5 M0,-2 V-9", veil(P.icing, (1 - u) * .8f), 2.2f)
            }
        }
    }

    /** So near that it passes in front of the kid, and sparse enough to leave its face alone. */
    fun near() {
        if (!yard) return
        outside(300f, 250f)
        when (weather) {
            SpaceWeather.BREEZY -> seeds(2, -60f, 180f, 720f, 200f, 1.7f, .55f)
            SpaceWeather.RAINY -> {
                falling()
                rain(11, -180f, -30f, 960f, 500f, 58f, 1.7f, veil(P.icing, .42f), 3.2f, .33f)
            }
            SpaceWeather.PETALS -> if (late) for (side in 0..1) fireflies(2, 14f + side * 448f, 170f, 124f, 200f, 1.3f, .85f + side * .3f) else petals(5, -160f, -30f, 920f, 500f, 1.4f, .15f)
            SpaceWeather.SNOWY -> {
                falling()
                // Out of focus, as anything is that falls right past one's nose.
                for (i in 0..8) {
                    val a = frac(i * .618034f + .55f)
                    val u = frac(i * .7549f + t * (.075f + .04f * a))
                    at(-120f + frac(a + u * .24f) * 840f + 16 * sin(t * (.7f + a) + i), -30f + u * 510f, .15f + .09f * frac(i * .414f)) {
                        oval(0f, 0f, 60f, 60f, veil(P.icing, .9f), shader = fluff)
                    }
                }
            }
        }
        shining()
    }

    protected companion object {
        const val STEPS = 14
        const val RAYS = "M0,-31 V-37 M15.5,-26.8 L18.5,-32 M26.8,-15.5 L32,-18.5 M31,0 H37 M26.8,15.5 L32,18.5 M15.5,26.8 L18.5,32 M0,31 V37 " +
            "M-15.5,26.8 L-18.5,32 M-26.8,15.5 L-32,18.5 M-31,0 H-37 M-26.8,-15.5 L-32,-18.5 M-15.5,-26.8 L-18.5,-32"
        const val CLOUD = "M-62,2 C-82,2 -84,-22 -62,-24 C-66,-44 -40,-54 -28,-40 C-20,-66 18,-66 24,-41 C40,-52 62,-38 55,-21 C78,-21 78,2 60,2Z"
        const val SHADE = "M-62,2 C-74,2 -79,-7 -75,-15 C-60,-6 -46,-16 -32,-8 C-14,-19 2,-6 16,-11 C34,-18 46,-6 70,-12 C73,-5 68,2 60,2Z"
        const val SMALL_CLOUD = "M-44,2 C-62,2 -60,-18 -42,-18 C-40,-38 -12,-42 -6,-27 C6,-40 32,-32 30,-15 C50,-16 50,2 36,2Z"
        const val SMALL_SHADE = "M-44,2 C-54,2 -58,-5 -55,-11 C-42,-4 -30,-12 -16,-5 C0,-13 14,-4 44,-10 C47,-4 44,2 36,2Z"
    }
}
