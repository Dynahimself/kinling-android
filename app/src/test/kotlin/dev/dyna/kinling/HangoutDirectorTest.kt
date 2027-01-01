package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** What a kid gets up to in an hour, and what it never does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HangoutDirectorTest : TidyLooper() {
    private fun director(species: Species, seed: Int = 7, room: Room = Room.nursery, mood: Mood = Mood.happy, light: Daylight = Daylight.Afternoon, stage: Stage = Stage.toddler) =
        HangoutDirector(species, stage, seed).apply {
            mind(room, mood, light)
            begin(0f)
        }

    /** Calls [each] at the end of everything it does, until there have been [turns]. */
    private fun HangoutDirector.live(turns: Int, each: HangoutDirector.(Float) -> Unit) {
        var t = 0f
        while (turn < turns) {
            t = (end - .001f).coerceAtLeast(t)
            each(t)
            advance(end + .0001f)
        }
    }

    @Test
    fun theSameKidHasTheSameAfternoon() {
        for (species in Species.entries) {
            val one = director(species)
            val other = director(species)
            var different = 0
            val stranger = director(species, seed = 8)
            var t = 0f
            while (t < 400f) {
                one.advance(t)
                // Somebody who only looks now and then sees the same.
                if (t.toInt() % 5 == 0) {
                    other.advance(t)
                    assertEquals(one.activity, other.activity)
                    assertEquals(one.x(t), other.x(t), 0f)
                    assertEquals(one.depth(t), other.depth(t), 0f)
                    assertEquals(one.caption(t), other.caption(t))
                }
                stranger.advance(t)
                if (stranger.activity != one.activity) different++
                t += .1f
            }
            assertTrue("$species has a life of its own", different > 1000)
            // And back to an earlier moment.
            val before = director(species).apply { advance(50f) }
            one.advance(50f)
            assertEquals(before.activity, one.activity)
            assertEquals(before.x(50f), one.x(50f), 0f)
        }
    }

    @Test
    fun nothingIsDoneTwiceInARowAndEverythingIsDoneAtSomePoint() {
        for (species in Species.entries) for (room in Room.entries) {
            val seen = mutableSetOf<HangoutActivity>()
            for (mood in Mood.entries) for (light in Daylight.entries) {
                var last: HangoutActivity? = null
                var turn = -1
                var began = 0f
                director(species, mood.ordinal, room, mood, light).live(30) { t ->
                    seen += activity
                    if (turn != this.turn) {
                        assertNotEquals("$species in the $room", last, activity)
                        last = activity
                        turn = this.turn
                        began = arrive
                    }
                    assertTrue("$species: $loops rounds of $activity", loops in 3..6)
                    if (activity != HangoutActivity.WANDER) {
                        assertEquals(loops * cycle, end - arrive, .01f)
                        assertTrue("$species: ${end - arrive} s of $activity", end - arrive in 9f..19.5f)
                    } else if (step == loops - 1) assertTrue("$species strolls for ${t - began} s", t - began in 4f..40f)
                }
            }
            assertEquals("$species in the $room", HangoutActivity.entries.toSet(), seen)
        }
    }

    /** Whatever is in the corner is there to be used: one turn in five at least, even in a room that was never meant for it, and never the only thing there is to do. */
    @Test
    fun theCornerHasAPull() {
        fun share(species: Species, room: Room, toy: RoomToy, what: HangoutActivity): Float {
            var count = 0
            var all = 0
            for (seed in 0 until 6) HangoutDirector(species, Stage.toddler, seed).apply {
                mind(room, Mood.happy, Daylight.Afternoon, toy)
                begin(0f)
                var turn = -1
                live(120) { t ->
                    if (turn != this.turn) {
                        turn = this.turn
                        all++
                        if (activity == what) count++
                        if (toy != RoomToy.CLASSIC && activity.ordinal !in listOf(HangoutActivity.WANDER.ordinal, HangoutActivity.WINDOW_WATCH.ordinal))
                            assertTrue("$species hides behind the $toy for $activity: ${x(t) / reach}", x(t) / reach < .23f)
                    }
                }
            }
            return count / all.toFloat()
        }
        for (toy in RoomToy.entries.drop(1)) for (room in Room.entries) {
            val what = toy.loves!!
            var with = 0f
            var without = 0f
            for (species in Species.entries) {
                with += share(species, room, toy, what) / Species.entries.size
                without += share(species, room, RoomToy.CLASSIC, what) / Species.entries.size
            }
            println("$toy in the $room: $what $without -> $with")
            assertTrue("$toy in the $room only makes it $with from $without", with > without * 1.25f && with > .2f)
            assertTrue("$toy in the $room is all there is: $with", with < .5f)
        }
    }

    /** A room nobody has touched goes on exactly as it did. */
    @Test
    fun withoutACornerNothingChanges() {
        for (species in Species.entries) for (room in Room.entries) {
            val one = director(species, room = room)
            val other = HangoutDirector(species, Stage.toddler, 7).apply {
                mind(room, Mood.happy, Daylight.Afternoon, RoomToy.CLASSIC)
                begin(0f)
            }
            for (i in 0..300) {
                one.advance(i * .7f)
                other.advance(i * .7f)
                assertEquals(one.activity, other.activity)
                assertEquals(one.x(i * .7f), other.x(i * .7f), 0f)
            }
        }
    }

    /** Feet only ever take whole steps, nobody leaves the room, and nobody is suddenly somewhere else, whatever stands in the corner. */
    @Test
    fun everyWayIsWalked() {
        for (species in Species.entries) for (reach in listOf(40f, 50f, 60f, 68f, 190f, 330f)) for (corner in RoomToy.entries) for (side in -1..1) {
            val it = director(species, reach.toInt())
            it.mind(Room.nursery, Mood.happy, Daylight.Afternoon, corner)
            it.within(reach)
            // From the middle, or from where a window that was folded up has left it: right against a wall.
            it.begin(0f, side * reach)
            var x = it.x(0f)
            var depth = it.depth(0f)
            var t = 0f
            var far = 0f
            while (t < 900f) {
                it.advance(t)
                val now = it.x(t)
                // Words only for what went wrong: there are millions of frames here.
                if (abs(now) > reach + .01f) fail("$species with the $corner at $now of $reach while ${it.activity} at $t")
                if (abs(now - x) >= 23f) fail("$species jumps from $x to $now while ${it.activity} at $t")
                if (it.depth(t) !in 0f..1f || abs(it.depth(t) - depth) >= .2f) fail("$species goes from $depth to ${it.depth(t)}")
                if (it.travelling(t)) {
                    if ((now - x) * it.dir <= -.01f) fail("$species walks ${now - x} facing ${it.dir}")
                    if (it.strides < 1) fail("$species walks in no steps at all")
                }
                far = maxOf(far, abs(now))
                x = now
                depth = it.depth(t)
                t += 1 / 30f
            }
            if (reach > 100f && corner == RoomToy.CLASSIC) assertTrue("$species only ever gets to $far of $reach", far > reach * .55f)
        }
    }

    /** All of the next [legs], step by step: wherever it goes from here, there is floor under it. */
    private fun HangoutDirector.staysOnTheFloor(legs: Int, who: () -> String) {
        repeat(legs) {
            for (k in 0..24) {
                val t = mix(start, end - .001f, k / 24f)
                if (abs(x(t)) > reach + .01f) fail("${who()}, $activity: at ${x(t)} of $reach, ${t - start} s into it")
            }
            advance(end + .0001f)
        }
    }

    /** Somebody stands where the new toy goes, in a room where a single hop is longer than the way out of there. */
    @Test
    fun aNewToyInANarrowRoomPushesNobodyThroughTheWall() {
        var behind = 0
        for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (reach in listOf(30f, 40f, 50f, 60f, 68f)) for (corner in RoomToy.entries.drop(1)) for (seed in 0 until 12) for (side in -1..1) {
            val it = HangoutDirector(species, stage, seed)
            val room = Room.entries[seed % 4]
            it.mind(room, Mood.happy, Daylight.Afternoon)
            it.within(reach)
            // Whoever was here all along stands a whole number of hops from the middle. Whoever came in through a door may stand anywhere.
            it.begin(0f, side * (reach + 190f), .3f)
            if (side != 0) it.advance(it.end + .0001f)
            // Until it happens to be there, which not everybody ever is.
            var legs = 0
            while (legs++ < 60 && it.x(it.end - .001f) <= HangoutDirector.CLEAR * reach) it.advance(it.end + .0001f)
            if (it.x(it.end - .001f) > HangoutDirector.CLEAR * reach) behind++
            it.mind(room, Mood.happy, Daylight.Afternoon, corner)
            it.staysOnTheFloor(12) { "$species $stage with a new $corner" }
        }
        println("$behind stood where the toy went")
        assertTrue("Only $behind stood where the toy went", behind > 2000)
    }

    /** Asked about a moment before its first one, or about a way of no steps at all, it still is somewhere. */
    @Test
    fun whoeverHasNowhereToGoIsStillSomewhere() {
        var standing = 0
        for (species in Species.entries) for (stage in Stage.entries.drop(1)) for (room in Room.entries) for (seed in 0 until 6) {
            val it = HangoutDirector(species, stage, seed)
            it.mind(room, Mood.happy, Daylight.Afternoon)
            it.begin(Hangout.HELLO)
            repeat(12) { _ ->
                if (it.strides == 0) {
                    standing++
                    for (t in listOf(0f, it.start - 1f, it.start, it.start + .01f)) {
                        assertFalse("$species has no way to go", it.travelling(t))
                        assertTrue("$species is at ${it.x(t)}", it.x(t).isFinite() && abs(it.x(t)) <= it.reach + 1f)
                        assertTrue("$species is at depth ${it.depth(t)}", it.depth(t) in 0f..1f)
                    }
                }
                it.advance(it.end + .0001f)
            }
        }
        assertTrue("Only $standing stood still", standing > 100)
    }

    /** Another room while it is still saying hello, which is before its director has begun. */
    @Test
    fun anotherRoomDuringHello() {
        var standing = 0
        for (species in Species.entries) for (seed in 0 until 12) Home(species, seed = seed).apply {
            live(1f)
            if (hangout.director.strides == 0) standing++
            assertTrue("$species at ${hangout.director.x(1f)}", hangout.director.x(1f).isFinite() && hangout.director.depth(1f).isFinite())
            room = Room.entries[1 + seed % 3]
            mind()
            live(12f) {
                assertTrue("$species at ${hangout.x}, ${hangout.y}, ${hangout.size}", hangout.x.isFinite() && hangout.y.isFinite() && hangout.size.isFinite())
                assertTrue("$species has a joint nowhere", hangout.rig.joints.all(Float::isFinite))
            }
            assertTrue("$species is inside by now, at ${hangout.x}", hangout.x in 0f..1098f)
        }
        assertTrue("Only $standing stood still", standing > 10)
    }

    /** However little floor there is, whoever comes in through the door ends up on it, and stays there. */
    @Test
    fun everyDoorLeadsOntoTheFloor() {
        for (species in Species.entries) for (stage in listOf(Stage.baby, Stage.toddler, Stage.big_kid)) for (room in Room.entries) for (corner in RoomToy.entries)
            for (reach in listOf(30f, 40f, 50f, 55f, 60f, 68f, 80f, 120f, 200f)) for (seed in 0 until 8) for (side in listOf(-1f, 1f)) {
                val it = HangoutDirector(species, stage, seed)
                it.mind(room, if (seed % 2 == 0) Mood.hungry else Mood.happy, Daylight.Afternoon, corner)
                it.within(reach)
                it.begin(3f, side * (reach + 190f), .3f)
                fun who() = "$species $stage in the $room with the $corner"
                if (it.strides < 1 || !it.travelling(3f)) fail("${who()} doesn't walk in")
                assertEquals("$species starts outside", side * (reach + 190f), it.x(3f), .01f)
                assertEquals("$species faces the room", -side, it.dir, 0f)
                val there = it.x(it.arrive)
                if (abs(there) > reach + .01f) fail("${who()}, ${it.activity}, goes to $there of $reach")
                val done = it.x(it.end - .0001f)
                if (abs(done) > reach + .01f) fail("${who()}, ${it.activity}, ends at $done of $reach")
                it.advance(it.end + .0001f)
                it.staysOnTheFloor(10, ::who)
            }
    }

    private fun share(what: HangoutActivity, species: Species = Species.panda, room: Room = Room.nursery, mood: Mood = Mood.happy, light: Daylight = Daylight.Afternoon): Float {
        var count = 0
        for (seed in 0 until 8) {
            val it = director(species, seed, room, mood, light)
            var turn = -1
            it.live(60) { if (this.turn != turn) { turn = this.turn; if (activity == what) count++ } }
        }
        return count / 480f
    }

    @Test
    fun whatItLikesDependsOnWhereAndWhoAndHow() {
        fun more(what: HangoutActivity, a: Float, b: Float) = assertTrue("$what: $a and $b", a > b * 1.15f)
        HangoutActivity.SNACK.let {
            more(it, share(it, room = Room.kitchen), share(it, room = Room.nursery))
            more(it, share(it, mood = Mood.hungry), share(it))
        }
        HangoutActivity.LOUNGE_VIBE.let {
            more(it, share(it, mood = Mood.sleepy), share(it, mood = Mood.excited))
            more(it, share(it, light = Daylight.Night), share(it, light = Daylight.Morning))
        }
        HangoutActivity.GROOM_STRETCH.let {
            more(it, share(it, room = Room.bath), share(it, room = Room.backyard))
            more(it, share(it, mood = Mood.messy), share(it))
            more(it, share(it, Species.chinchilla), share(it, Species.bear))
        }
        HangoutActivity.PLAY_TOY.let { more(it, share(it, Species.otter), share(it, Species.bear)) }
        HangoutActivity.WINDOW_WATCH.let { more(it, share(it, mood = Mood.curious), share(it)) }
        HangoutActivity.WANDER.let {
            more(it, share(it, room = Room.backyard), share(it, room = Room.kitchen))
            more(it, share(it, Species.puppy), share(it, Species.snake))
        }
        HangoutActivity.DOODLE_READ.let { more(it, share(it, light = Daylight.Evening), share(it)) }
    }

    @Test
    fun everyKindHasItsOwnWordsAndTheyAreShort() {
        val strolls = mutableSetOf<String>()
        for (species in Species.entries) {
            val words = Hangout(species, Stage.toddler, 1).vocabulary
            for (word in words) assertTrue("$species: $word", word.length in 7..20)
            val said = mutableSetOf<String>()
            for (room in Room.entries) for (light in Daylight.entries) director(species, 3, room, light = light).live(40) { t -> said += caption(t) }
            assertEquals("$species is never at a loss", emptySet<String>(), said - words.toSet())
            val it = director(species)
            while (!it.travelling(it.start)) it.advance(it.end + .001f)
            strolls += it.caption(it.start)
        }
        assertEquals("Each has its own way to get about", 13, strolls.size)
        for (word in listOf("Hopping around", "Slithering about", "Popcorn hopping", "Waddling around")) assertTrue(word in strolls)
        assertTrue("Dust-bath rolling" in Hangout(Species.chinchilla, Stage.baby, 1).vocabulary)
        assertTrue("Hanging upside down" in Hangout(Species.bat, Stage.baby, 1).vocabulary)
        assertTrue("Juggling a pebble" in Hangout(Species.otter, Stage.baby, 1).vocabulary)
        assertTrue("Playing handheld" in Hangout(Species.fox, Stage.baby, 1).vocabulary)
    }

    // -- The same, with somebody in the room ------------------------------------------------------

    private class Home(val species: Species, stage: Stage = Stage.toddler, pose: Pose = Pose.idle, var room: Room = Room.nursery, mood: Mood = Mood.happy, seed: Int = 5) {
        var kid = Portrait(species, Coat.classic, stage, mood, pose)
        val hangout = Hangout(species, stage, seed)
        val impulse = RoomImpulse()
        var t = 0f

        init {
            mind()
            hangout.stage(1098f, 540f, 36f, 99f)
            hangout.settle(0f, impulse)
        }

        fun mind(held: Boolean = false) = hangout.mind(room, Daylight.Afternoon, kid, held)

        fun live(seconds: Float, fps: Float = 30f, each: () -> Unit = {}) {
            val end = t + seconds
            while (t < end) {
                t += 1 / fps
                impulse.settle(t)
                hangout.settle(t, impulse)
                each()
            }
        }
    }

    @Test
    fun anEggStaysWhereItIsAndKeepsItsPawsEmpty() {
        for (species in Species.entries) Home(species, Stage.egg).apply {
            val x = hangout.x
            val seen = mutableSetOf<String>()
            live(150f) {
                assertEquals(x, hangout.x, 0f)
                assertEquals(Prop.NONE, hangout.rig.prop)
                assertEquals(Form.UPRIGHT, hangout.rig.form)
                assertTrue(abs(hangout.rig.x) < 20f)
                seen += hangout.caption
            }
            assertEquals("$species knows four things to do in there", EggPlay.entries.map(HangoutDirector::inside).toSet(), seen)
        }
    }

    /** Warm hands are answered at once and for as long as they're there, with both ends of the egg in the straw. */
    @Test
    fun anEggInSomebodysHandsIsNeverStill() {
        for (species in listOf(Species.fox, Species.bat, Species.snake)) for (pose in listOf(Pose.cuddle, Pose.bounce, Pose.think)) for (start in listOf(0f, .7f, 3.3f)) Home(species, Stage.egg).apply {
            live(.5f)
            // In the middle of a hop, if it does that.
            while (t < 200f && hangout.rig.lift < 18f) live(1 / 30f)
            val hopping = hangout.rig.lift
            assertTrue("It hops: $hopping", hopping > 15f)
            live(start)
            val before = kid
            val last = Rig().apply { copy(hangout.rig) }
            fun smoothly() {
                val rig = hangout.rig
                for (i in 0 until 8) assertTrue("$species $pose: joint $i goes from ${last.joints[i]} to ${rig.joints[i]}", abs(rig.joints[i] - last.joints[i]) < floatArrayOf(4f, 9f, 5f, 1f, .04f, .06f, 1f, .6f)[i])
                last.copy(rig)
            }
            kid = kid.copy(pose = pose, mood = Mood.cozy)
            mind(held = true)
            live(.4f) { smoothly() }
            var left = 0f
            var right = 0f
            var still = 0
            live(7f) {
                val lean = last.lean
                val glow = last.breath
                smoothly()
                assertEquals("$species hangs in the air", 0f, hangout.rig.lift, 0f)
                assertEquals("Snuggling close", hangout.caption)
                assertTrue("It glows", hangout.rig.breath > .36f)
                still = if (abs(hangout.rig.lean - lean) < .01f && abs(hangout.rig.breath - glow) < .002f) still + 1 else 0
                assertTrue("$species has stopped", still < 3)
                left = minOf(left, hangout.rig.lean)
                right = maxOf(right, hangout.rig.lean)
            }
            assertTrue("It leans from $left to $right", left < -4f && right > 4f)
            kid = before
            mind()
            live(1f) { smoothly() }
            assertTrue(hangout.caption in EggPlay.entries.map(HangoutDirector::inside))
            assertTrue("Snuggling close" in hangout.vocabulary)
        }
    }

    /** Nor does one stop because it's bedtime. */
    @Test
    fun anEggRocksThroughTheNight() = Home(Species.fox, Stage.egg, Pose.sleep).run {
        val seen = mutableSetOf<String>()
        live(150f) { seen += hangout.caption }
        assertEquals(EggPlay.entries.map(HangoutDirector::inside).toSet(), seen)
    }

    /** What the server remembers of the last time somebody was here is none of its business any more. */
    @Test
    fun anOldPoseIsForgottenInTheRoom() {
        fun Home.picture(): IntArray {
            val image = android.graphics.Bitmap.createBitmap(366, 180, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(image)
            canvas.scale(1 / 3f, 1 / 3f)
            KinlingArt(kid, dev.dyna.kinling.ui.theme.Storybook).draw(canvas, hangout.rig, hangout.x, hangout.y, hangout.size, t)
            return IntArray(366 * 180).also { image.getPixels(it, 0, 366, 0, 0, 366, 180); image.recycle() }
        }
        val left = sortedMapOf<String, String>()
        for (species in Species.entries) for (stage in listOf(Stage.baby, Stage.toddler, Stage.big_kid)) {
            val idle = Home(species, stage)
            val waving = Home(species, stage, Pose.wave)
            val others = listOf(Pose.peek, Pose.wave, Pose.think, Pose.splash, Pose.cuddle, Pose.bounce).map { it to Home(species, stage, it) }
            for (home in others.map { it.second } + waving) home.live(2f)
            val hello = waving.picture()
            for ((pose, home) in others) if (!hello.contentEquals(home.picture())) left["$species $stage, $pose"] = home.hangout.caption
            idle.live(2f)
            for (home in others.map { it.second }) home.live(2.2f)
            idle.live(2.2f)
            repeat(20) {
                for (home in others.map { it.second } + idle) home.live(3.1f, 10f)
                val now = idle.picture()
                for ((pose, home) in others) if (!now.contentEquals(home.picture())) left["$species $stage, $pose"] = home.hangout.caption
            }
        }
        assertEquals("", left.entries.joinToString("\n") { "${it.key} during ${it.value}" })
    }

    /** Folded down to a line, or on the way there. */
    @Test
    fun evenAWindowWithNoRoomInItHasSomebodyInIt() {
        for (species in listOf(Species.bat, Species.snake, Species.fox)) for ((width, height) in listOf(1098f to 1f, 1098f to 30f, 1098f to 36f / .88f, 1098f to 41f, 2f to 540f, 1f to 1f)) Home(species).apply {
            live(5f)
            hangout.stage(width, height, 36f, 99f)
            live(30f) {
                assertTrue("$species is ${hangout.size} large in $width x $height", hangout.size > 0f && hangout.size.isFinite())
                assertTrue("$species at ${hangout.x}, ${hangout.y}", hangout.x.isFinite() && hangout.y.isFinite() && hangout.half > 0f && hangout.top < hangout.bottom)
                assertTrue("$species has a joint nowhere", hangout.rig.joints.all(Float::isFinite))
            }
            hangout.stage(1098f, 540f, 36f, 99f)
            live(1f)
            assertTrue(hangout.size > .5f)
        }
    }

    @Test
    fun nobodyWalksInItsSleep() {
        for (species in Species.entries) Home(species).apply {
            live(20f)
            kid = kid.copy(pose = Pose.sleep, mood = Mood.sleepy)
            mind()
            live(1f)
            val x = hangout.x
            live(60f) {
                assertEquals("$species", x, hangout.x, 0f)
                assertEquals(HangoutDirector.asleep(species), hangout.caption)
            }
            when (species) {
                Species.bat -> {
                    assertTrue("head down", hangout.rig.roll > 150f)
                    assertTrue("in its own wings", hangout.rig.wrap > .8f)
                    assertEquals(Ground.PERCH, hangout.rig.ground)
                }
                Species.snake -> assertEquals(Form.BASK, hangout.rig.form)
                Species.otter -> {
                    assertEquals(Form.RECLINE, hangout.rig.form)
                    assertEquals(Prop.PEBBLE, hangout.rig.prop)
                }
                Species.fox, Species.kitten, Species.red_panda -> assertEquals(Form.CURL, hangout.rig.form)
                else -> {}
            }
            kid = kid.copy(pose = Pose.idle, mood = Mood.happy)
            mind()
            var woken = false
            live(60f) { if (abs(hangout.x - x) > 20f) woken = true }
            assertTrue("$species gets up again", woken)
        }
    }

    /** After an hour in the same room its own time starts over. Its afternoon doesn't. */
    @Test
    fun anHourLaterNobodySaysHelloAgain() {
        for (species in Species.entries) for (seed in listOf(2, 5)) Home(species, seed = seed).run {
            assertEquals("Saying hello", hangout.caption)
            live(Hangout.HELLO + .5f)
            live(3590f, 10f) { assertNotEquals("$species at $t", "Saying hello", hangout.caption) }
            var start = hangout.director.start
            var x = hangout.x
            var y = hangout.y
            var rewound = -1f
            while (rewound < 0f || t < rewound + 8f) {
                assertTrue("$species never starts over", t < 3800f)
                live(1 / 30f)
                if (hangout.director.start < start) rewound = t
                start = hangout.director.start
                assertNotEquals("$species at $t", "Saying hello", hangout.caption)
                assertTrue("$species jumps from $x to ${hangout.x} at $t", abs(hangout.x - x) < 23f * hangout.size)
                assertTrue("$species jumps from $y to ${hangout.y} at $t", abs(hangout.y - y) < 23f * hangout.size)
                x = hangout.x
                y = hangout.y
            }
        }
    }

    /** Even if it falls asleep in the very moment its time starts over, it does that where it is, and not in the middle of the rug. */
    @Test
    fun whoeverFallsAsleepOnTheHourStaysWhereItIs() {
        val own = Hangout::class.java.getDeclaredField("own").apply { isAccessible = true }
        var aside = 0
        for (species in listOf(Species.fox, Species.bat, Species.snake)) for (seed in 2..5) Home(species, seed = seed).run {
            live(3590f, 10f)
            var start = hangout.director.start
            while (hangout.director.start >= start) {
                assertTrue("$species never starts over", t < 3800f)
                start = hangout.director.start
                live(1 / 30f)
            }
            own.setFloat(hangout, 0f)
            live(.001f, 1000f)
            own.setFloat(hangout, 0f)
            kid = kid.copy(pose = Pose.sleep, mood = Mood.sleepy)
            mind()
            live(1f)
            val x = 549f + hangout.director.x(0f) * 340f / 340f * (hangout.size / HangoutDirector.size(hangout.director.depth(0f)))
            assertEquals("$species has slipped", x, hangout.x, .5f)
            if (abs(x - 549f) > 30f) aside++
            // Nor does it when the window gets another size.
            hangout.stage(1099f, 540f, 36f, 99f)
            live(.1f)
            assertEquals("$species has slipped with its window", x, hangout.x, 2f)
        }
        assertTrue("Everybody was in the middle anyway", aside > 3)
    }

    /** Petted in the middle of something, it answers where it is, and then it goes on with that. */
    @Test
    fun whoeverIsPettedStaysAndGoesOnAfterwards() {
        for (species in Species.entries) {
            val home = Home(species)
            val undisturbed = Home(species)
            for (moment in listOf(6f, 9.3f, 14f, 17f)) {
                home.live(moment)
                undisturbed.live(moment)
                val x = home.hangout.x
                val before = home.kid
                home.kid = before.copy(pose = Pose.cuddle, mood = Mood.cozy)
                home.mind(held = true)
                home.live(1.5f) { assertEquals("$species", x, home.hangout.x, .01f) }
                assertEquals("Cuddling up", home.hangout.caption)
                home.kid = before
                home.mind()
                home.live(.1f)
                undisturbed.live(.1f)
                assertEquals(undisturbed.hangout.caption, home.hangout.caption)
                assertEquals("$species goes on", undisturbed.hangout.x, home.hangout.x, 14f)
            }
        }
    }

    @Test
    fun batsNeverWalkAndSnakesNeverStandUp() {
        for (room in Room.entries) {
            Home(Species.bat, room = room).apply {
                live(4f)
                live(400f) {
                    val rig = hangout.rig
                    // In the air, or hanging from something.
                    if (hangout.director.travelling(t)) assertTrue("${hangout.caption} at ${rig.lift}", rig.lift > 15f)
                    assertEquals(Form.UPRIGHT, rig.form)
                }
            }
            Home(Species.snake, room = room).apply {
                live(4f)
                live(400f) {
                    if (hangout.director.travelling(t) && t - hangout.director.start > .6f) assertEquals(Form.SLITHER, hangout.rig.form)
                }
            }
        }
    }

    @Test
    fun anotherRoomIsEnteredThroughTheDoor() {
        for (species in Species.entries) Home(species).apply {
            live(12f)
            room = Room.backyard
            mind()
            live(1 / 30f)
            val x = hangout.x
            assertTrue("$species starts outside, at $x", x < 0f || x > 1098f)
            live(9f)
            assertTrue("$species is there by now, at ${hangout.x}", hangout.x in 100f..1000f)
        }
    }

    /** Somebody rattles at the window: it looks that way, and has something to say about it in its own way. */
    @Test
    fun itTurnsToWhateverMoves() {
        for (species in Species.entries) for (side in listOf(-1f, 1f)) {
            val home = Home(species)
            val undisturbed = Home(species)
            home.live(1f)
            undisturbed.live(1f)
            home.impulse.tap(RoomProp.WINDOW, 300f + side * 200f, 60f)
            home.live(.9f)
            assertTrue("$species looks ${home.hangout.rig.lookX} for $side", home.hangout.rig.lookX * side > .3f)
            assertTrue("$species looks up", home.hangout.rig.lookY < 0f)
            home.live(3f)
            undisturbed.live(3.9f)
            assertEquals("$species has seen it", undisturbed.hangout.rig.lookX, home.hangout.rig.lookX, .15f)
        }
    }

    /** A tap on what stands in the corner, which is down there on the right. */
    @Test
    fun itLooksAtTheCorner() {
        for (species in Species.entries) for (toy in RoomToy.entries.drop(1)) {
            val home = Home(species)
            home.live(1f)
            home.impulse.tap(toy.prop!!)
            home.live(.9f)
            assertTrue("$species looks ${home.hangout.rig.lookX} across to the $toy", home.hangout.rig.lookX > .2f)
            assertTrue("$species looks ${home.hangout.rig.lookY} down to the $toy", home.hangout.rig.lookY > .1f)
        }
    }

    /** A bat that hangs by its feet has its own left and right. Whoever taps something only knows those of the picture. */
    @Test
    fun aHangingBatTurnsToWhateverMoves() {
        var asked = 0
        for (stage in listOf(Stage.baby, Stage.toddler, Stage.big_kid)) for (what in listOf(HangoutActivity.PLAY_GAME, HangoutActivity.DOODLE_READ, HangoutActivity.SNACK, HangoutActivity.LOUNGE_VIBE))
            for (side in listOf(-1f, 1f)) for (high in listOf(-1f, 1f)) for (near in listOf(1f, .35f)) Home(Species.bat, stage).apply {
                live(4f)
                fun hangs() = hangout.director.activity == what && !hangout.director.travelling(t) && hangout.rig.roll == 180f && hangout.director.end - t > 2f && hangout.rig.lids < .9f
                while (t < 900f && !hangs()) live(1 / 30f)
                if (!hangs()) return@apply
                asked++
                // Head down, its eyes are where its chin used to be, and everything else in the room is around those.
                val chin = when (stage) { Stage.baby -> 184f; Stage.toddler -> 157f; else -> 128f }
                val x = hangout.middle
                val y = hangout.y + (360f - chin - 304f - hangout.rig.lift) * hangout.size
                val zoom = RoomArt.zoom(1098f, 540f)
                impulse.tap(RoomProp.WINDOW, 300f + (x + side * 130f * near * hangout.size - 549f) / zoom, 225f + (y + high * 110f * near * hangout.size - 270f) / zoom)
                live(.9f)
                val rig = hangout.rig
                val who = "A $stage bat in the middle of $what, tapped $side, $high"
                assertEquals(who, 180f, rig.roll, 0f)
                // Upside down, so whatever goes to its own left goes to our right.
                assertTrue("$who, turns its face by ${-rig.yaw}", -rig.yaw * side > 5f)
                assertTrue("$who, looks ${-rig.lookX} across", -rig.lookX * side > .2f)
                assertTrue("$who, looks ${-rig.lookY} down", -rig.lookY * high > .15f)
            }
        assertTrue("Only $asked were hanging about", asked > 60)
    }

    /** A finger finds the kid wherever it is, and the room everywhere else. */
    @Test
    fun aFingerFollowsTheKid() {
        for (species in Species.entries) Home(species).apply {
            live(4f)
            var near = 1e9f
            var far = -1e9f
            live(300f) {
                assertTrue(hangout.half in 20f..200f)
                assertTrue("$species from ${hangout.top} to ${hangout.bottom}", hangout.bottom - hangout.top > 80f)
                assertTrue("$species is in the picture", hangout.bottom < 540f && hangout.top > -60f)
                near = minOf(near, hangout.middle)
                far = maxOf(far, hangout.middle)
            }
            assertTrue("$species goes from $near to $far", far - near > 350f)
        }
    }

    private fun turn(a: Float, b: Float) = a - b - 360f * ((a - b) / 360f).roundToInt()

    /**
     * A tap [before] the end of what it does at the window, or of a round of that, and perhaps another one [again] after
     * it. It looks round, and from there straight to whatever is next, which is never by way of the back of its head.
     */
    private fun startled(species: Species, seed: Int, before: Float, side: Float, round: Boolean, again: Float = 0f): Boolean {
        val home = Home(species, seed = seed)
        val calm = Home(species, seed = seed)
        fun both(seconds: Float) {
            home.live(seconds, 60f)
            calm.live(seconds, 60f)
        }
        val it = calm.hangout.director
        both(4f)
        while (calm.t < 400f && !(it.activity == HangoutActivity.WINDOW_WATCH && !it.travelling(calm.t) && (if (round) it.loop(calm.t) == 0 && it.cycle * (1 - it.along(calm.t)) <= before else it.end - calm.t <= before))) both(1 / 60f)
        if (calm.t >= 400f) return false
        val who = "$species, tapped $before before the end of ${if (round) "a round" else "it"} on side $side${if (again > 0f) " and again after $again" else ""}"
        val from = home.t
        var tapped = false
        home.impulse.tap(RoomProp.WINDOW, if (side < 0) -700f else 1300f, 60f)
        var last = home.hangout.rig.yaw
        var wound = 0f
        var far = 0f
        while (home.t < from + again + 2.9f) {
            if (again > 0f && !tapped && home.t >= from + again) {
                tapped = true
                home.impulse.tap(RoomProp.WINDOW, if (side < 0) 1300f else -700f, 60f)
            }
            both(1 / 60f)
            val yaw = home.hangout.rig.yaw
            val step = turn(yaw, last)
            assertTrue("$who: from $last to $yaw at once, ${home.t - from} later", abs(step) < 34f)
            last = yaw
            val age = home.impulse.lastAge
            // For as long as it looks, and on its way back from there.
            if (age in .25f..1.5f) {
                wound = 0f
                assertTrue("$who shows $yaw while it looks", abs(yaw) < 40f)
            } else if (age in 1.5f..2.25f) {
                // Over one shoulder and on to the far side of straight ahead at the window, but never a full circle.
                wound += step
                far = maxOf(far, abs(wound))
            }
            if (abs(calm.hangout.rig.yaw) < 60f && (age > .25f || age < 0f)) assertTrue("$who turns its back at $yaw, ${home.t - from} later, when it would be at ${calm.hangout.rig.yaw}", abs(yaw) <= 90f)
        }
        assertTrue("$who goes round by $far", far <= 25f + 192f + 2f)
        assertEquals("$who goes on", 0f, turn(home.hangout.rig.yaw, calm.hangout.rig.yaw), 1f)
        return true
    }

    /** Called from the window at the very end of it, somebody looks round and walks off. It doesn't turn its head all the way round for that. */
    @Test
    fun nobodyTurnsItsHeadAllTheWayRound() {
        var turned = 0
        for (species in listOf(Species.fox, Species.kitten, Species.snake, Species.bat)) for (seed in 0 until 5) for (side in listOf(-1f, 1f))
            for (before in listOf(.03f, .2f, .5f, 1.1f, 1.4f, 1.6f, 1.8f, 2f, 2.15f)) if (startled(species, seed, before, side, false)) turned++
        assertTrue("Only $turned were at the window", turned > 200)
    }

    /** The next round begins over the other shoulder, and somebody may well tap twice meanwhile. */
    @Test
    fun aSecondTapDoesNotWindItUp() {
        var turned = 0
        for (species in listOf(Species.fox, Species.snake)) for (seed in 0 until 2) for (side in listOf(-1f, 1f)) for (again in listOf(0f, .1f, .6f, 1.3f, 1.7f, 2f))
            for (before in List(13) { .05f + it * .3f }) if (startled(species, seed, before, side, true, again)) turned++
        assertTrue("Only $turned were at the window", turned > 300)
    }

    /** Lives on for [seconds], and is never anywhere else all of a sudden, nor outside once it [came] in. */
    private fun Home.walks(seconds: Float, what: String, came: Boolean = true) {
        var x = hangout.x
        var middle = hangout.middle
        live(seconds, 60f) {
            // Nobody in a hurry does more than this in a sixtieth of a second, large as it is.
            assertTrue("$species jumps from $x to ${hangout.x} $what", abs(hangout.x - x) < 16f * hangout.size)
            assertTrue("$species is suddenly at ${hangout.middle}, after $middle, $what", abs(hangout.middle - middle) < 30f * hangout.size)
            if (came) assertTrue("$species is at ${hangout.x} $what", abs(hangout.x - 549f) <= (hangout.director.reach + 2f) * UNIT)
            x = hangout.x
            middle = hangout.middle
        }
    }

    /** Taken along into another room while it is being petted or fed, it is there already, and it stays when that is over. */
    @Test
    fun whoeverIsTakenAlongStaysInTheRoom() {
        for (species in Species.entries) for (moment in listOf(1f, 6f, 9.3f, 14f)) for ((pose, lasts) in listOf(Pose.cuddle to 1.45f, Pose.eat to 4.6f)) Home(species).apply {
            live(moment, 60f)
            val before = kid
            kid = before.copy(pose = pose)
            mind(held = true)
            walks(.5f, "being held")
            val x = hangout.x
            room = Room.kitchen
            mind(held = true)
            walks(lasts - .5f, "in somebody's arms")
            assertEquals("$species stays where it was", x, hangout.x, .01f)
            kid = before
            mind()
            walks(8f, "on its own again after $lasts")
        }
    }

    /** And so does whoever is petted, or falls asleep, before it is all the way through the door. */
    @Test
    fun whoeverIsPettedInTheDoorComesIn() {
        for (species in Species.entries) for (entered in listOf(0f, .1f, .25f, .5f)) for (pose in listOf(Pose.cuddle, Pose.sleep)) for (lasts in listOf(.1f, 1.45f)) Home(species).apply {
            live(12f)
            room = Room.backyard
            mind()
            live(1 / 60f, 60f)
            walks(entered, "coming in", false)
            val outside = abs(hangout.x - 549f) > hangout.director.reach * UNIT
            val before = kid
            kid = before.copy(pose = pose)
            mind(held = pose != Pose.sleep)
            walks(lasts, "in the door during $pose", false)
            kid = before
            mind()
            walks(1f, "right after $pose", false)
            walks(8f, "long after $pose")
            if (entered == 0f) assertTrue("$species was outside", outside)
        }
    }

    /** Between one thing and the next, and from one round to the next, nothing ever jumps. */
    @Test
    fun everyJointMovesSmoothly() = smoothly(1f) {}

    /** Nor does it when somebody rattles at things all the while, whatever that interrupts and whatever comes next. */
    @Test
    fun everyJointMovesSmoothlyWithNoiseAllAround() {
        var next = 1f
        // A jump and a start of surprise may fall into the same moment.
        smoothly(1.3f) {
            if (t < 1f) next = 1f
            if (t >= next) {
                // The last one is over by then.
                next = t + 2.6f
                impulse.tap(RoomProp.WINDOW, if ((t / 2.6f).toInt() % 2 == 0) -700f else 1300f, 60f)
            }
        }
    }

    /** Lives a while in two rooms, with [each] frame looked after by somebody, and looks at every joint. [slack] is how much more than usual it may move, and a tail may wag for two reasons at once. */
    private fun smoothly(slack: Float, each: Home.() -> Unit) {
        val rough = StringBuilder()
        for (species in Species.entries) {
            val worst = FloatArray(Rig.SIZE)
            val at = arrayOfNulls<String>(Rig.SIZE)
            for (room in listOf(Room.nursery, Room.backyard)) Home(species, room = room, seed = 11 + room.ordinal).apply {
                val last = Rig()
                last.copy(hangout.rig)
                live(260f, 60f) {
                    each()
                    val rig = hangout.rig
                    if (rig.form == last.form && rig.form != Form.UPRIGHT) assertEquals("A $species turns round on the spot", last.way, rig.way, 0f)
                    if (rig.form == last.form) for (i in 0 until Rig.SIZE) {
                        // Things come and go where nobody sees them, which is when they have no size.
                        if (i in PROP && (rig.prop == Prop.NONE || rig.prop != last.prop || minOf(rig.propSize, last.propSize) < .15f)) continue
                        // A paw is only where its place is for as much as it reaches for it.
                        val turned = if (i == 35 || i == 36 || i == 38 || i == 39) abs(rig.joints[i] * rig.joints[if (i < 37) 34 else 37] - last.joints[i] * last.joints[if (i < 37) 34 else 37])
                            else abs(rig.joints[i] - last.joints[i])
                        // All the way round is where it was.
                        val step = if (i == 3 || i == 11 || i == 47) abs(turned - 360f * (turned / 360f).roundToInt()) else turned
                        if (step > worst[i]) {
                            worst[i] = step
                            at[i] = "${hangout.caption} u=${hangout.director.along(t)}"
                        }
                    }
                    last.copy(rig)
                }
            }
            for (i in LIMITS.indices) if (worst[i] > slack * (if (i == 23 && slack > 1f) 1.3f else 1f) * LIMITS[i]) rough.append("$species joint $i moves ${worst[i]} at once, ${at[i]}\n")
        }
        assertEquals("", rough.toString())
    }

    private companion object {
        val PROP = 45..48
        /** One of the portrait's units in a room of 1098 by 540 with 36 of air. */
        const val UNIT = (.88f * 540f - 36f) / 340f

        /** The most a joint may move in a sixtieth of a second, in the order of the rig. */
        val LIMITS = floatArrayOf(
            14f, 16f, 8f, 26f, .09f, .12f, .14f, 9f,
            9f, 9f, 9f, 26f, .5f, .5f, 1.1f, 1.1f, .5f, .5f, .6f, .5f, 9f,
            20f, 20f, 20f, .4f, .5f, 2f,
            16f, 16f, 30f, 16f, 16f, 30f, 1.1f,
            .4f, 22f, 22f, .4f, 22f, 22f, 20f, 20f,
            .5f, 40f, .4f, 30f, 30f, 50f, 1.1f, .5f, .4f, .3f, .4f, 6f, .3f,
        )
    }
}
