package dev.dyna.kinling.art

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.dyna.kinling.net.Room
import kotlin.math.*

/** What it is like outside all four rooms. A family picks it for the mood, no forecast is asked. Names are persisted. */
enum class SpaceWeather(val line: String) {
    BREEZY("Billowing curtains and dandelion seeds"),
    RAINY("Drops on the glass, puddles in the yard"),
    PETALS("Blossoms by day, fireflies by night"),
    SNOWY("Slow flakes and a frosty sill");

    /** The picture that stands for it. */
    val icon = name.lowercase()

    val next get() = entries[(ordinal + 1) % entries.size]
}

/** The front corner, where the family puts one thing of its own: the middle of it, and the floor under it. */
internal const val CORNER_X = 488f
internal const val CORNER_Y = 395f

/**
 * Something in a room that answers a finger. The box is where it can be touched, in the room's own 600 × 450 units,
 * and is generous, because a room on a small phone is no wider than a thumb is long.
 */
enum class RoomProp(val deed: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
    WINDOW("Let the breeze in", 134f, -200f, 466f, 226f),
    CLOCK("Call the cuckoo", 476f, 102f, 572f, 194f),
    BUNTING("Flutter the flags", -400f, -200f, 1000f, 104f),
    KETTLE("Lift the kettle lid", 430f, 84f, 1000f, 312f),
    DUCK("Squeeze the rubber ducky", 36f, 130f, 158f, 238f),
    TUB("Stir up the bubbles", -400f, 130f, 1000f, 312f),
    TREE("Shake the tree", -400f, -200f, 1000f, 236f),
    // Only one of these at a time, and below everything above.
    NOOK("Press start"),
    EASEL("Dab on some paint"),
    TRAY("Stir the tea"),
    BASKET("Rummage in the toy basket"),
    BEANBAG("Plump up the beanbag");

    constructor(deed: String) : this(deed, CORNER_X - 62, 313f, CORNER_X + 62, 403f)

    val x get() = when (this) {
        BUNTING -> 48f
        KETTLE -> 510f
        TUB -> 470f
        TREE -> 120f
        else -> (left + right) / 2
    }
    val y get() = when (this) {
        WINDOW -> 80f
        BUNTING -> 62f
        KETTLE -> 112f
        TUB -> 206f
        TREE -> 70f
        else -> (top + bottom) / 2
    }

    companion object {
        private val nursery = listOf(WINDOW, CLOCK, BUNTING)
        private val kitchen = listOf(KETTLE, WINDOW)
        private val bath = listOf(DUCK, WINDOW, TUB)
        private val backyard = listOf(TREE)

        /** Whatever can be touched in [room] with [toy] in the corner, the thing in front first. */
        fun within(room: Room, toy: RoomToy = RoomToy.CLASSIC): List<RoomProp> {
            val own = when (room) {
                Room.nursery -> nursery
                Room.kitchen -> kitchen
                Room.bath -> bath
                Room.backyard -> backyard
            }
            return if (toy.prop == null) own else listOf(toy.prop) + own
        }

        /**
         * The one at a place in [room], or null for the kid, who stands in front of everything, and for plain wall and
         * floor. [kid] is how tall it is for the room: one, or less in a wide window that shows only a strip of the walls.
         * One that is up and about is wherever [middle], [half], [top] and [bottom] say. Only the [toy] stands in front of it.
         */
        fun at(
            room: Room,
            x: Float,
            y: Float,
            kid: Float = 1f,
            middle: Float = 300f,
            half: Float = 112f * kid,
            top: Float = 225f - 121f * kid,
            bottom: Float = Float.MAX_VALUE,
            toy: RoomToy = RoomToy.CLASSIC,
        ): RoomProp? {
            toy.prop?.let { if (x in it.left..it.right && y in it.top..it.bottom) return it }
            if (abs(x - middle) < half && y > top && y < bottom) return null
            return within(room).firstOrNull { x in it.left..it.right && y in it.top..it.bottom }
        }
    }
}

/**
 * What a few taps leave behind in a room: a push that dies down, and up to three bursts of petals, bubbles or sparkles.
 * Everything follows from when a tap happened, so a frame only asks and never makes anything.
 */
class RoomImpulse {
    private val count = RoomProp.entries.size
    private val since = FloatArray(count) { NEVER }
    private val before = FloatArray(count)
    private val burst = IntArray(BURSTS) { -1 }
    private val burstAt = FloatArray(BURSTS) { NEVER }
    private val burstX = FloatArray(BURSTS)
    private val burstY = FloatArray(BURSTS)
    private var next = 0
    private var now = 0f

    /** Goes up with every tap, for a room that only moves when it's touched. */
    var taps by mutableIntStateOf(0)
        private set

    /** The next frame is the first one that shows it. */
    fun tap(prop: RoomProp, x: Float = prop.x, y: Float = prop.y) {
        // A second tap pushes on from where the first one has got to, so nothing snaps back to its start.
        before[prop.ordinal] = energy(prop)
        since[prop.ordinal] = WAITING
        burst[next] = prop.ordinal
        burstAt[next] = WAITING
        burstX[next] = x
        burstY[next] = y
        next = (next + 1) % BURSTS
        lastX = x
        lastY = y
        last = prop.ordinal
        taps++
    }

    private var last = -1
    /** Where the last tap was, and how long ago, for whoever turns round to see what that was. */
    internal var lastX = 0f
        private set
    internal var lastY = 0f
        private set
    internal val lastAge get() = if (last < 0) LASTS else age(RoomProp.entries[last])

    /** Called with the time of every frame, before anything below is asked. */
    fun settle(time: Float) {
        now = time
        for (i in 0 until count) if (since[i] == WAITING) since[i] = time
        for (i in 0 until BURSTS) if (burstAt[i] == WAITING) burstAt[i] = time
    }

    val busy: Boolean
        get() {
            for (i in 0 until BURSTS) if (burst[i] >= 0 && (burstAt[i] == WAITING || now - burstAt[i] in 0f..LASTS)) return true
            return false
        }

    /** Seconds since the last push, or a long time. */
    fun age(prop: RoomProp): Float {
        val at = since[prop.ordinal]
        return if (at == WAITING) 0f else if (at == NEVER || now < at || now - at > LASTS) LASTS else now - at
    }

    /** From nothing up to one in a moment, and slowly down to nothing again. */
    fun energy(prop: RoomProp): Float {
        val i = prop.ordinal
        if (since[i] == WAITING) return before[i]
        val age = age(prop)
        if (age >= LASTS) return 0f
        return before[i] * exp(-6f * age) + min(1f, age / .11f) * exp(-1.55f * age) * (1 - age / LASTS)
    }

    /** What's left of a push as a shake, [speed] radians a second. */
    fun shake(prop: RoomProp, speed: Float) = energy(prop) * sin(age(prop) * speed)

    /** How long burst [i] has been going if it came out of [prop], or -1. */
    internal fun burst(i: Int, prop: RoomProp): Float {
        if (burst[i] != prop.ordinal || burstAt[i] == WAITING) return -1f
        val age = now - burstAt[i]
        return if (age in 0f..LASTS) age else -1f
    }

    internal fun x(i: Int) = burstX[i]

    internal fun y(i: Int) = burstY[i]

    companion object {
        /** Seconds until a room has forgotten a tap. */
        const val LASTS = 2.8f
        internal const val BURSTS = 3
        private const val NEVER = -1e6f
        private const val WAITING = -2e6f
    }
}
