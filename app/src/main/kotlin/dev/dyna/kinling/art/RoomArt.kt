package dev.dyna.kinling.art

import android.graphics.*
import android.graphics.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.dyna.kinling.net.Room
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import java.time.Duration
import java.time.LocalTime
import kotlin.math.*
import kotlinx.coroutines.delay

enum class Daylight {
    Morning,
    Afternoon,
    Evening,
    Night;

    companion object {
        fun at(hour: Int = LocalTime.now().hour) =
            when (hour) {
                in 6..10 -> Morning
                in 11..16 -> Afternoon
                in 17..20 -> Evening
                else -> Night
            }
    }
}

/** A single wake-up at the next lighting change. No frames are requested between changes. */
@Composable
internal fun roomLight(): Daylight {
    val life = LocalLifecycleOwner.current.lifecycle
    return produceState(Daylight.at(), life) {
            life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val now = LocalTime.now()
                    value = Daylight.at(now.hour)
                    val boundary =
                        when (value) {
                            Daylight.Morning -> 11
                            Daylight.Afternoon -> 17
                            Daylight.Evening -> 21
                            Daylight.Night -> 6
                        }
                    val delta = Duration.between(now, LocalTime.of(boundary, 0))
                    delay((if (delta.isNegative) delta.plusDays(1) else delta).toMillis() + 1)
                }
            }
        }
        .value
}

/**
 * A kid at home. The room lives on its own clock unless it is given one, and stands still while it is [covered] or out
 * of sight. With a [clock] that never moves it is a picture, painted once. With a [hangout] the kid has the whole room
 * to itself, and without one it stands in the middle of it.
 */
@Composable
fun Playroom(
    room: Room,
    light: Daylight,
    kid: Portrait,
    modifier: Modifier,
    clock: FloatState? = null,
    weather: SpaceWeather = SpaceWeather.BREEZY,
    impulse: RoomImpulse? = null,
    covered: Boolean = false,
    hangout: Hangout? = null,
    act: Act = Act.POSE,
    decor: RoomDecor = RoomDecor.classic(room),
) {
    val p = palette
    val art = remember(room, light, p, weather, decor) { RoomArt(room, light, p, weather, decor) }
    var onScreen by remember { mutableStateOf(true) }
    val time = clock ?: roomClock(onScreen && !covered, impulse, hangout)
    val placement =
        if (clock != null) modifier
        else modifier.onGloballyPositioned { onScreen = it.isAttached && !it.boundsInWindow().isEmpty }
    Box(placement, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            val canvas = drawContext.canvas.nativeCanvas
            if (clock === frozen) art.drawOnce(canvas, size.width, size.height)
            else art.draw(canvas, size.width, size.height, time.floatValue, impulse)
        }
        val painter = remember(kid, p) { KinlingArt(kid, p) }
        val description = kid.description()
        if (hangout == null) Canvas(Modifier.matchParentSize().semantics { contentDescription = description }) {
            // A little air over its head and under its feet. A perch still hangs from the ceiling.
            val air = .06f * size.height + 12.dp.toPx()
            translate(top = air) {
                painter.draw(drawContext.canvas.nativeCanvas, size.width, .88f * size.height - 12.dp.toPx(), time.floatValue, act = act, above = air)
            }
        }
        else {
            val density = LocalDensity.current
            val floor = remember { Floor() }
            fun Hangout.stage() = with(density) { stage(floor.size.width.toFloat(), floor.size.height.toFloat(), 12.dp.toPx(), 38.dp.toPx()) }
            // Whoever has just hatched or grown is somebody new, in a room that is as large as it was and won't say so again.
            SideEffect { hangout.stage() }
            // How much floor there is has to be known before anybody can go anywhere, so that isn't left to the drawing.
            Canvas(Modifier.matchParentSize().onSizeChanged {
                floor.size = it
                hangout.stage()
            }.clipToBounds().graphicsLayer().semantics { contentDescription = description }) {
                val now = time.floatValue
                hangout.settle(now, impulse)
                painter.draw(drawContext.canvas.nativeCanvas, hangout.rig, hangout.x, hangout.y, hangout.size, now)
            }
        }
        if (art.closer) Canvas(Modifier.matchParentSize().graphicsLayer()) {
            art.drawNear(drawContext.canvas.nativeCanvas, size.width, size.height, time.floatValue, impulse)
        }
    }
}

/** How large the picture turned out last. Nobody composes because of it. */
private class Floor {
    var size = IntSize.Zero
}

/**
 * One of the four rooms in one light and one weather, done up as the family likes it. What never moves is painted once into a bitmap with a hole where
 * the sky shows. Every frame paints the sky, the bitmap, and then whatever the wind, the tap or the kettle is moving.
 */
class RoomArt(room: Room, light: Daylight, palette: Palette, weather: SpaceWeather = SpaceWeather.BREEZY, decor: RoomDecor = RoomDecor.classic(room)) {
    private val scene = RoomLife(room, light, palette, weather, decor)
    private var backdrop: Bitmap? = null
    private val place = Matrix()

    /** Painted this often, for whoever wants to know that a moving room leaves its walls alone. */
    internal var painted = 0
        private set

    /** Some weather also passes in front of the kid, and whatever stands in the front corner does too. */
    val closer = room == Room.backyard || decor.toy != RoomToy.CLASSIC

    /** [time] in seconds. After the first one at this size, a frame allocates nothing. */
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float = 0f, impulse: RoomImpulse? = null) {
        if (enlarged(canvas)) {
            drawOnce(canvas, width, height, time, impulse)
            return
        }
        val walls = walls(width, height) ?: return
        scene.c = canvas
        scene.handy = true
        scene.now(time, impulse)
        canvas.save()
        canvas.clipRect(0f, 0f, width, height)
        staged(width, height) { scene.behind() }
        canvas.drawBitmap(walls, 0f, 0f, null)
        staged(width, height) { scene.front() }
        canvas.restore()
    }

    /** A bitmap made for these units would be blurred by a canvas that enlarges them, such as a widget's. */
    private fun enlarged(canvas: Canvas): Boolean {
        if (canvas.isHardwareAccelerated) return false
        @Suppress("DEPRECATION") canvas.getMatrix(place)
        return abs(place.mapRadius(1f) - 1) > .01f
    }

    /**
     * The same picture without keeping anything for a second one, sharp on a canvas of any scale. A frame on the home screen
     * says for itself how large the room is in it, and where its ceiling starts.
     */
    fun drawOnce(canvas: Canvas, width: Float, height: Float, time: Float = 0f, impulse: RoomImpulse? = null,
        scale: Float = zoom(width, height), ceiling: Float = height / 2 - 225 * scale) {
        fun staged(paint: () -> Unit) = scene.at(width / 2 - 300 * scale, ceiling, scale) { paint() }
        scene.c = canvas
        scene.handy = false
        scene.now(time, impulse)
        canvas.save()
        canvas.clipRect(0f, 0f, width, height)
        staged { scene.behind() }
        // The walls keep their window open, so they need a sheet of their own.
        canvas.saveLayer(0f, 0f, width, height, null)
        staged { scene.walls() }
        canvas.restore()
        staged { scene.front() }
        canvas.restore()
    }

    /** Only what stands in the front corner, on any other floor: [x] and [y] are where it stands, [scale] how large a unit is. */
    fun drawCorner(canvas: Canvas, x: Float, y: Float, scale: Float) {
        scene.c = canvas
        scene.handy = false
        scene.now(0f, null)
        scene.at(x - CORNER_X * scale, y - CORNER_Y * scale, scale) { scene.corner() }
    }

    /** The front corner and the nearest petals and flakes, for a canvas in front of the kid. */
    fun drawNear(canvas: Canvas, width: Float, height: Float, time: Float = 0f, impulse: RoomImpulse? = null) {
        scene.c = canvas
        scene.handy = backdrop != null && !enlarged(canvas)
        scene.now(time, impulse)
        canvas.save()
        canvas.clipRect(0f, 0f, width, height)
        staged(width, height) {
            scene.corner()
            scene.near()
        }
        canvas.restore()
    }

    private inline fun staged(width: Float, height: Float, paint: () -> Unit) {
        val scale = zoom(width, height)
        scene.at(width / 2 - 300 * scale, height / 2 - 225 * scale, scale) { paint() }
    }

    /** Only when the room opens or its window changes size. */
    private fun walls(width: Float, height: Float): Bitmap? {
        val w = ceil(width).toInt()
        val h = ceil(height).toInt()
        val old = backdrop
        if (old != null && old.width == w && old.height == h) return old
        if (w <= 0 || h <= 0) return null
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        scene.c = Canvas(image)
        staged(width, height) { scene.walls() }
        scene.cut(zoom(width, height))
        painted++
        backdrop = image
        return image
    }

    companion object {
        internal fun zoom(width: Float, height: Float) = maxOf(height / 450, width / 940)

        /** From a place on the picture to the room's own units, which is how a finger finds the teapot. */
        fun across(x: Float, width: Float, height: Float) = 300 + (x - width / 2) / zoom(width, height)

        fun down(y: Float, width: Float, height: Float) = 225 + (y - height / 2) / zoom(width, height)

        /** The kid is as tall as the picture. The room is too, unless the picture is so wide that it had to grow. */
        fun kid(width: Float, height: Float) = height / 450 / zoom(width, height)
    }
}

/** What everything in one room agrees on: its colours, and how much light there is where. */
internal open class RoomPaint(val room: Room, val light: Daylight, p: Palette, val weather: SpaceWeather, val decor: RoomDecor = RoomDecor.classic(room)) :
    Sketch(p, scene = true) {
    val night = light == Daylight.Night
    val evening = light == Daylight.Evening
    val late = night || evening
    /** The fairy lights, candles and lanterns are on. */
    val lit = late || p.isDark
    val yard = room == Room.backyard
    /** The front corner is. */
    val taken = decor.toy != RoomToy.CLASSIC
    val rainy = weather == SpaceWeather.RAINY
    val snowy = weather == SpaceWeather.SNOWY
    val blossom = weather == SpaceWeather.PETALS
    val wood = if (candy) rose else if (botanical) P.caramel else P.toast
    val edge = if (candy) ink else if (botanical) P.crust else tint(P.crust, P.toast, .35f)
    val w = if (candy) 4.8f else 2.7f
    val fabric = if (candy) rose else sage
    val wall =
        when (room) {
            Room.nursery -> if (botanical) sage else if (candy) lilac else butter
            Room.kitchen -> peach
            Room.bath -> sky
            Room.backyard -> sage
        }
    val skyTop =
        when (light) {
            Daylight.Morning -> tint(sky, P.dew, .88f)
            Daylight.Afternoon -> tint(P.dew, P.denim, .24f)
            Daylight.Evening -> P.dusk
            Daylight.Night -> P.twilight
        }.let {
            when (weather) {
                SpaceWeather.RAINY -> tint(it, if (late) P.night else P.slate, if (late) .4f else .42f)
                SpaceWeather.SNOWY -> tint(it, P.denim, if (late) .22f else .5f)
                SpaceWeather.PETALS -> if (late) it else tint(it, P.lilac, .1f)
                else -> it
            }
        }
    val skyBottom =
        when (light) {
            Daylight.Morning -> tint(P.milk, peach, .34f)
            Daylight.Afternoon -> tint(P.icing, P.dew, .2f)
            Daylight.Evening -> peach
            Daylight.Night -> P.denim
        }.let {
            when (weather) {
                SpaceWeather.RAINY -> tint(it, if (night) P.twilight else P.denim, .52f)
                SpaceWeather.SNOWY -> tint(it, P.lilac, if (late) .35f else .4f)
                SpaceWeather.PETALS -> if (late) it else tint(P.pink, P.icing, .44f)
                else -> it
            }
        }
    val skyWash = wash(skyTop, skyBottom, 10f, 238f)
    /** Snow in the shade is blue, or nobody would see it fall. */
    val drift = tint(tint(P.denim, P.icing, .62f), lilac, .2f)
    val lawn = if (snowy) drift else if (rainy) tint(sage, P.moss, .2f) else sage

    /**
     * After dark, and always in a dark theme, there is a lamp in the middle and less light in the corners. What lies
     * outside the window is not lit by it. Painted over the walls, and mixed into the colours of whatever moves.
     */
    val lamplight =
        when {
            // Snow and wet grass throw a cooler light back than a wooden floor does.
            p.isDark -> Lamplight(tint(p.paints.lamp.toArgb(), P.dew, if (yard && (snowy || rainy)) .42f else 0f), p.paints.dusk.toArgb(), 300f, 205f, 470f)
            night -> Lamplight(tint(P.lemon, P.icing, .6f), tint(P.twilight, P.icing, .36f), 300f, 205f, 440f)
            evening -> Lamplight(tint(P.toast, P.icing, .72f), tint(P.dusk, P.icing, .46f), 300f, 205f, 480f)
            else -> null
        }
    private val pane =
        if (p.isDark) LightingColorFilter(tint(p.paints.dusk.toArgb(), P.icing, if (night) .8f else .66f), 0) else null
    private val frost =
        if (lamplight == null) null
        else LightingColorFilter(tint(if (p.isDark) p.paints.dusk.toArgb() else P.twilight, P.icing, .74f), 0)
    val skyLight: Shader =
        if (yard && lamplight != null) ComposeShader(skyWash, lamplight.shader, PorterDuff.Mode.MULTIPLY) else skyWash

    /** In a catalogue everything lies in a good light. */
    var onShow = false

    /** Whatever is painted next is inside, around here. */
    fun inside(x: Float, y: Float) {
        glaze = if (onShow) null else lamplight?.at(x, y)
    }

    /** Whatever is painted next is out in the open, which behind a window is another light altogether. */
    fun outside(x: Float, y: Float) {
        glaze = if (onShow) null else if (yard) lamplight?.at(x, y) else pane
    }

    /** Rain and snow keep a pale light of their own. Under a lantern they would pass for fireflies. */
    fun falling() {
        glaze = if (yard) frost else pane
    }

    /** Whatever is painted next shines by itself. */
    fun shining() {
        glaze = null
    }

    fun furniture(x: Float, y: Float, b: Float, h: Float, r: Float, col: Int) {
        if (candy) box(x - 5, y - 5, b + 10, h + 10, r + 4, card)
        box(x, y, b, h, r, col, edge, w)
    }

    fun hills() {
        val far = tint(sage, skyTop, .48f)
        val near = if (night) tint(P.lake, P.night, .22f) else P.grass
        shape(
            "M-175,185 Q-30,86 148,180 Q239,109 326,169 Q450,81 535,155 Q656,99 780,134 V300 H-175Z",
            if (snowy) tint(far, P.icing, .6f) else if (rainy) tint(far, P.slate, .2f) else far,
        )
        shape(
            "M-175,209 Q117,135 265,202 Q377,163 559,189 Q625,160 780,195 V350 H-175Z",
            if (snowy) tint(near, P.icing, .72f) else if (rainy) tint(near, P.moss, .3f) else near,
        )
    }

    /** A daisy's head in four strokes of the brush. A meadow of the ones with separate petals would take hundreds. */
    fun bloom(x: Float, y: Float, s: Float, color: Int = P.icing, angle: Float = 0f) {
        at(x, y, s, angle = angle) {
            shape(petals, color, fade(P.crust, 110), 1.1f)
            oval(0f, 0f, 6f, 6f, P.marigold)
            oval(-2f, -2f, 2.2f, 2.2f, P.lemon)
        }
    }

    companion object {
        const val FLAKE = "M0,-9 V9 M-7.8,-4.5 L7.8,4.5 M-7.8,4.5 L7.8,-4.5 M-2.6,-8 L0,-5.4 L2.6,-8 M-2.6,8 L0,5.4 L2.6,8"
        const val PETAL = "M0,9 C-13,-1 -9,-14 -3,-12 L0,-8 L3,-12 C9,-14 13,-1 0,9Z"
        private val petals =
            Path().apply {
                val turn = Matrix()
                for (i in 0..5) {
                    val one = Path()
                    one.addOval(-5.8f, -18f, 5.8f, 0f, Path.Direction.CW)
                    turn.setRotate(i * 60f)
                    one.transform(turn)
                    addPath(one)
                }
            }
    }
}

/** Everything in a room that stays where it is. */
internal open class Backdrop(room: Room, light: Daylight, p: Palette, weather: SpaceWeather, decor: RoomDecor) : RoomPaint(room, light, p, weather, decor) {
    private val sunlight = wash(if (night) lilac else card, wall, -30f, 300f)
    private val floor = wash(if (candy) peach else wood, if (botanical) P.toast else butter, 288f, 490f)
    private val windowRadius = if (botanical) 98f else if (candy) 48f else 32f
    private val cut =
        Path().apply { addRoundRect(185f, 37f, 415f, 201f, windowRadius - 9, windowRadius - 9, Path.Direction.CW) }
    private val open = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    fun walls() {
        glaze = null
        if (yard) backyard()
        else {
            interior()
            when (room) {
                Room.nursery -> nursery()
                Room.kitchen -> kitchen()
                else -> bath()
            }
        }
        if (botanical)
            for (i in 0..36) {
                val x = i * 163 % 604f
                val y = i * 111 % 452f
                if (!yard || y > 250) oval(x, y, 58f, 39f, fade(if (i % 2 == 0) P.lemon else P.lake, 10))
            }
        if (!candy)
            for (i in 0..1000) {
                val x = (i * i * 23 + i * 23) % 959 - 180f
                val y = (i * i * 47 + i * 37) % 457f
                dash(x, y, x + 1, y + .15f, fade(ink, 20), 1.3f)
            }
        if (!yard) glass()
        lamplight?.fall(c, -180f, -100f, 780f, 560f)
    }

    private fun window() {
        furniture(174f, 26f, 252f, 186f, windowRadius, wood)
        furniture(162f, 205f, 276f, 15f, 7f, wood)
        if (botanical) arc(300f, 128f, 115f, 115f, 187f, 166f, P.moss, 4f)
        else {
            box(118f, 12f, 364f, 9f, 4.5f, wood, edge, if (candy) 3.4f else 2.2f)
            oval(118f, 16.5f, 8f, 8f, butter, edge, if (candy) 3.4f else 2.2f)
            oval(482f, 16.5f, 8f, 8f, butter, edge, if (candy) 3.4f else 2.2f)
        }
    }

    /** Opens the window, and paints what is on the glass and around it. */
    private fun glass() {
        c.drawPath(cut, open)
        c.save()
        c.clipPath(cut)
        shape("M208,201 L282,37 H312 L238,201Z", fade(P.icing, if (night) 16 else 24))
        shape("M250,201 L324,37 H334 L260,201Z", fade(P.icing, if (night) 12 else 18))
        if (rainy) box(185f, 37f, 230f, 164f, 0f, 0, fade(P.denim, 60), 16f)
        if (snowy) {
            // Frost grows in from the corners, and a little snow has settled on the bars.
            for (side in -1..1 step 2) at(300f + side * 115f, 37f, -side.toFloat(), 1f) {
                oval(0f, 0f, 58f, 34f, fade(P.icing, 84))
                oval(0f, 0f, 38f, 21f, fade(P.icing, 110))
                stroke("M4,10 Q28,14 52,30 M14,12 L22,22 M26,15 L36,15 M34,19 L40,30 M6,6 Q18,24 16,46 M10,18 L22,26 M14,30 L6,40", fade(P.icing, 215), 2f)
            }
            for (i in 0..6) oval(186f + i * 38f, 199f, 30f, 10f + i * 5 % 9, P.icing)
        }
        c.restore()
        box(185f, 37f, 230f, 164f, windowRadius - 9, 0, edge, w)
        dash(300f, 37f, 300f, 201f, card, 9f)
        dash(187f, 130f, 413f, 130f, card, 8f)
        if (snowy) for (i in 0..3) {
            oval(if (i < 2) 200f + i * 21f else 379f + (i - 2) * 21f, 125.5f, 14f, 4.6f - i % 2, P.icing)
        }
    }

    private fun interior() {
        box(-180f, -100f, 960f, 420f, 0f, wall, shader = sunlight)
        for (i in -5..20) {
            val x = i * 40f
            if (room == Room.bath) {
                dash(x, 0f, x, 300f, card, 3f)
                dash(-180f, x, 780f, x, card, 3f)
            } else {
                if (!candy && !botanical) dash(x, 0f, x, 300f, fade(card, 165), 11f)
                for (j in 0..5) {
                    val y = j * 50f + (i % 2) * 16f
                    when (p.motif) {
                        Motif.Leaf -> leaf(x, y, .42f, if (j % 2 == 0) 44f else -35f, fade(P.moss, 65))
                        Motif.Heart -> heart(x, y, .47f, card)
                        Motif.Star -> star(x + 19, y, .3f, fade(card, 170), i * 23f + j * 40)
                        Motif.Petal ->
                            at(x + 19, y, .62f, angle = i * 67f + j * 41) { shape(PETAL, fade(P.pink, 96)) }
                        Motif.Wave ->
                            at(x + 20, y, .8f) { stroke("M-13,2 Q-9,-6 -4,0 Q0,6 5,0 Q9,-6 13,2", fade(P.lake, 70), 2.6f) }
                        Motif.Shine -> shine(x + 19, y, .39f, fade(edge, 56))
                    }
                }
            }
        }
        box(-180f, 249f, 960f, 50f, 0f, if (botanical) wood else card, edge, w)
        for (i in -6..28) dash(i * 30f, 252f, i * 30f, 294f, fade(edge, 90), 2f)
        box(-180f, 291f, 960f, 250f, 0f, wood, shader = floor)
        // Further down than any room is tall, for the home screen's highest frames.
        for (i in 0..7) {
            dash(-180f, 291f + i * 34f, 780f, 291f + i * 34f, fade(edge, 125), 2f)
            for (j in -2..5) {
                val x = j * 163f + (i % 2) * 69f
                dash(x, 293f + i * 34f, x - 9, 324f + i * 34f, fade(edge, 103), 2f)
                dash(x + 16, 301f + i * 34f, x + 70, 301f + i * 34f, fade(card, 110), 3f)
            }
        }
        window()
        floorCover()
    }

    /** The rug, or the blanket on the lawn. */
    fun floorCover() {
        if (decor.rug != RugStyle.CLASSIC) {
            rug(decor.rug)
            return
        }
        if (yard) {
            shape("M163,305 H440 L506,402 H90Z", fade(ink, 30))
            shape("M159,300 H442 L502,396 H92Z", peach, edge, w)
            for (i in 0..6) dash(151f - i * 8, 306f + i * 14, 448f + i * 8, 306f + i * 14, fade(card, 138), 7f)
            return
        }
        val rug =
            when (room) {
                Room.bath -> sky
                Room.kitchen -> butter
                else -> if (botanical) sage else rose
            }
        oval(300f, 368f, 223f, 64f, fade(ink, 40))
        for (i in -8..8) {
            val v = sqrt(1f - i * i / 81f)
            dash(300f + i * 24f, 363f + v * 59, 300f + i * 26f, 367f + v * 63, card, 7f)
        }
        oval(300f, 360f, 223f, 61f, rug, edge, w)
        oval(300f, 360f, 206f, 51f, 0, card, 5f)
        oval(300f, 360f, 193f, 45f, 0, fade(edge, 87), 2f)
    }

    private fun nursery() {
        furniture(-18f, 182f, 168f, 126f, 15f, wood)
        box(-6f, 197f, 143f, 94f, 8f, edge)
        for (i in 0..5) at(10f + i * 21f, 281f, .95f, angle = if (i == 4) 8f else 0f) {
            val h = 54f + i * 17 % 23
            box(
                0f,
                -h,
                20f,
                h,
                5f,
                when (i % 3) {
                    0 -> rose
                    1 -> sky
                    else -> sage
                },
                ink,
                2f,
            )
            dash(4f, -12f, 16f, -12f, card, 3f)
            shine(10f, -h + 16f, .5f)
        }
        star(111f, 158f, 1.65f, P.lemon, 13f, edge)
        cuckooClock()
        furniture(454f, 235f, 192f, 77f, 24f, card)
        furniture(461f, 192f, 144f, 79f, 32f, lilac)
        at(515f, 223f, angle = -15f) {
            box(-39f, -30f, 78f, 62f, 17f, butter, edge, w)
            heart(0f, 0f, 1.54f, P.coral)
        }
        box(439f, 252f, 185f, 31f, 12f, sage, edge, w)
        for (i in 0..5) dash(459f + i * 23, 256f, 459f + i * 23, 278f, card, 4f)
        for (i in 0..2) at(89f + i * 39, 337f - i % 2 * 12, angle = i * 12f - 13) {
            box(
                -22f,
                -22f,
                44f,
                44f,
                8f,
                when (i) {
                    0 -> sky
                    1 -> butter
                    else -> rose
                },
                edge,
                w,
            )
            if (i == 1) star(0f, 0f, .85f, P.marigold) else heart(0f, 0f, .89f, card)
        }
        // The ball rolls away when there is something else in its corner.
        if (!taken) at(495f, 347f) {
            oval(0f, 0f, 28f, 28f, peach, edge, w)
            stroke("M-12,-24 Q-23,0 12,24 M10,-25 Q0,0 25,9", card, 6f)
        }
    }

    /** A little house on the wall. Its hands, its pendulum and whoever lives in it are painted live. */
    private fun cuckooClock() = at(CLOCK_X, CLOCK_Y) {
        val line = if (candy) 3.4f else 2.2f
        shape("M-25,-3 L4,-25 L31,-2 V33 H-20Z", fade(ink, 26))
        shape("M-23,-6 L0,-24 L23,-6 V30 H-23Z", if (candy) lilac else wood, edge, line)
        shape("M-32,-3 L0,-31 L32,-3 L27,4 L0,-19 L-27,4Z", if (botanical) P.grass else P.coral, edge, line)
        box(-6f, -13f, 12f, 11f, 5f, edge)
        oval(0f, 14f, 13.5f, 13.5f, P.milk, edge, line)
        for (i in 0..3) at(0f, 14f, angle = i * 90f) { dash(0f, -10.6f, 0f, -9f, edge, 1.8f) }
        both { leaf(21f, 31f, .42f, 128f, P.grass) }
    }

    private fun kitchen() {
        at(300f, 0f) {
            both {
                furniture(132f, 186f, 300f, 125f, 9f, sage)
                furniture(121f, 176f, 307f, 19f, 6f, wood)
                for (i in 0..2) {
                    box(145f + 92 * i, 207f, 80f, 93f, 8f, sage, edge, w)
                    oval(162f + 92 * i, 226f, 6f, 6f, P.toast, edge, 2f)
                }
                furniture(174f, 69f, 214f, 12f, 4f, wood)
                for (i in 0..3) {
                    box(185f + i * 44, 24f, 32f, 44f, 10f, if (i % 2 == 0) sky else rose, edge, w)
                    dash(191f + i * 44, 36f, 191f + i * 44, 57f, fade(P.icing, 150), 3f)
                    box(183f + i * 44, 20f, 36f, 11f, 4f, butter, edge, 2f)
                    heart(201f + i * 44, 48f, .64f, card)
                }
            }
        }
        at(-29f, 0f) {
            for (i in 0..2) {
                oval(61f + i * 32, 142f, 21f, 19f, if (i == 2) P.lemon else P.coral, edge, w)
                leaf(61f + i * 32, 127f, .59f, 39f)
            }
            shape("M25,144 H158 Q141,184 97,175 Q44,177 25,144Z", sky, edge, w)
            stroke("M42,152 Q52,167 72,169", fade(P.icing, 150), 4f)
        }
    }

    private fun bath() {
        furniture(-16f, 103f, 142f, 20f, 7f, wood)
        for (i in 0..2) {
            val x = BOTTLES + i * 42
            box(
                x,
                57f,
                30f,
                46f,
                9f,
                when (i) {
                    0 -> rose
                    1 -> butter
                    else -> sage
                },
                edge,
                w,
            )
            box(x + 6, 48f, 18f, 10f, 3f, card, edge, 2f)
            heart(x + 15, 78f, .63f, card)
        }
        stroke("M483,224 V113 Q485,65 533,88", edge, 16f)
        stroke("M483,224 V113 Q485,65 533,88", P.denim, 10f)
        at(543f, 99f, angle = -29f) { shape("M-32,0 Q0,-44 32,0Z", sky, edge, w) }
        // From the far rim over the water to the near one.
        box(-28f, 196f, 656f, 30f, 9f, card, edge, w)
        box(-20f, 203f, 640f, 40f, 4f, tint(P.dew, if (p.isDark) sky else P.icing, .25f))
        dash(-16f, 205f, 616f, 205f, fade(P.lake, 110), 3f)
        shape("M-35,226 H635 L586,306 Q560,326 40,308Z", card, edge, w)
        stroke("M-14,258 Q4,294 50,300", fade(P.denim, 90), 5f)
        furniture(-34f, 221f, 682f, 27f, 12f, sky)
        dash(-22f, 228f, 636f, 228f, fade(P.icing, 130), 4f)
        // A basket of rolled towels, now that the duck has gone swimming.
        at(112f, 322f) {
            oval(0f, 21f, 50f, 9f, fade(ink, 34))
            for (i in 0..2) {
                val x = -24f + i * 24
                oval(x, -14f - i % 2 * 5, 15f, 15f, if (i == 1) butter else rose, edge, w * .8f)
                stroke(if (i == 1) "M1,-19 Q6,-13 -1,-13 Q-8,-18 0,-25 Q10,-26 10,-16" else if (i == 0) "M-23,-14 Q-18,-8 -25,-8 Q-32,-13 -24,-20 Q-14,-21 -14,-11" else
                    "M25,-14 Q30,-8 23,-8 Q16,-13 24,-20 Q34,-21 34,-11", fade(card, 220), 2.4f)
            }
            shape("M-46,-8 H46 L38,22 Q0,28 -38,22Z", P.toast, edge, w)
            for (i in -3..3) dash(i * 12f, -5f, i * 10.5f, 22f, fade(P.crust, 120), 2f)
            dash(-42f, 7f, 42f, 7f, fade(P.crust, 120), 2f)
        }
    }

    private fun backyard() {
        hills()
        box(-180f, 250f, 960f, 300f, 0f, lawn)
        for (i in -5..20) at(40f * i, 197f) {
            shape("M0,67 V0 L15,-16 L30,0 V67Z", card, edge, 2f)
            if (snowy) shape("M-3,2 Q-2,-4 7,-10 Q15,-23 23,-10 Q32,-4 33,2 Q26,8 21,2 Q15,8 9,2 Q3,8 -3,2Z", P.icing, fade(P.denim, 120), 1.4f)
        }
        dash(-180f, 235f, 780f, 235f, wood, 11f)
        if (snowy) {
            // It has drifted against the fence. Every edge is soft, and blue on the side away from the sun.
            at(0f, 5f) { shape(DRIFT, fade(P.denim, 96)) }
            shape(DRIFT, P.icing)
            stroke("M-120,322 Q-84,308 -40,320 M8,312 Q40,302 78,311 M-30,372 Q6,358 52,370 M520,316 Q556,304 598,315 M556,364 Q600,350 642,362 M640,318 Q680,306 720,317",
                fade(P.icing, 220), 6f)
            stroke("M-116,328 Q-84,316 -44,326 M12,318 Q40,309 74,317 M-26,378 Q6,366 48,376 M524,322 Q556,311 594,321 M560,370 Q600,357 638,368 M644,324 Q680,313 716,323",
                fade(P.denim, 90), 3f)
        }
        at(300f, 0f) {
            both {
                box(193f, 38f, 55f, 270f, 16f, wood, edge, w)
                stroke("M207,130 V206 M220,160 V262 M234,112 V180", fade(edge, 90), 3f)
                stroke("M215,201 Q216,89 152,66", wood, 27f)
                if (snowy) oval(220f, 306f, 46f, 12f, P.icing)
                else for (i in 0..4) leaf(194f + i * 13f, 311f, .46f, i * 24f - 48f, P.grass)
            }
        }
        oval(300f, 354f, 241f, 58f, if (snowy) tint(lawn, P.denim, .16f) else fade(P.grass, 120))
        floorCover()
        when (weather) {
            SpaceWeather.RAINY -> for (i in PUDDLES.indices step 3) if (!taken || i != DRY) puddle(PUDDLES[i], PUDDLES[i + 1], PUDDLES[i + 2])
            SpaceWeather.SNOWY -> {
                shape("M-180,431 Q-90,409 10,426 Q110,440 200,424 Q300,407 400,426 Q500,440 600,421 Q700,407 780,426 V560 H-180Z", fade(P.denim, 96))
                shape("M-180,436 Q-90,414 10,431 Q110,445 200,429 Q300,412 400,431 Q500,445 600,426 Q700,412 780,431 V560 H-180Z", P.icing)
                // And a little of it on the blanket's corners.
                shape("M88,398 Q100,379 122,384 Q140,378 152,390 Q164,392 166,401 Q126,407 88,398Z", P.icing, fade(P.denim, 110), 1.4f)
                shape("M506,398 Q494,381 474,386 Q460,381 450,391 Q440,394 438,401 Q474,406 506,398Z", P.icing, fade(P.denim, 110), 1.4f)
            }
            SpaceWeather.PETALS -> for (i in 0..25) at(-60f + i * 173 % 720, 286f + i * 97 % 160, .5f, .3f, i * 61f) {
                shape(PETAL, if (i % 3 == 0) P.pink else tint(P.pink, P.icing, .5f))
            }
            else -> Unit
        }
    }

    private fun puddle(x: Float, y: Float, reach: Float) {
        oval(x, y + 2, reach + 5, reach * .27f + 4, fade(P.moss, 120))
        oval(x, y, reach, reach * .27f, tint(skyBottom, P.dew, if (night) .2f else .5f), fade(P.lake, 170), 2f)
        arc(x, y, reach * .78f, reach * .17f, 190f, 80f, fade(P.icing, 170), 2.6f)
    }

    companion object {
        const val CLOCK_X = 523f
        const val CLOCK_Y = 130f
        const val DRIFT = "M-180,258 Q-120,243 -50,254 Q20,264 90,250 Q170,238 250,253 Q330,264 410,248 Q490,238 570,254 Q650,264 780,248 " +
            "V284 Q640,296 540,282 Q440,272 340,286 Q240,296 140,280 Q40,270 -60,284 Q-120,292 -180,282Z"
        /** The left one on the shelf over the bath. */
        const val BOTTLES = -4f
        /** Nobody puts a beanbag into this one. */
        const val DRY = 3
        /** Where the lawn holds water: two numbers for the middle, one for how far it reaches. */
        val PUDDLES = floatArrayOf(36f, 358f, 52f, 562f, 372f, 50f, 372f, 424f, 62f, 168f, 430f, 40f)
    }
}
