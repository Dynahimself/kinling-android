package dev.dyna.kinling.ui.nursery

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*

/**
 * Draws a [Round] on its 340 × 320 board. Whatever never moves is painted once into a bitmap, and
 * everything else reuses the brushes, shaders and paths below, so a playing frame allocates nothing.
 */
internal class GameArt(kid: KidSummary, p: Palette, letters: Typeface?) : Sketch(p, scene = true) {
    private val peek = KinlingArt(kid.portrait().copy(pose = Pose.peek, mood = Mood.curious), p)
    private val cheer = KinlingArt(kid.portrait().copy(pose = Pose.bounce, mood = Mood.excited), p)
    private val watch = KinlingArt(kid.portrait().copy(pose = Pose.idle, mood = Mood.happy), p)
    // Painted wood keeps the theme's own color, only deeper, so blocks stand out from their walls.
    private val woods =
        intArrayOf(tint(rose, P.coral, .5f), tint(butter, P.marigold, .45f), tint(sky, P.lake, .42f),
            tint(sage, P.grass, .62f), tint(lilac, P.dusk, .48f), tint(peach, P.apricot, .5f))
    private val grains = Array(6) { wash(tint(woods[it], P.icing, .4f), tint(woods[it], P.crust, .17f), -13f, 13f) }
    private val party = intArrayOf(P.lemon, P.icing, P.pink, P.dew)
    private val paper = intArrayOf(P.coral, P.lemon, P.dew, P.lilac)
    private val halo = glow(P.lemon, 190, 38f)
    private val blush = glow(P.pink, 215, 48f)
    private val aura = glow(P.lemon, 170, 100f)
    private val tail = LinearGradient(0f, 0f, -104f, 0f, fade(P.pink, 210), fade(P.pink, 0), Shader.TileMode.CLAMP)
    private val dusk =
        LinearGradient(0f, 0f, 0f, 320f, intArrayOf(P.night, P.twilight, P.dusk, P.pink), floatArrayOf(0f, .42f, .78f, 1f), Shader.TileMode.CLAMP)
    private val cloth = Path()
    private val type =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = letters ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            strokeJoin = Paint.Join.ROUND
        }
    // By lamplight the painted walls step back, and only what is played with keeps its full colour.
    private val lamplight =
        if (p.isDark) Lamplight(p.paints.lamp.toArgb(), p.paints.dusk.toArgb(), 170f, 150f, 300f) else null
    private val fabric = if (p.isDark) tint(rose, P.plum, .46f) else rose
    private val frame = if (p.isDark) tint(butter, P.plum, .58f) else butter
    private val timber = if (p.isDark) tint(P.toast, P.plum, .55f) else P.toast
    private var backdrop: Bitmap? = null
    private var ready: Game? = null

    private fun glow(color: Int, alpha: Int, reach: Float) =
        RadialGradient(0f, 0f, reach, fade(color, alpha), fade(color, 0), Shader.TileMode.CLAMP)

    fun draw(canvas: Canvas, scale: Float, r: Round) {
        prepare(canvas, scale, r.game)
        c = canvas
        val j = r.juice
        val t = if (j.lively) r.frame else 0f
        backdrop?.let { c.drawBitmap(it, 0f, 0f, null) }
        at(0f, 0f, scale) {
            at(0f, if (j.lively) j.bump.value * .16f else 0f) {
                when (r.game) {
                    Game.peek_a_boo -> curtains(r, t)
                    Game.block_tower -> tower(r, t)
                    else -> stars(r, t)
                }
            }
            bits(j)
            words(j)
        }
    }

    /** Only when a game opens or its window changes size. */
    private fun prepare(canvas: Canvas, scale: Float, game: Game) {
        val width = ceil(340 * scale).toInt()
        val height = ceil(320 * scale).toInt()
        val old = backdrop
        if (ready == game && old != null && old.width == width && old.height == height) return
        if (width <= 0 || height <= 0) return
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        c = Canvas(image)
        at(0f, 0f, scale) {
            when (game) {
                Game.peek_a_boo -> playhouse()
                Game.block_tower -> playroom()
                else -> evening()
            }
            if (game == Game.block_tower) lamplight?.fall(c, 0f, 0f, 340f, 320f)
        }
        backdrop = image
        ready = game
        c = canvas
    }

    // -- Peek-a-Boo ---------------------------------------------------------------------------

    /** What's behind the curtains: a cozy, slightly dim den, so a face in front of it glows. */
    private fun playhouse() {
        box(0f, 0f, 340f, 320f, 0f, P.dusk, shader = wash(tint(P.dusk, P.twilight, .45f), tint(P.dusk, P.pink, .3f), 40f, 300f))
        for (i in 0..15) {
            val x = 22f + i * 73 % 300
            val y = 58f + i * 59 % 176
            if (i % 3 == 0) star(x, y, .4f, fade(P.lemon, 150), i * 17f) else shine(x, y, .34f, fade(P.icing, 105))
        }
        stroke("M14,72 Q90,104 170,80 Q250,104 326,72", fade(P.icing, 120), 2.2f)
        for (i in 0..8) {
            val x = 32f + i * 34.5f
            oval(x, 82f + 10f * abs(sin(i * .8f)), 5.4f, 6.4f, intArrayOf(P.lemon, P.pink, P.dew)[i % 3], fade(rim, 150), 1.5f)
        }
        box(0f, 262f, 340f, 58f, 0f, P.toast, shader = wash(P.caramel, P.toast, 262f, 320f))
        for (i in 0..3) dash(0f, 272f + i * 13, 340f, 272f + i * 13, fade(P.crust, 70), 1.7f)
        oval(170f, 300f, 150f, 20f, tint(rose, P.icing, .2f), fade(rim, 150), 2.4f)
        oval(170f, 300f, 124f, 14f, sage)
        // Two toys who never win at this game.
        at(24f, 268f, .8f) {
            both { oval(12f, -20f, 7f, 7f, P.caramel, rim, 2.4f) }
            oval(0f, 8f, 17f, 16f, P.caramel, rim, 2.4f)
            oval(0f, -9f, 16f, 14f, P.caramel, rim, 2.4f)
            oval(0f, -5f, 7f, 5f, P.milk)
            both { oval(6f, -11f, 1.8f, 2.2f, rim) }
            oval(0f, -7f, 2.2f, 1.7f, rim)
        }
    }

    /** A panel hung between two edges. The nearer they are, the deeper its folds. */
    private fun drape(outer: Float, inner: Float, sway: Float) {
        val folds = 6
        val step = (outer - inner) / folds
        val pinch = abs(step) / 26f
        cloth.rewind()
        cloth.moveTo(outer, 30f)
        cloth.lineTo(inner, 30f)
        cloth.quadTo(inner + sway * .4f - step * .35f, 170f, inner + sway, 284f)
        for (i in 0 until folds) {
            val x = inner + sway * (1 - i / 6f) + step * i
            val next = inner + sway * (1 - (i + 1) / 6f) + step * (i + 1)
            cloth.quadTo((x + next) / 2, 284f + 17f, next, 284f)
        }
        cloth.close()
        shape(cloth, fabric, rim, 3.4f)
        for (i in 0 until folds) {
            val x = inner + step * (i + .5f)
            val drift = sway * (1 - (i + .5f) / 6f)
            dash(x + step * .32f, 44f, x + step * .32f + drift, 281f, fade(P.berry, if (pinch < .8f) 96 else 58), abs(step) * .3f)
            dash(x - step * .2f, 44f, x - step * .2f + drift, 284f, fade(P.icing, if (p.isDark) 44 else 112), abs(step) * .17f)
            for (k in 0..3) {
                val y = 88f + k * 52f + if (i % 2 == 0) 0f else 26f
                if (y > 262f) continue
                at(x + drift * (y - 30f) / 254f, y, .5f * min(1.1f, pinch), .5f) {
                    if ((i + k) % 2 == 0) shape("M0,-5 C-8,-20 -26,-5 0,13 C26,-5 8,-20 0,-5Z", P.icing)
                    else oval(0f, 0f, 7f, 7f, butter)
                }
            }
        }
        // A trim along the hem, and a rounded leading edge that catches the light.
        val lip = inner + sign(step) * 6.5f
        dash(lip, 44f, lip + sway, 278f, fade(P.icing, 175), 2.8f)
    }

    private fun curtains(r: Round, t: Float) {
        val left = r.gaps[0].value.coerceIn(-.05f, 1.12f)
        val middle = r.gaps[1].value.coerceIn(-.05f, 1.12f)
        val right = r.gaps[2].value.coerceIn(-.05f, 1.12f)
        val out = r.gaps[r.spot].value.coerceIn(0f, 1.1f)
        if (out > .02f) {
            val glad = r.found || r.finished
            // Slides out from behind the cloth, then hops when it's caught.
            val hide = if (r.spot == 1) 0f else (1 - out) * (if (r.spot == 0) 58f else -58f)
            val x = r.hideX(r.spot) - (if (r.spot == 0) 12f else if (r.spot == 2) -12f else 0f) + hide
            val y = 98f + (1 - out) * 30f
            at(x, 206f, 1.9f) { oval(0f, 0f, 48f, 48f, P.icing, shader = halo) }
            at(x - 100f, y) {
                if (glad) cheer.draw(c, 200f, 200f, t, act = Act.CHEER) else peek.draw(c, 200f, 200f, t, act = Act.PEEK)
            }
        }
        val breeze = if (r.still) 0f else sin(t * 1.3f) * 2.4f
        drape(16f + left * 116f, 170f - middle * 66f, breeze + r.gaps[0].speed * 1.6f - r.gaps[1].speed * 1.3f)
        drape(324f - right * 116f, 170f + middle * 66f, breeze - r.gaps[2].speed * 1.6f + r.gaps[1].speed * 1.3f)
        // The window's own frame is in front, so nobody ever leans through a wall.
        box(-8f, -8f, 24f, 340f, 0f, frame, rim, 3f)
        box(324f, -8f, 24f, 340f, 0f, frame, rim, 3f)
        for (i in 0..3) {
            heart(8f, 92f + i * 58f, .34f, P.coral)
            heart(332f, 92f + i * 58f, .34f, P.coral)
        }
        box(-8f, 306f, 356f, 24f, 0f, timber, rim, 3f)
        dash(4f, 311f, 336f, 311f, fade(P.icing, 120), 2f)
        valance(r, t)
    }

    private fun valance(r: Round, t: Float) {
        val stir = (r.gaps[0].speed - r.gaps[2].speed) * 1.6f
        for (i in 0..5) {
            val x = 56.7f * (i + .5f)
            val dip = if (i % 2 == 0) 60f else 56f
            at(x, 0f) { shape("M-29,-6 H29 V38 Q14,66 0,66 Q-14,66 -29,38Z", if (i % 2 == 0) P.coral else frame, rim, 3f) }
            at(x, dip - 24f, .62f) { if (i % 2 == 0) star(0f, 0f, 1f, P.lemon, 8f, rim) else heart(0f, 0f, 1.1f, P.coral) }
        }
        for (i in 1..5) at(56.7f * i, 38f, angle = (if (r.still) 0f else sin(t * 1.9f + i * .9f) * 5f) + stir * (if (i % 2 == 0) 1f else 1.4f)) {
            dash(0f, 0f, 0f, 13f, P.caramel, 2.6f)
            shape("M-5,14 H5 L7.4,33 Q0,37 -7.4,33Z", P.marigold, rim, 2f)
            stroke("M-2.6,19 L-3.4,32 M2.6,19 L3.4,32", fade(P.crust, 150), 1.5f)
            oval(0f, 13f, 5.6f, 4.8f, P.lemon, rim, 2f)
        }
        box(-6f, -8f, 352f, 22f, 5f, timber, rim, 3f)
        dash(4f, 0f, 336f, 0f, fade(P.icing, 150), 2.4f)
    }

    // -- Block Tower --------------------------------------------------------------------------

    private fun playroom() {
        box(0f, 0f, 340f, 320f, 0f, sky, shader = wash(tint(sky, P.icing, .28f), tint(butter, P.icing, .35f), 20f, 292f))
        for (i in 0..8) box(i * 40f - 6f, 0f, 20f, 300f, 0f, fade(P.icing, 62))
        for (i in 0..3) at(38f + i * 82f, 46f + i % 2 * 56f, 1.35f + i % 3 * .28f) {
            shape("M-15,10 Q-26,2 -15,-6 Q-9,-20 5,-9 Q18,-11 17,0 Q26,13 -15,10Z", fade(P.icing, 205))
        }
        for (i in 0..8) star(20f + i * 71 % 290, 30f + i * 97 % 190, .26f + i % 3 * .07f, fade(P.marigold, 120), i * 23f)
        // A growth chart, for the tower this time.
        box(Yard.CHART, 64f, Yard.CHART_WIDTH, 218f, 6f, P.milk, rim, 2.6f)
        for (i in 0..8) {
            val y = 280f - (i + 1) * Yard.STEP
            dash(Yard.CHART, y, Yard.CHART + if (i % 3 == 2) 13f else 7f, y, P.crust, 2.2f)
            if (i % 3 == 2) star(Yard.CHART + 13f, y + 10f, .25f, P.marigold)
        }
        box(0f, 288f, 340f, 34f, 0f, P.toast, shader = wash(P.toast, P.caramel, 288f, 320f))
        dash(0f, 288f, 340f, 288f, rim, 3f)
        for (i in 0..5) dash(20f + i * 63f, 296f, 44f + i * 63f, 296f, fade(P.crust, 85), 1.8f)
        oval(178f, 302f, 142f, 14f, sage, fade(rim, 170), 2.6f)
        oval(178f, 302f, 120f, 9.5f, tint(sage, P.icing, .4f))
        at(Yard.CENTER, 0f) {
            box(-Yard.CUSHION, 279f, Yard.CUSHION * 2, 25f, 12f, rose, rim, 3.2f)
            dash(14f - Yard.CUSHION, 285f, Yard.CUSHION - 14f, 285f, fade(P.icing, 170), 3f)
            for (i in 0..3) heart(-39f + i * 26f, 294f, .32f, P.berry)
        }
    }

    private fun wood(i: Int) = at(0f, 0f, Yard.WOOD) {
        val k = i % 6
        box(-43f, -9f, 87f, 26f, 6f, fade(P.umber, 46))
        box(-44f, -13f, 88f, 26f, 6f, woods[k], rim, 2.9f, grains[k])
        stroke("M-37,2 Q-27,-3 -18,1 Q-14,4 -12,8 M17,-7 Q26,-2 37,-5 M14,5 Q25,0 38,4", fade(P.crust, 82), 1.7f)
        dash(-37f, -8.6f, 37f, -8.6f, fade(P.icing, 205), 2.8f)
        dash(-38f, 9.4f, 38f, 9.4f, fade(P.crust, 105), 3f)
        dash(-40.6f, -7f, -40.6f, 7f, fade(P.icing, 150), 2.2f)
        dash(40.6f, -6f, 40.6f, 7f, fade(P.crust, 80), 2.2f)
        oval(0f, .9f, 11.8f, 9.8f, fade(P.crust, 95))
        oval(0f, 0f, 11.4f, 9.4f, P.milk)
        when (i % 4) {
            0 -> star(0f, 0f, .5f, P.marigold, 6f)
            1 -> heart(0f, 0f, .56f, P.coral)
            2 -> leaf(-3.5f, 7f, .4f, 32f, P.moss)
            else -> daisy(0f, 0f, .5f)
        }
    }

    private fun tower(r: Round, t: Float) {
        val high = if (r.toppled) 0 else r.caught
        at(Yard.CHART, 280f - high * Yard.STEP) {
            shape("M-10,-6 L0,0 L-10,6Z", P.coral, rim, 2.2f)
        }
        // Watches the block it's about to be proud of.
        val glad = r.toppled || r.finished || r.juice.flash > 0f
        val art = if (glad) cheer else watch
        art.look((r.blockX - 38f) / 190f, -.75f)
        at(Yard.KID_X, Yard.KID_Y) { art.draw(c, Yard.KID, Yard.KID, t, act = if (glad) Act.CHEER else Act.FOLLOW) }
        if (r.toppled) {
            for (i in 0..r.caught) at(r.tumbleX[i], r.tumbleY[i], angle = r.tumbleAngle[i]) { wood(i) }
            return
        }
        val top = r.caught - 1
        val squash = if (r.still) 0f else r.squash.value.coerceIn(-1f, 1f)
        for (i in 0 until r.caught) {
            val near = max(0f, 1f - (top - i) * .3f)
            at(r.blockAt(i), r.blockY(i) + 13f * Yard.WOOD, angle = r.bend(i) * .5f) {
                at(0f, 0f, 1f + squash * .2f * near, 1f - squash * .34f * near) { at(0f, -13f * Yard.WOOD) { wood(i) } }
            }
        }
        if (r.juice.flash > 0f && top >= 0) at(r.blockAt(top), r.blockY(top), 1.3f, .67f) {
            oval(0f, 0f, 38f, 38f, fade(P.icing, (r.juice.flash * 255).toInt()), shader = halo)
        }
        if (r.finished || r.caught > 8) return
        val next = r.caught
        val x = r.blockX
        val y = r.airY
        val size = r.grown
        // Its shadow on whatever is below says where it would land.
        val half = if (next == 0) Yard.CUSHION - 2f else 36f
        val from = max(x - 34f * size, r.landing - half)
        val to = min(x + 34f * size, r.landing + half)
        if (to - from > 8f) oval((from + to) / 2, r.blockY(next) + 10f, (to - from) / 2, 3.2f, fade(P.umber, 78))
        val cloud = r.cloudX
        if (r.falling) {
            // Let go. The ropes spring back a little.
            val end = Yard.CLOUD_END + 11f - r.fall * 5f
            dash(cloud - 12f, Yard.CLOUD_END - 4f, cloud - 14f, end, P.crust, 2.4f)
            dash(cloud + 12f, Yard.CLOUD_END - 4f, cloud + 14f, end, P.crust, 2.4f)
        } else {
            // Tied to the top of the block, wherever its tilt has taken it.
            val turn = r.tilt * (PI / 180).toFloat()
            val across = cos(turn) * 22f * Yard.WOOD * size
            val up = sin(turn) * 22f * Yard.WOOD * size
            val topX = x + sin(turn) * 13f * Yard.WOOD * size
            val topY = y - cos(turn) * 13f * Yard.WOOD * size
            dash(cloud - 12f, Yard.CLOUD_END - 4f, topX - across, topY - up, P.crust, 2.4f)
            dash(cloud + 12f, Yard.CLOUD_END - 4f, topX + across, topY + up, P.crust, 2.4f)
        }
        val stretch = if (r.falling && !r.still) r.fall * .13f else 0f
        if (size > .04f) at(x, y, size * (1f - stretch * .6f), size * (1f + stretch), r.tilt) { wood(next) }
        // The cloud that does the lifting.
        at(cloud, Yard.CLOUD, 1.4f, 1.15f) {
            shape("M-15,10 Q-26,2 -15,-6 Q-9,-20 5,-9 Q18,-11 17,0 Q26,13 -15,10Z", P.icing, rim, 2.4f)
            both { oval(4.4f, 1f, 1.3f, 1.8f, rim) }
            stroke("M-2,4.6 Q0,6.4 2,4.6", rim, 1.3f)
        }
    }

    // -- Star Catch ---------------------------------------------------------------------------

    private fun evening() {
        box(0f, 0f, 340f, 320f, 0f, P.night, shader = dusk)
        for (i in 0..84) shine((i * i * 17 + i * 79) % 339f, (i * i * 31 + i * 47) % 236f, .08f + i % 5 * .035f, fade(P.icing, 165))
        at(290f, 40f, 1.15f) {
            at(0f, 0f, 1.4f) { oval(0f, 0f, 38f, 38f, fade(P.icing, 95), shader = halo) }
            // Paler than the stars, which drift right across it and are the ones to catch.
            val moon = tint(P.milk, P.dusk, .22f)
            shape("M4,-19 Q-7,2 17,9 C4,28 -25,13 -17,-9 Q-10,-20 4,-19Z", moon)
            oval(-9f, 3f, 2.6f, 2.6f, tint(moon, P.dusk, .3f))
        }
        for (i in 0..2) at(48f + i * 118f, 205f + i % 2 * 16f, 3.1f, 1.1f) {
            shape("M-15,10 Q-26,2 -15,-6 Q-9,-20 5,-9 Q18,-11 17,0 Q26,13 -15,10Z", fade(P.pink, 58))
        }
        shape("M0,250 Q58,206 122,240 Q196,196 262,236 Q306,216 340,238 V320 H0Z", tint(P.twilight, P.dusk, .35f))
        shape("M0,276 Q84,236 178,262 Q262,238 340,268 V320 H0Z", tint(P.twilight, P.moss, .34f))
        // A tiny home on the far hill, with the light left on.
        at(48f, 246f, .5f) {
            box(-13f, -8f, 26f, 23f, 2f, tint(P.twilight, P.night, .4f))
            shape("M-19,-6 L0,-25 L19,-6Z", tint(P.berry, P.night, .45f))
            box(-5f, 0f, 10f, 9f, 2f, P.lemon)
        }
        shape("M-10,320 Q170,246 350,320Z", tint(P.moss, P.twilight, .3f))
        for (i in 0..19) {
            val x = i * 43 % 340f
            val y = 320f - 34f * sin(x / 340f * PI.toFloat()) + 7f
            leaf(x, y, .34f + i % 4 * .13f, -26f + i % 5 * 12f, tint(P.moss, P.twilight, .12f + i % 3 * .1f))
            if (i % 3 == 1) daisy(x + 6f, y + 2f, .3f, butter)
        }
    }

    private fun stars(r: Round, t: Float) {
        if (!r.still) for (i in 0..11) {
            val beat = sin(t * (1.1f + i % 4 * .37f) + i * 1.9f)
            if (beat > .1f) shine((i * 97 + 31) % 330f, (i * 61 + 14) % 190f, .15f + beat * .24f, fade(P.icing, (beat * 235).toInt()))
        }
        val warm = r.glow.value.coerceIn(0f, 1.1f)
        val pulse = if (r.still) 1f else 1f + .05f * sin(t * 5f)
        if (warm > .02f) at(170f, 254f, (.62f + warm * .5f) * pulse) {
            oval(0f, 0f, 100f, 100f, fade(P.icing, (60 + 180 * warm).toInt().coerceAtMost(255)), shader = aura)
            for (i in 0..7) at(0f, 0f, angle = i * 45f + t * 16f) {
                shape("M-3,-20 L-13,-99 L13,-99 L3,-20Z", fade(P.icing, (warm * 150).toInt().coerceAtMost(255)), shader = aura)
            }
        }
        val glad = r.finished && r.score > 0 || r.streak >= 4
        val art = if (glad) cheer else watch
        art.look(r.gazeX.value, r.gazeY.value)
        at(102f, 178f) { art.draw(c, 136f, 136f, t, act = if (glad) Act.CHEER else if (r.reaching) Act.SNATCH else Act.FOLLOW) }
        for (i in 0..5) {
            val size = r.starSize(i)
            if (size <= .02f) continue
            at(r.starX(i), r.starY(i), size, angle = if (r.still) 0f else 10f * sin(t * 1.2f + i)) {
                oval(0f, 0f, 38f, 38f, P.icing, shader = halo)
                star(0f, 0f, 1.24f, P.lemon, 0f, P.marigold)
                both {
                    oval(5.6f, 1.6f, 1.6f, if ((t + i * .7f) % 3.4f > 3.25f) .4f else 2.7f, rim)
                    oval(8.6f, 5.4f, 2f, 1.3f, P.coral)
                }
                stroke("M-2.4,5.4 Q0,8.4 2.4,5.4", rim, 1.4f)
            }
        }
        val i = r.comet
        if (i >= 0) at(r.cometX(i), r.cometY(i), r.cometWay(i), 1f, 18f * r.cometWay(i)) {
            shape("M4,-13 Q-46,-9 -104,3 Q-46,13 4,13Z", P.icing, shader = tail)
            stroke("M-20,-3 L-62,0 M-22,6 L-48,7", fade(P.icing, 150), 2f)
            oval(0f, 0f, 48f, 48f, P.icing, shader = blush)
            at(0f, 0f, angle = if (r.still) 0f else t * 70f) { star(0f, 0f, 1.32f, P.pink, 0f, P.berry) }
            both { oval(5f, 0f, 1.8f, 2.8f, rim) }
            stroke("M-2.6,5 Q0,8 2.6,5", rim, 1.5f)
        }
        // The keyboard's fingertip, bright enough for the darkest corner of the sky.
        if (r.wand && !r.finished) at(r.wandX, r.wandY) {
            oval(0f, 0f, 17f, 17f, fade(P.icing, 45), rim, 6f)
            oval(0f, 0f, 17f, 17f, 0, P.lemon, 3f)
            oval(0f, 0f, 3f, 3f, P.lemon)
        }
    }

    // -- Shared polish ------------------------------------------------------------------------

    private fun bits(j: Juice) {
        for (i in 0 until Juice.BITS) {
            val life = j.life(i)
            if (life <= 0f) continue
            val alpha = (min(1f, life * 1.8f) * 255).toInt()
            val s = j.size[i]
            when (j.kind[i]) {
                0 -> shine(j.x[i], j.y[i], s * (.25f + life * .62f), fade(party[j.hue[i]], alpha))
                1 -> star(j.x[i], j.y[i], s * (.35f + life * .5f), fade(P.lemon, alpha), j.angle[i])
                2 -> heart(j.x[i], j.y[i], s * (.4f + life * .5f), fade(if (j.hue[i] % 2 == 0) P.coral else P.pink, alpha), j.angle[i] * .12f)
                3 -> at(j.x[i], j.y[i], s, s * cos(j.angle[i] * .06f), j.angle[i]) {
                    box(-4.4f, -3f, 8.8f, 6f, 1.6f, fade(paper[j.hue[i]], alpha))
                }
                4 -> {
                    val puff = s * (11f - life * 5f)
                    oval(j.x[i], j.y[i], puff, puff * .8f, fade(P.icing, (life * 215).toInt()))
                    oval(j.x[i] + puff * .5f, j.y[i] + 2f, puff * .6f, puff * .5f, fade(P.milk, (life * 215).toInt()))
                }
                else -> {
                    val reach = 20f + (1 - life) * 46f
                    oval(j.x[i], j.y[i], reach, reach, 0, fade(P.icing, (life * 210).toInt()), 1f + life * 4f)
                }
            }
        }
    }

    private fun words(j: Juice) {
        for (i in 0 until Juice.POPS) {
            val text = j.words[i] ?: continue
            val age = j.wordAge[i]
            if (age >= Juice.DONE) continue
            // Pops past its size, settles, floats, and is gone before it can cover the next catch.
            val pop = if (!j.lively) 1f else if (age < .11f) .5f + age / .11f * .68f else max(1f, 1.18f - (age - .11f) * 1.6f)
            val rise = if (j.motion == Motion.STILL) 0f else 30f * (1 - (1 - age / Juice.DONE).pow(3))
            val alpha = ((Juice.DONE - age) / .28f).coerceIn(0f, 1f)
            at(j.wordX[i], j.wordY[i] - rise, pop, angle = if (j.lively) -3f else 0f) {
                type.textSize = if (j.loud[i]) 23f else 20f
                type.style = Paint.Style.STROKE
                type.strokeWidth = 6.5f
                type.color = fade(rim, (alpha * 255).toInt())
                c.drawText(text, 0f, 0f, type)
                type.style = Paint.Style.FILL
                type.color = fade(if (j.loud[i]) P.lemon else P.icing, (alpha * 255).toInt())
                c.drawText(text, 0f, 0f, type)
            }
        }
    }
}
