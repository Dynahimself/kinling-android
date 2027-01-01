package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import kotlin.math.*

/**
 * How far the ends of an animal reach, whatever it is doing: the tips of its ears, its cheeks, its tail and its wings.
 * A jump that would take any of them out of the picture ends a little lower or a little further in, the way anybody
 * minds a low ceiling. Whoever lies down is longer than it is tall, and comes away from the wall for that. All of it is
 * arithmetic on numbers made once.
 */
internal class Silhouette(private val species: Species, private val stage: Stage, var gear: Accessory = Accessory.none) {
    private val baby = stage == Stage.baby
    private val scale = when (stage) { Stage.baby -> 1.1f; Stage.big_kid -> .84f; Stage.little_kid -> .94f; else -> 1f }
    private val chin = when (stage) { Stage.egg -> 0f; Stage.baby -> 184f; Stage.toddler -> 157f; Stage.little_kid -> 145f; Stage.big_kid -> 128f }
    private val neck = chin + scale * 52f
    private val pointed = species == Species.fox || species == Species.kitten || species == Species.red_panda

    /** What the ears turn around, and where they end when they don't: x and y from the middle of the head. */
    private val rootX = when (species) { Species.bat -> 62f; Species.chinchilla -> 73f; Species.puppy -> 52f; Species.bunny -> 50f; else -> 58f }
    private val rootY = when (species) { Species.bat -> -38f; Species.chinchilla, Species.bunny -> -50f; Species.puppy -> -52f; else -> -41f }
    private val right = when (species) {
        Species.bunny -> floatArrayOf(80f, -121f, 104f, -115f, 123f, -76f)
        Species.bat -> tips(21f, .96f, .93f, -4f, -92f, 22f, -91f, 44f, -66f, 58f, -40f)
        Species.chinchilla -> floatArrayOf(73f, -101f, 109f, -86f, 124f, -50f)
        Species.puppy -> floatArrayOf(95f, -62f, 122f, 9f, 112f, 48f)
        Species.panda, Species.bear -> floatArrayOf(67f, -91f, 94f, -80f, 104f, -54f)
        Species.otter -> floatArrayOf(78f, -65f, 96f, -57f, 104f, -39f)
        Species.froglet -> floatArrayOf(55f, -84f, 97f, -52f)
        else -> if (pointed) (if (species == Species.fox) 1.05f else .88f).let { wide ->
            tips(8f, wide, if (species == Species.fox && stage != Stage.big_kid) 1.08f else .86f, 27f, -80f, 44f, -72f, 48f, -50f)
        } else floatArrayOf(70f, -66f)
    }
    private val left = if (species != Species.bunny) right else (if (baby) .91f else if (stage == Stage.toddler) .82f else .7f).let { long ->
        floatArrayOf(46f - 5f, -51f, 46f + 5f + 33f * long, -51f - 95f * long, 46f + 21f + 30f * long, -51f - 76f * long)
    }
    /** What doesn't turn: a cheek with its whiskers, and a tuft. */
    private val cheek = if (species == Species.chinchilla) 116f else 111f
    private val whiskers = species == Species.kitten || species == Species.otter || species == Species.bunny || species == Species.chinchilla
    private val tuft = when (species) { Species.chinchilla -> -108f; Species.bat, Species.penguin, Species.panda, Species.froglet -> -105f; else -> -94f }
    private val tail = when (species) {
        Species.fox, Species.red_panda -> 157f
        Species.chinchilla -> 151f
        Species.puppy -> 146f
        // And a wave makes them longer.
        Species.kitten, Species.otter -> 141f
        Species.snake -> 156f
        else -> 0f
    }

    /** From the middle of its head to the top of whatever is on it. */
    private val hat get() = when (gear) {
        Accessory.star_beanie -> 124f
        Accessory.leaf_crown, Accessory.rain_hat, Accessory.sleep_cap -> 107f
        else -> 0f
    }.let { if (it > 0f && species == Species.froglet) it + 13f else it }

    // Where the middle of its head is, how large it is there and how far it is tipped.
    private var headX = 0f
    private var headY = 0f
    private var headWide = 1f
    private var headTall = 1f
    private var headTurn = 0f

    private var low = 0f
    private var high = 0f
    private var top = 0f
    private var deep = 0f
    /** From the middle of somebody who turns head over heels to what is furthest from it. */
    private var far = 0f

    private fun tips(turn: Float, wide: Float, tall: Float, vararg raw: Float) = FloatArray(raw.size) {
        val x = raw[it / 2 * 2] * wide
        val y = raw[it / 2 * 2 + 1] * tall
        val a = turn * KidPainter.RAD
        if (it % 2 == 0) rootX + x * cos(a) - y * sin(a) else rootY + x * sin(a) + y * cos(a)
    }

    /**
     * Keeps [r] between [from] and [to] and below [ceiling], which count as the rig does: across from where it stands,
     * and down to a floor at 304, with the picture ending at [bottom].
     */
    fun keep(r: Rig, from: Float, to: Float, ceiling: Float, bottom: Float) {
        if (stage == Stage.egg) return
        low = 1e6f
        high = -1e6f
        top = 1e6f
        deep = -1e6f
        far = 0f
        when (r.form) {
            Form.UPRIGHT -> {
                headX = r.headX
                headY = chin + (if (species == Species.snake) 0f else .15f * (304f - neck) * r.sit) + r.headY
                // A skull gives in less than the rest, as it does when it is drawn.
                headWide = scale * (1 + .6f * (1 / r.wide - 1))
                headTall = scale * (1 + .6f * (1 / r.tall - 1))
                headTurn = r.tilt
                head(r)
                if (whiskers) {
                    // They go along with a face that turns, until they are on the far side of it.
                    val turn = abs(r.yaw)
                    val out = 109f * cos(r.yaw * KidPainter.RAD) + 62f * sin(turn * KidPainter.RAD)
                    head(r, sign(r.yaw) * mix(out, 90f, ease((turn - 32f) / 12f)), 30f)
                }
                if (gear == Accessory.explorer_pack) for (side in -1..1 step 2) body(r, side * 97f, neck + .5f * (304f - neck))
                if (species == Species.snake) body(r, -112f, 284f)
                if (tail > 0f && (r.reach < .5f || species == Species.snake) && !(baby && species != Species.snake)) {
                    val side = if (species == Species.snake) 1f else r.tailSide
                    val long = (tail + if (species == Species.kitten || species == Species.otter) 10f * r.wave else if (species == Species.snake) 9f * r.tailLift else 0f) * side
                    body(r, long, neck + .5f * (304f - neck))
                    // Whoever leans the other way trails the underside of it.
                    body(r, .9f * long, neck + .9f * (304f - neck))
                }
                if (r.spread > .35f) wings(r)
                if (species != Species.snake && species != Species.penguin && !r.wrapped) {
                    paw(r, -1f, r.armL, r.armLX, r.armLY)
                    paw(r, 1f, r.armR, r.armRX, r.armRY)
                }
                held(r, to - from)
                if (species != Species.snake) {
                    for (side in -1..1 step 2) body(r, side * 80f, neck + .8f * (304f - neck))
                    body(r, r.footLX - 62f, 314f + r.footLY)
                    body(r, r.footRX + 62f, 314f + r.footRY)
                }
                if (species == Species.penguin) {
                    for (side in -1..1 step 2) body(r, side * 88f, neck + .95f * (304f - neck))
                    flipper(r, -1f, r.armL, r.armLX, r.armLY)
                    flipper(r, 1f, r.armR, r.armRX, r.armRY)
                }
                if (perched(r)) {
                    // The end of a scarf hangs past a cheek.
                    if (gear == Accessory.cozy_scarf) body(r, 134f * scale, neck - 60f * scale)
                }
                onFloor(r)
            }
            // Whoever lies down has a few more things lying about than a head and a tail. The numbers are those of its body.
            Form.RECLINE -> {
                resting(r, -50f, 224f, .95f, -38f)
                body(r, -26f, 304f)
                body(r, 153f + max(0f, r.footLX), 262f)
                if (species == Species.otter && !baby) body(r, 174f + 4f * r.wave, 266f)
                if (gear == Accessory.explorer_pack) body(r, -158f, 303f)
            }
            Form.CURL -> {
                val grow = if (baby) .86f else 1f
                resting(r, -46f, if (species == Species.bear) 226f else 233f, .93f, if (species == Species.bear) -4f else -7f)
                body(r, -96f * grow, 300f)
                body(r, grow * when (species) {
                    Species.bunny -> 163f
                    Species.puppy -> if (baby) 142f else 176f
                    Species.fox, Species.red_panda -> if (baby) 142f else 164f
                    Species.chinchilla -> if (baby) 142f else 169f
                    Species.kitten -> if (baby) 142f else 157f
                    else -> 142f
                }, 284f)
                // The best pillows reach further than the head on them.
                if (species == Species.bear) body(r, -151f, 290f)
                if (gear == Accessory.explorer_pack) body(r, if (baby) 152f else 164f, 300f)
            }
            Form.BASK -> {
                val coil = if (baby) .84f else 1f
                resting(r, -10f, 303f - 91f * coil, .88f, 0f)
                for (side in -1..1 step 2) body(r, side * 136f * coil, 284f)
                if (gear == Accessory.explorer_pack) body(r, 171f, 300f)
            }
            Form.SLITHER -> {
                val way = r.way
                val size = if (baby) .74f else if (stage == Stage.big_kid) 1.06f else 1f
                headX = 46f * way + r.headX
                headY = 270f - 77f * scale + r.headY
                headWide = scale
                headTall = scale
                headTurn = r.tilt
                head(r)
                // Some of a long tail may still be on its way in.
                var end = r.x + way * (31f - mix(84f, 262f, r.reach) * size) * r.wide
                // And where there isn't enough floor for all of it, it makes itself shorter.
                val over = max(high, end) - min(low, end) - (to - from)
                if (over > 0f) {
                    val less = min(r.reach, over / (178f * size * r.wide))
                    r.reach -= less
                    end += way * less * 178f * size * r.wide
                }
                low = min(low, end)
                high = max(high, end)
            }
            Form.GLIDE -> {
                val way = r.way
                val ahead = r.x + 171f * r.wide * way
                val behind = r.x - 164f * r.wide * way
                resting(r, 62f * way * if (baby) .82f else 1f, 222f, .93f, 0f)
                low = min(low, min(ahead, behind))
                high = max(high, max(ahead, behind))
            }
        }
        // Nobody gets wider than its room, not even for a moment on the way down.
        if (high - low > to - from) {
            val less = ((to - from) / (high - low)).coerceAtLeast(.8f)
            r.wide *= less
            low = r.x + (low - r.x) * less
            high = r.x + (high - r.x) * less
        }
        under(r)
        around(r, to - from)
        val left = low
        val right = high
        var crown = top
        var sole = deep
        if (r.form == Form.UPRIGHT && r.roll != 0f && !perched(r)) spin(r)
        var move = if (high - low > to - from) (from + to) / 2 - (low + high) / 2 else if (low < from) from - low else if (high > to) to - high else 0f
        // Where there is no room to turn, at least whatever sticks out right now has some.
        if (left + move < from) move = from - left
        if (right + move > to) move = if (right - left > to - from) (from + to) / 2 - (left + right) / 2 else to - right
        r.x += move
        within(r, from, to)
        // A perch comes down from above the ceiling.
        if (perched(r)) return
        if (top < ceiling) {
            val down = min(ceiling - top, max(0f, r.lift))
            r.lift -= down
            // Already on the floor, so it has to duck.
            val over = ceiling - top - down
            if (over > .01f) r.tall *= (1 - over / (304f - r.lift - top - down)).coerceIn(.7f, 1f)
            deep += down
            crown += down
            sole += down
        }
        // Nor does it go through the ceiling to have enough room to turn above the floor.
        if (deep > bottom) r.lift += min(deep - bottom, max(sole - bottom, crown - ceiling)).coerceAtLeast(0f)
    }

    /** Whatever turns all the way round takes the same room all the way. */
    private fun spin(r: Rig) {
        val turned = abs(r.roll) % 360f
        val k = ease(min(turned, 360f - turned) / 60f)
        val middle = 304f + (KidPainter.MIDDLE - 304f) * r.tall - r.lift
        low = min(low, mix(low, r.x - far, k))
        high = max(high, mix(high, r.x + far, k))
        top = min(top, mix(top, middle - far, k))
        deep = max(deep, mix(deep, middle + far, k))
    }

    /** A flipper ends a little past what it points at. */
    private fun flipper(r: Rig, side: Float, up: Float, x: Float, y: Float) {
        val sx = side * 44f
        val sy = .3f * (304f - neck)
        body(r, mix(side * 88f, sx + (x - sx) * 1.1f + side * 6f, up), neck + mix(sy, sy + (y - sy) * 1.1f, up))
    }

    /** An open paw at the end of an arm. */
    private fun paw(r: Rig, side: Float, up: Float, x: Float, y: Float) {
        if (up <= 0f) return
        body(r, mix(side * 56f, x, up) + side * 21f, neck + sunk(r) + mix(.4f * (304f - neck), y, up))
    }

    /** How far its shoulders have come down with the rest of it. */
    private fun sunk(r: Rig) = if (species == Species.snake) 0f else .15f * (304f - neck) * r.sit

    /** How much room something takes that comes and goes: all of it before there is much to be seen. */
    private fun shown(size: Float) = ease(size / .4f)

    /** From inside its owner out to [edge], for something as far along as [shown] says. */
    private fun out(edge: Float, shown: Float) = mix(edge.coerceIn(-90f, 90f), edge, shown)

    /** Half of something that may be held far from its owner, which is as round as it is large. Nothing else ever is. */
    private fun girth(r: Rig) = when (r.prop) {
        Prop.BUG -> 21f
        // Longer than it is wide, and it turns in the air.
        Prop.LEAF -> 15f + 17f * abs(sin((r.propTurn + r.roll) * KidPainter.RAD))
        Prop.FLUTTER -> 32f
        Prop.PEBBLE -> 22f
        Prop.BALL -> 27f
        else -> 0f
    }

    /** What it plays with. Its owner makes room for that as it appears, and no more than there is. */
    private fun held(r: Rig, room: Float) {
        val half = girth(r)
        if (half == 0f) return
        val y = neck + sunk(r) + r.propY
        val left = low
        val right = high
        val radius = far
        if (r.prop == Prop.BUG) {
            // Gone in no time, and the next one may come from the other side. That is no reason to jump about.
            for (side in -1..1 step 2) body(r, side * (abs(r.propX) + half), y)
        } else {
            val k = ease(r.propSize / .9f)
            for (side in -1..1 step 2) body(r, out(r.propX + side * half * r.propSize, k), y)
            body(r, out(r.propX, k), mix(neck, y - (if (r.prop == Prop.LEAF) 33f else half) * r.propSize, k))
        }
        // Only its owner turns over.
        far = radius
        val over = high - low - room
        if (over > 0f) if (high - right > left - low) high -= min(over, high - right) else low += min(over, left - low)
    }

    /** Arm's length is less next to a wall, for whatever is only just appearing and in a room hardly wider than its owner. */
    private fun within(r: Rig, from: Float, to: Float) {
        val half = girth(r) * r.propSize
        if (half == 0f || r.form != Form.UPRIGHT) return
        place(r, r.propX, neck + sunk(r) + r.propY)
        val closer = if (atX - half < from) from - atX + half else if (atX + half > to) to - atX - half else return
        val turn = (r.roll + r.lean) * KidPainter.RAD
        r.propX += closer * cos(turn) / r.wide
        r.propY -= closer * sin(turn) / r.wide
    }

    /** Toys that stay down there while somebody gets up, or turns over. */
    private fun onFloor(r: Rig) {
        val k = shown(r.propSize)
        when (r.prop) {
            Prop.BLOCKS -> {
                // With room for the ones that fall over.
                floor(r, out(SpeciesMotion.TOWER + 46f * r.propSize, k))
                floor(r, out(SpeciesMotion.TOWER - 76f * r.propSize, k))
            }
            Prop.YARN -> {
                floor(r, out(r.propX + 27f * r.propSize, k))
                // The thread is fixed at its other end.
                floor(r, out(r.propX - (96f + r.propX) * r.propSize, k))
            }
            else -> Unit
        }
    }

    private fun floor(r: Rig, x: Float) {
        if (r.roll == 0f) {
            body(r, x, 302f)
            return
        }
        low = min(low, r.x + x * r.wide)
        high = max(high, r.x + x * r.wide)
    }

    private fun wings(r: Rig) {
        val turn = (if (r.flap < 0f) .55f * r.flap else r.flap) * KidPainter.RAD
        val wide = (.5f + .5f * r.spread) * (1 - .0022f * abs(r.flap))
        val tall = .6f + .4f * r.spread
        val long = (304f - neck) / 100f
        for (i in WING.indices step 2) {
            val x = WING[i] * wide
            val y = WING[i + 1] * tall
            val px = 24f + x * cos(turn) - y * sin(turn)
            val py = neck + (28f + x * sin(turn) + y * cos(turn)) * long
            body(r, px, py)
            body(r, -px, py)
        }
    }

    /**
     * What is in the air goes wherever they go, and doesn't turn with them. Most of it comes and goes in the middle of
     * something, and there is room for it all the while, or whoever it is about would be shoved every time.
     */
    private fun around(r: Rig, room: Float) {
        r.near = 1f
        val k = r.fizzes.coerceIn(0f, 1f)
        // Around the head of somebody who lies down, and that is at one end.
        val side = if (r.form == Form.UPRIGHT) 0f else -48f
        // How far out they are, and how large they get there.
        val wide: Float
        val size: Float
        when (r.fizz) {
            Fizz.STARS -> {
                wide = 108f
                size = 21f
            }
            Fizz.NOTES -> {
                wide = 117f
                size = 22f
            }
            Fizz.SPARKS -> {
                wide = 122f
                size = 14f
            }
            Fizz.DUST -> {
                wide = 112f
                size = 38f
            }
            Fizz.HEARTS -> {
                wide = 107f
                size = 20f
            }
            Fizz.DROPS -> {
                wide = 132f
                size = 8f
            }
            Fizz.PIXELS -> {
                wide = 118f
                size = 14f
            }
            Fizz.SNORES -> {
                // They only ever go one way.
                high = max(high, r.x + mix(90f, if (side != 0f) 96f else mix(152f, 136f, r.over), k))
                return
            }
            else -> return
        }
        val middle = if (r.fizz == Fizz.DUST || r.fizz == Fizz.DROPS || r.fizz == Fizz.PIXELS) 0f else side
        // As close as it takes for both ends of it to be seen, next to its owner or around it.
        r.near = min(1f, min((room - 2 * size) / (2 * wide), min((room - (high - r.x) - size) / (wide - middle), (room + (low - r.x) - size) / (wide + middle)))).coerceAtLeast(.6f)
        low = min(low, r.x + r.near * (middle - wide) - size)
        high = max(high, r.x + r.near * (middle + wide) + size)
        if (r.fizz == Fizz.STARS) top = min(top, chin - 88f * scale - 13f - 17f * k - r.lift)
    }

    /** What it lies on, sits on or hangs from doesn't turn with it either. */
    private fun under(r: Rig) {
        val left: Float
        val right: Float
        when (r.ground) {
            Ground.CUSHION -> {
                left = if (r.form == Form.UPRIGHT) 124f else 158f
                right = left
            }
            Ground.LILY -> {
                left = 127f
                right = 127f
            }
            Ground.RIPPLES -> {
                left = 151f
                right = 167f
            }
            Ground.PERCH -> {
                left = 84f
                right = 92f
            }
            Ground.NONE -> return
        }
        val k = if (r.ground == Ground.PERCH) 1f else r.grounded.coerceIn(0f, 1f)
        low = min(low, r.x - left * k)
        high = max(high, r.x + right * k)
    }

    private fun perched(r: Rig) = r.ground == Ground.PERCH

    /** A head that has been put down somewhere, the way it is painted there. */
    private fun resting(r: Rig, x: Float, y: Float, size: Float, angle: Float) {
        headX = x + r.headX
        headY = y + r.headY
        headWide = scale * size * if (baby) .9f else 1f
        headTall = headWide
        headTurn = angle + r.tilt
        head(r)
    }

    private fun head(r: Rig) {
        ears(r, right, 1f, r.earR)
        ears(r, left, -1f, -r.earL)
        head(r, cheek, 25f)
        head(r, -cheek, 25f)
        val hat = hat
        head(r, 0f, min(tuft, -hat))
        if (hat > 0f) for (side in -1..1 step 2) head(r, side * 82f, -hat + 32f)
        // And the one that has a tassel on one side.
        if (gear == Accessory.sleep_cap) tassel(r)
        // Nor does a brim end where the rest of it does.
        if (gear == Accessory.rain_hat) for (side in -1..1 step 2) head(r, side * 105f, if (species == Species.froglet) -48f else -35f)
    }

    private fun tassel(r: Rig) = head(r, 124f, -47f)

    private fun ears(r: Rig, ends: FloatArray, side: Float, ear: Float) {
        val turn = when {
            species == Species.puppy -> -abs(ear) * .9f - ear * .1f
            species == Species.panda || species == Species.bear || species == Species.otter -> 0f
            else -> ear
        } * KidPainter.RAD
        val s = sin(turn)
        val c = cos(turn)
        for (i in ends.indices step 2) {
            val x = ends[i] - rootX
            val y = ends[i + 1] - rootY
            head(r, side * (rootX + x * c - y * s), rootY + x * s + y * c)
        }
    }

    private fun head(r: Rig, x: Float, y: Float) {
        val a = headTurn * KidPainter.RAD
        val hx = x * headWide
        val hy = y * headTall
        body(r, headX + hx * cos(a) - hy * sin(a), headY + hx * sin(a) + hy * cos(a))
    }

    private fun body(r: Rig, x: Float, y: Float) {
        place(r, x, y)
        low = min(low, atX)
        high = max(high, atX)
        top = min(top, atY)
        deep = max(deep, atY)
    }

    private var atX = 0f
    private var atY = 0f

    /** Where a place on its body is in the picture, whichever way up that is. */
    private fun place(r: Rig, x: Float, y: Float) {
        val a = r.lean * KidPainter.RAD
        if (r.roll == 0f) {
            val bx = x * r.wide
            val by = (y - 304f) * r.tall
            atX = r.x + bx * cos(a) - by * sin(a)
            atY = 304f - r.lift + bx * sin(a) + by * cos(a)
            return
        }
        // First from its feet, then around its middle.
        val b = r.roll * KidPainter.RAD
        val sx = x * cos(a) - (y - 304f) * sin(a)
        val sy = x * sin(a) + (y - 304f) * cos(a) + 304f - KidPainter.MIDDLE
        atX = r.x + (sx * cos(b) - sy * sin(b)) * r.wide
        atY = 304f - r.lift + (sx * sin(b) + sy * cos(b) + KidPainter.MIDDLE - 304f) * r.tall
        far = max(far, hypot(sx, sy) * max(r.wide, r.tall) + 3f)
    }

    private companion object {
        /** The corners of an open wing, from where it grows. */
        val WING = floatArrayOf(65f, -97f, 102f, -70f, 143f, -22f, 46f, 34f)
    }
}
