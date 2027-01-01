package dev.dyna.kinling.art

import android.graphics.Path
import dev.dyna.kinling.net.Pose
import kotlin.math.*

/** The ways a body can be put together. Everything else about a pose is a number, and can be anywhere in between. */
internal enum class Form {
    /** On two feet, sitting, in the air or head down. A snake sits on its coils. */
    UPRIGHT,
    /** On its back, belly up and feet in the air. */
    RECLINE,
    /** A warm heap with a head on it. */
    CURL,
    /** A penguin on its belly. */
    GLIDE,
    /** A snake laid out along its own track. */
    SLITHER,
    /** A snake wound up as tightly as it goes. */
    BASK,
}

/** What is in somebody's paws, or within their reach. */
internal enum class Prop(
    /** From the middle of a snack to the end that is bitten first. */
    val high: Float = 0f,
) {
    NONE, CONSOLE, BOOK, PAD, HEART,
    BLOCKS, YARN, PEBBLE, BALL, DUCKY, FLUTTER, LEAF,
    BAMBOO(44f), APPLE(21f), BERRY(21f), CARROT(38f), FISH(36f), BISCUIT(29f), SUNBERRY(21f), BUG, HONEY,
}

/** What is in the air around them. */
internal enum class Fizz { NONE, PIXELS, NOTES, CRUMBS, DUST, HEARTS, STARS, DROPS, SNORES, SPARKS }

/** What is under them, or what they hang from. */
internal enum class Ground { NONE, CUSHION, LILY, PERCH, RIPPLES }

/**
 * Where every joint of a kid is right now. [SpeciesMotion] decides, [KidPainter] draws, and [mix] goes from one to the
 * other. One rig lasts as long as its kid, so moving costs nothing but arithmetic.
 *
 * Units are those of the portrait, 340 to the picture, with the ground at y = 304. Turns are in degrees.
 */
internal class Rig {
    val joints = FloatArray(SIZE)
    var form = Form.UPRIGHT
    var prop = Prop.NONE
    var fizz = Fizz.NONE
    var ground = Ground.NONE
    /** Which of the server's poses this is, if it's one of them. What a kid was asked for last says nothing about now. */
    var pose = Pose.idle
    /** How far along whatever is being done with [prop] is, from 0 to 1, and how often it has been done. */
    var work = 0f
    var round = 0
    /** Runs on while a body slithers, so that its waves stay where they are on the floor. */
    var track = 0f
    /** Which way a body that lies along the floor is headed: 1 is right. Its head may look wherever it likes. */
    var way = 1f
    /** How far out whatever is in the air gets: 1 unless there are walls. Only [Silhouette] knows about those. */
    var near = 1f
    /** Which way round a [mix] that starts here has set out to go, in turns that may lie past half a circle. */
    private var rollTo = Float.NaN
    private var yawTo = Float.NaN

    // The whole kid.
    var x: Float get() = joints[0]; set(v) { joints[0] = v }
    var lift: Float get() = joints[1]; set(v) { joints[1] = v }
    /** Around the feet. */
    var lean: Float get() = joints[2]; set(v) { joints[2] = v }
    /** Around the middle. */
    var roll: Float get() = joints[3]; set(v) { joints[3] = v }
    /** How much of the way to hanging head down that is: 0 on its feet, and 1 upside down. */
    val over get() = .5f - .5f * cos(roll * KidPainter.RAD)
    var wide: Float get() = joints[4]; set(v) { joints[4] = v }
    var tall: Float get() = joints[5]; set(v) { joints[5] = v }
    var sit: Float get() = joints[6]; set(v) { joints[6] = v }
    var breath: Float get() = joints[7]; set(v) { joints[7] = v }

    // The head. A yaw of 180 shows its back.
    var headX: Float get() = joints[8]; set(v) { joints[8] = v }
    var headY: Float get() = joints[9]; set(v) { joints[9] = v }
    var tilt: Float get() = joints[10]; set(v) { joints[10] = v }
    var yaw: Float get() = joints[11]; set(v) { joints[11] = v }
    var lookX: Float get() = joints[12]; set(v) { joints[12] = v }
    var lookY: Float get() = joints[13]; set(v) { joints[13] = v }
    /** From wide open to shut. */
    var lids: Float get() = joints[14]; set(v) { joints[14] = v }
    /** Above one half the eyes smile. */
    var glee: Float get() = joints[15]; set(v) { joints[15] = v }
    var mouth: Float get() = joints[16]; set(v) { joints[16] = v }
    var chew: Float get() = joints[17]; set(v) { joints[17] = v }
    var tongue: Float get() = joints[18]; set(v) { joints[18] = v }
    /** A frog's throat, or anybody's full cheeks. */
    var puff: Float get() = joints[19]; set(v) { joints[19] = v }
    var nose: Float get() = joints[20]; set(v) { joints[20] = v }

    // Ears turn outwards. The left ones are on the left of the picture.
    var earL: Float get() = joints[21]; set(v) { joints[21] = v }
    var earR: Float get() = joints[22]; set(v) { joints[22] = v }

    var tail: Float get() = joints[23]; set(v) { joints[23] = v }
    var tailLift: Float get() = joints[24]; set(v) { joints[24] = v }
    /** 1 on the right, -1 on the left, and edge-on in between. */
    var tailSide: Float get() = joints[25]; set(v) { joints[25] = v }
    /** What runs down a long tail, or a whole snake. */
    var wave: Float get() = joints[26]; set(v) { joints[26] = v }

    var footLX: Float get() = joints[27]; set(v) { joints[27] = v }
    var footLY: Float get() = joints[28]; set(v) { joints[28] = v }
    var footLA: Float get() = joints[29]; set(v) { joints[29] = v }
    var footRX: Float get() = joints[30]; set(v) { joints[30] = v }
    var footRY: Float get() = joints[31]; set(v) { joints[31] = v }
    var footRA: Float get() = joints[32]; set(v) { joints[32] = v }
    /** A bundled baby only shows its toes when it needs them. */
    var toes: Float get() = joints[33]; set(v) { joints[33] = v }

    // How much a paw reaches for its place, and that place from the neck. Otherwise it hangs and swings.
    var armL: Float get() = joints[34]; set(v) { joints[34] = v }
    var armLX: Float get() = joints[35]; set(v) { joints[35] = v }
    var armLY: Float get() = joints[36]; set(v) { joints[36] = v }
    var armR: Float get() = joints[37]; set(v) { joints[37] = v }
    var armRX: Float get() = joints[38]; set(v) { joints[38] = v }
    var armRY: Float get() = joints[39]; set(v) { joints[39] = v }
    var swingL: Float get() = joints[40]; set(v) { joints[40] = v }
    var swingR: Float get() = joints[41]; set(v) { joints[41] = v }

    // A bat's wings: folded or thrown wide, beating, and wrapped around it like a blanket.
    var wing: Float get() = joints[42]; set(v) { joints[42] = v }
    var flap: Float get() = joints[43]; set(v) { joints[43] = v }
    var wrap: Float get() = joints[44]; set(v) { joints[44] = v }
    /** There are only two of them, so they are either a blanket in front or wings behind. Halfway, both are folded. */
    val wrapped get() = wrap >= .5f
    /** What is left of [wing] for as long as there is some [wrap] to get out of. */
    val spread get() = wing * (1 - 2 * wrap).coerceIn(0f, 1f)

    // The thing in hand, from the neck.
    var propX: Float get() = joints[45]; set(v) { joints[45] = v }
    var propY: Float get() = joints[46]; set(v) { joints[46] = v }
    var propTurn: Float get() = joints[47]; set(v) { joints[47] = v }
    var propSize: Float get() = joints[48]; set(v) { joints[48] = v }
    var fizzes: Float get() = joints[49]; set(v) { joints[49] = v }
    var grounded: Float get() = joints[50]; set(v) { joints[50] = v }
    /** How much of its mood a kid wears around its head. */
    var aura: Float get() = joints[51]; set(v) { joints[51] = v }
    /** How far a snake has unwound, or how close a tail is tucked. */
    var reach: Float get() = joints[52]; set(v) { joints[52] = v }
    /** How far the elbow of a raised arm goes out of its way, around a face rather than across it. */
    var elbow: Float get() = joints[53]; set(v) { joints[53] = v }
    /** How far a snake has pulled up a coil to hide behind. */
    var hide: Float get() = joints[54]; set(v) { joints[54] = v }
    /** How much the right hind leg has left the others to see about an ear. It is drawn as a leg until there's nothing left of this. */
    var scratch: Float get() = joints[55]; set(v) { joints[55] = v }
    /** How deep it sleeps. Eyes are shut for a good stretch as well, and that is no reason not to hear anything. */
    var dozing: Float get() = joints[56]; set(v) { joints[56] = v }

    init { clear() }

    fun clear() {
        joints.fill(0f)
        wide = 1f
        tall = 1f
        tailSide = 1f
        propSize = 1f
        aura = 1f
        form = Form.UPRIGHT
        prop = Prop.NONE
        fizz = Fizz.NONE
        ground = Ground.NONE
        pose = Pose.idle
        work = 0f
        round = 0
        track = 0f
        way = 1f
        near = 1f
        rollTo = Float.NaN
        yawTo = Float.NaN
    }

    fun copy(o: Rig) {
        o.joints.copyInto(joints)
        name(o)
        rollTo = Float.NaN
        yawTo = Float.NaN
    }

    /** Whoever sets out from here turns its face past [by], given in turns that count on from [facing], which is where it looks now. */
    fun turnPast(by: Float, facing: Float) {
        yawTo = by - (facing - yaw)
    }

    private fun name(o: Rig) {
        form = o.form
        prop = o.prop
        fizz = o.fizz
        ground = o.ground
        pose = o.pose
        work = o.work
        round = o.round
        track = o.track
        way = o.way
        near = o.near
    }

    /** From [o], which this is at 0, to what it has been set to, which it is at 1. Bodies change shape on the way down. */
    fun mix(o: Rig, part: Float) {
        if (part >= 1f) return
        if (part <= 0f) {
            copy(o)
            return
        }
        // A thing that is only in one of the two comes and goes where it is, rather than flying in from the neck.
        val bare = o.prop == Prop.NONE
        val leaving = prop == Prop.NONE && !bare
        val same = o.prop == prop
        val px = if (bare) propX else if (leaving) o.propX else if (part < .5f) o.propX else propX
        val py = if (bare) propY else if (leaving) o.propY else if (part < .5f) o.propY else propY
        val size = if (same) mix(o.propSize, propSize, part) else if (part < .5f) o.propSize * (1 - 2 * part) else propSize * (2 * part - 1)
        val other = form != o.form
        val puffs = if (fizz == o.fizz) mix(o.fizzes, fizzes, part) else if (part < .5f) o.fizzes * (1 - 2 * part) else fizzes * (2 * part - 1)
        // What hangs in the air for one pose is gone before that of the next one comes.
        val glow = if (pose == o.pose) mix(o.aura, aura, part) else if (part < .5f) o.aura * (1 - 2 * part) else aura * (2 * part - 1)
        val floor = if (ground == o.ground) mix(o.grounded, grounded, part) else if (part < .5f) o.grounded * (1 - 2 * part) else grounded * (2 * part - 1)
        // The short way round, whichever way it went to get there. Where it is going may move on meanwhile, and that is no
        // reason to turn back halfway and go round the other side.
        o.rollTo = nearest(roll, if (o.rollTo.isNaN()) o.roll else o.rollTo)
        o.yawTo = nearest(yaw, if (o.yawTo.isNaN()) o.yaw else o.yawTo)
        // And never more than half a circle from the front, or a face that has hardly moved would count as gone.
        val over = nearest(mix(o.roll, o.rollTo, part), 0f)
        val round = nearest(mix(o.yaw, o.yawTo, part), 0f)
        for (i in 0 until SIZE) joints[i] = mix(o.joints[i], joints[i], part)
        roll = over
        yaw = round
        if (!same) {
            propX = px
            propY = py
        }
        propSize = size
        fizzes = puffs
        grounded = floor
        aura = glow
        if (other) {
            // Down into the new shape and up again, like anybody who changes position.
            val dip = sin(PI.toFloat() * part)
            tall *= 1 - .16f * dip
            wide *= 1 + .1f * dip
        }
        if (part < .5f) name(o)
    }

    fun arms(k: Float, lx: Float, ly: Float, rx: Float, ry: Float) {
        armL = k
        armLX = lx
        armLY = ly
        armR = k
        armRX = rx
        armRY = ry
    }

    /** The same on both sides. */
    fun arms(k: Float, x: Float, y: Float) = arms(k, -x, y, x, y)

    /**
     * [k] of the way from wherever both paws are to ([x], [y]) on either side. One that is already up sets out from there,
     * and one that hangs comes straight up. Each place counts for as much as it is reached for.
     */
    fun raise(k: Float, x: Float, y: Float) {
        if (k <= 0f) return
        val left = mix(armL, 1f, k)
        armLX = mix(armLX, -x, k / left)
        armLY = mix(armLY, y, k / left)
        armL = left
        val right = mix(armR, 1f, k)
        armRX = mix(armRX, x, k / right)
        armRY = mix(armRY, y, k / right)
        armR = right
    }

    fun ears(both: Float) {
        earL += both
        earR += both
    }

    fun hold(what: Prop, x: Float, y: Float, turn: Float = 0f, size: Float = 1f) {
        prop = what
        propX = x
        propY = y
        propTurn = turn
        propSize = size
    }

    fun air(what: Fizz, amount: Float = 1f) {
        fizz = what
        fizzes = amount
    }

    fun on(what: Ground, amount: Float = 1f) {
        ground = what
        grounded = amount
    }

    companion object { const val SIZE = 57 }
}

/**
 * A soft tube through a few knots, given as x, y and half its width. The ends are round, so it can taper to a tail tip.
 * Its path and its numbers are made once, and winding it somewhere else every frame allocates nothing.
 */
internal class Ribbon(private val most: Int, private val fine: Int = 6) {
    val path = Path()
    private val knots = FloatArray(most * 3)
    private var count = 0
    private val xs = FloatArray((most - 1) * fine + 1)
    private val ys = FloatArray(xs.size)
    private val rs = FloatArray(xs.size)
    private var steps = 0

    fun begin() {
        count = 0
    }

    fun to(x: Float, y: Float, half: Float) {
        check(count < most)
        knots[count * 3] = x
        knots[count * 3 + 1] = y
        knots[count * 3 + 2] = half
        count++
    }

    private fun knot(i: Int, k: Int) = knots[i.coerceIn(0, count - 1) * 3 + k]

    /** Catmull-Rom keeps the curve on its knots, so a tip lands exactly where a pose asks for it. */
    private fun along(i: Int, k: Int, t: Float): Float {
        val a = knot(i - 1, k)
        val b = knot(i, k)
        val c = knot(i + 1, k)
        val d = knot(i + 2, k)
        return .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
    }

    fun end(): Path {
        check(count > 1)
        steps = (count - 1) * fine
        for (s in 0..steps) {
            val i = min(s / fine, count - 2)
            val t = s / fine.toFloat() - i
            xs[s] = along(i, 0, t)
            ys[s] = along(i, 1, t)
            rs[s] = along(i, 2, t).coerceAtLeast(1f)
        }
        path.rewind()
        // Overlapping discs and quads would leave seams in the rim, so walk one side and back the other.
        edge(0, 1, true)
        for (s in 1..steps) edge(s, 1, false)
        cap(steps, steps - 1)
        for (s in steps downTo 0) edge(s, -1, false)
        cap(0, 1)
        path.close()
        return path
    }

    private fun edge(s: Int, side: Int, first: Boolean) {
        val a = max(0, s - 1)
        val b = min(steps, s + 1)
        val length = hypot(xs[b] - xs[a], ys[b] - ys[a]).coerceAtLeast(.001f)
        val px = xs[s] - side * (ys[b] - ys[a]) / length * rs[s]
        val py = ys[s] + side * (xs[b] - xs[a]) / length * rs[s]
        if (first) path.moveTo(px, py) else path.lineTo(px, py)
    }

    private fun cap(s: Int, from: Int) {
        val heading = atan2(ys[s] - ys[from], xs[s] - xs[from])
        for (i in 1..7) {
            val angle = heading + (PI / 2 - i * PI / 8).toFloat()
            path.lineTo(xs[s] + cos(angle) * rs[s], ys[s] + sin(angle) * rs[s])
        }
    }

    private fun at(values: FloatArray, k: Float): Float {
        val s = k.coerceIn(0f, 1f) * steps
        val i = min(s.toInt(), steps - 1)
        return mix(values[i], values[i + 1], s - i)
    }

    fun x(k: Float) = at(xs, k)

    fun y(k: Float) = at(ys, k)

    fun half(k: Float) = at(rs, k)

    /** Which way it runs there, in degrees. */
    fun heading(k: Float): Float {
        val s = (k.coerceIn(0f, 1f) * steps).toInt().coerceIn(0, steps - 1)
        return atan2(ys[s + 1] - ys[s], xs[s + 1] - xs[s]) * 57.29578f
    }
}

/** The same tube for something that never moves. */
internal fun ribbon(vararg knots: Float): Path {
    require(knots.size > 3 && knots.size % 3 == 0)
    val ribbon = Ribbon(knots.size / 3, 10)
    ribbon.begin()
    for (i in knots.indices step 3) ribbon.to(knots[i], knots[i + 1], knots[i + 2])
    return ribbon.end()
}

/** The same way round as [turn], given in whatever number of whole turns comes closest to [to]. */
internal fun nearest(turn: Float, to: Float) = turn - 360f * round((turn - to) / 360f)

// -- Timing -----------------------------------------------------------------------------------

/** One smooth hill between [a] and [b], and nothing outside. */
internal fun hump(u: Float, a: Float, b: Float) = if (u <= a || u >= b) 0f else sin(PI.toFloat() * (u - a) / (b - a))

/** Up between [a] and [b], and down again between [c] and [d]. */
internal fun hold(u: Float, a: Float, b: Float, c: Float, d: Float) = ease((u - a) / (b - a)) * (1 - ease((u - c) / (d - c)))

/** The same dice for the same numbers, from 0 up to 1. */
internal fun dice(seed: Int, turn: Int, salt: Int): Float {
    var h = seed * -1640531527 + turn * -2048144789 + salt * -1028477379
    h = (h xor (h ushr 15)) * -2048144789
    h = (h xor (h ushr 13)) * -1028477379
    h = h xor (h ushr 16)
    return (h ushr 8) / 16777216f
}
