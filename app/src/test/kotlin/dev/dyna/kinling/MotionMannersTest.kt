package dev.dyna.kinling

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** What may never be in front of what: nothing before a face, no arms on a back, no scarf on a blanket, and nobody cut off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionMannersTest : TidyLooper() {
    private val hatched = Stage.entries.drop(1)
    private val moments = List(40) { it / 40f }

    /** One kid in a picture of its own, which can be painted twice with only one thing changed in between. */
    private class Sitter(val species: Species, val stage: Stage, gear: Accessory = Accessory.none) {
        val motion = SpeciesMotion(species, stage)
        val rig = Rig()
        private val art = KinlingArt(Portrait(species, Coat.classic, stage, Mood.happy, Pose.idle, gear), Storybook)
        val scale = when (stage) { Stage.baby -> 1.1f; Stage.big_kid -> .84f; Stage.little_kid -> .94f; else -> 1f }
        val chin = when (stage) { Stage.baby -> 184f; Stage.toddler -> 157f; Stage.little_kid -> 145f; else -> 128f }
        val neck = chin + 52f * scale
        val drop get() = if (species == Species.snake) 0f else .15f * (304f - neck) * rig.sit
        val who = "$species $stage"

        fun act(t: Float, deed: SpeciesMotion.(Rig) -> Unit) = apply {
            motion.fresh(rig, Mood.happy, t)
            motion.deed(rig)
        }

        /** One unit to a pixel, with [EDGE] around a picture 340 wide. */
        fun paint(t: Float): IntArray {
            val image = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            art.draw(Canvas(image), rig, MID, EDGE + 304f, 1f, t)
            return IntArray(SIZE * SIZE).also { image.getPixels(it, 0, SIZE, 0, 0, SIZE, SIZE); image.recycle() }
        }

        /** Which pixels are different once [change] has been made. */
        fun without(t: Float, change: Rig.() -> Unit): BooleanArray {
            val before = paint(t)
            val kept = Rig().apply { copy(rig) }
            rig.change()
            val after = paint(t)
            rig.copy(kept)
            return BooleanArray(before.size) { before[it] != after[it] }
        }

        /** Where a place on its head ends up, [x] and [y] from the middle of it, for whoever stands on its feet. */
        fun onHead(x: Float, y: Float): PointF {
            val a = rig.tilt * RAD
            val hx = scale * x
            val hy = scale * y
            return onBody(rig.headX + hx * cos(a) - hy * sin(a), chin + drop + rig.headY + hx * sin(a) + hy * cos(a))
        }

        fun onBody(x: Float, y: Float): PointF {
            check(rig.roll == 0f)
            val a = rig.lean * RAD
            val bx = x * rig.wide
            val by = (y - 304f) * rig.tall
            return PointF(MID + rig.x + bx * cos(a) - by * sin(a), EDGE + 304f - rig.lift + bx * sin(a) + by * cos(a))
        }

        /** The same the other way: where on its head something from the neck down is. Without the scale of the stage. */
        fun fromNeck(x: Float, y: Float): PointF {
            val dx = (x - rig.headX) / scale
            val dy = (y + 52f * scale - rig.headY) / scale
            val a = -rig.tilt * RAD
            return PointF(dx * cos(a) - dy * sin(a), dx * sin(a) + dy * cos(a))
        }

        /** The same for whoever may be upside down, or halfway there. */
        fun onTurned(x: Float, y: Float): PointF {
            fun turn(p: PointF, a: Float) = PointF(p.x * cos(a) - p.y * sin(a), p.x * sin(a) + p.y * cos(a))
            val lean = turn(PointF(x, y - 304f), rig.lean * RAD)
            val p = turn(PointF(lean.x, lean.y + 304f - 180f), rig.roll * RAD)
            return PointF(MID + rig.x + p.x * rig.wide, EDGE + 304f - rig.lift + (p.y + 180f - 304f) * rig.tall)
        }

        /** The same for a place on its face, which follows its eyes a little. */
        fun onFace(x: Float, y: Float): PointF {
            val a = rig.tilt * RAD
            val hx = scale * x
            val hy = scale * (y + (if (rig.lookY > 0f) 6.5f else 4f) * rig.lookY)
            return onTurned(rig.headX + hx * cos(a) - hy * sin(a), chin + drop + rig.headY + hx * sin(a) + hy * cos(a))
        }

        fun eye(side: Int): PointF {
            val turned = sin(rig.yaw * RAD) * (62f + 40f * ease((abs(rig.yaw) - 24f) / 50f))
            val frog = species == Species.froglet
            return onHead(turned + side * (if (frog) 56f else if (species == Species.snake) 43f else 40f) * cos(rig.yaw * RAD), if (frog) -39f else 9f)
        }

        fun nose(): PointF = onHead(1.14f * sin(rig.yaw * RAD) * 62f, 29f)
    }

    private fun BooleanArray.near(p: PointF, radius: Float): Int {
        var n = 0
        for (y in (p.y - radius).toInt()..(p.y + radius).toInt()) for (x in (p.x - radius).toInt()..(p.x + radius).toInt())
            if (hypot(x - p.x, y - p.y) <= radius && this[y * SIZE + x]) n++
        return n
    }

    // -- From behind ------------------------------------------------------------------------------

    /** Whoever looks out of the window has its arms in front, which is the far side of it. */
    @Test
    fun nobodyHasArmsOnItsBack() {
        for (species in Species.entries - Species.snake) for (stage in hatched) {
            val kid = Sitter(species, stage)
            var turned = 0
            for (u in moments) {
                kid.act(u) { watch(it, u, 0, u, false) }
                if (abs(kid.rig.yaw) <= 90f) continue
                turned++
                val moved = kid.without(u) { arms(1f, 0f, 60f) }
                for (x in -24..24 step 6) for (y in listOf(-40f, 0f, 25f, .5f * (304f - kid.neck))) {
                    val p = kid.onBody(x.toFloat(), kid.neck + y)
                    assertEquals("${kid.who} has an arm on its back at $u", 0, moved.near(p, 2f))
                }
            }
            assertTrue(turned > 10)
        }
    }

    /** Coils have a back as well: no belly, no buttons and no pocket on it, and whatever is carried there can be seen. */
    @Test
    fun aSnakeAtTheWindowShowsItsBack() {
        val front = with(Storybook.paints) { setOf(P.milk, P.lemon, P.coral, sky.toArgb(), butter.toArgb()) }
        for (stage in hatched - Stage.baby) for (gear in listOf(Accessory.none, Accessory.tiny_overalls)) {
            val kid = Sitter(Species.snake, stage, gear)
            /** Everything below its chin that only its front has. */
            fun seen(u: Float): Int {
                kid.act(u) { watch(it, u, 0, u, false); it.aura = 0f; it.fizzes = 0f }
                val all = kid.paint(u)
                val chin = kid.onHead(0f, 78f).y.toInt()
                return (chin * SIZE until all.size).count { all[it] in front }
            }
            var turned = 0
            for (u in moments) {
                val n = seen(u)
                if (abs(kid.rig.yaw) > 90f) {
                    turned++
                    assertEquals("${kid.who} in $gear wears its front on its back at $u", 0, n)
                } else if (abs(kid.rig.yaw) < 60f) assertTrue("${kid.who} in $gear has lost its front at $u: $n", n > 300)
            }
            assertTrue(turned > 10)
        }
        for (stage in hatched - Stage.baby) {
            val bare = Sitter(Species.snake, stage)
            val dressed = Sitter(Species.snake, stage, Accessory.explorer_pack)
            /** How much of its pack there is, and how far from the middle of its back. */
            fun pack(u: Float): Pair<Int, Float> {
                for (kid in listOf(bare, dressed)) kid.act(u) { watch(it, u, 0, u, false) }
                val a = bare.paint(u)
                val b = dressed.paint(u)
                val worn = b.indices.filter { a[it] != b[it] }
                return worn.size to worn.map { it % SIZE - MID }.average().toFloat()
            }
            val (area, middle) = pack(.2f)
            assertTrue("${dressed.who} carries its pack $middle from the middle", abs(middle) < 8f)
            assertTrue("${dressed.who} shows $area of it", area > 3000)
            assertTrue("${dressed.who} has it behind it from the front", pack(.76f).second < -35f)
        }
    }

    // -- Wings and scarves ------------------------------------------------------------------------

    /** Whatever a penguin wears on its belly is cut to the penguin: nothing ahead of its chest, and nothing missing at its tail. */
    @Test
    fun aSlidingPenguinFitsIntoItsClothes() {
        val paints = Storybook.paints
        val denim = setOf(P.denim)
        val cloth = setOf(paints.sky.toArgb(), paints.sage.toArgb(), P.grass, P.denim)
        /** Everything inside of its outline, or [more] than that, or less. */
        fun body(stage: Stage, way: Float, more: Float): BooleanArray {
            val grow = if (stage == Stage.baby) .82f else 1f
            val path = Path(outline(SEAL)).apply { transform(Matrix().apply { setScale(way * grow, grow, 0f, 304f); postTranslate(MID, EDGE) }) }
            val image = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(image)
            canvas.drawPath(path, Paint().apply { color = P.icing })
            canvas.drawPath(path, Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 2 * abs(more)
                color = P.icing
                if (more < 0f) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            })
            val all = IntArray(SIZE * SIZE).also { image.getPixels(it, 0, SIZE, 0, 0, SIZE, SIZE); image.recycle() }
            return BooleanArray(all.size) { all[it] != 0 }
        }
        for (stage in hatched) for (way in listOf(-1f, 1f)) for (gear in listOf(Accessory.none, Accessory.tiny_overalls)) {
            val kid = Sitter(Species.penguin, stage, gear).act(1f) {
                quirk(it, .45f, way, 1f)
                it.x = 0f
                it.lift = 0f
                it.lean = 0f
                it.wide = 1f
                it.tall = 1f
                it.fizzes = 0f
                it.aura = 0f
            }
            assertEquals(Form.GLIDE, kid.rig.form)
            val all = kid.paint(1f)
            val who = "${kid.who} in $gear going $way"
            val around = body(stage, way, 1f)
            val outside = all.indices.filter { all[it] in cloth && !around[it] }
            assertEquals("$who wears some of it outside of itself, ${outside.maxOfOrNull { abs(it % SIZE - MID) }} from the middle", 0, outside.size)
            // A toddler and up are only dressed as far as their chest, unless there are trousers.
            if (stage != Stage.baby && gear == Accessory.none) {
                if (stage != Stage.toddler) assertTrue("$who has lost its shirt", all.count { it in cloth } > 300)
                continue
            }
            val within = body(stage, way, -4f)
            val grow = if (stage == Stage.baby) .82f else 1f
            // Behind the star on the blanket.
            val rear = all.indices.filter { within[it] && (it % SIZE - MID) * way < -94f * grow }
            assertTrue(rear.size > 500)
            val bare = rear.count { all[it] !in if (gear == Accessory.none) cloth else denim }
            assertEquals("$who is bare at its tail", 0, bare)
        }
    }

    @Test
    fun foldedWingsCoverWhatIsWorn() {
        for (stage in hatched) {
            val bare = Sitter(Species.bat, stage)
            for (gear in listOf(Accessory.cozy_scarf, Accessory.explorer_pack)) {
                val dressed = Sitter(Species.bat, stage, gear)
                for (kid in listOf(bare, dressed)) kid.act(1f) { sleep(it, 1f); it.lean = 0f }
                val a = bare.paint(1f)
                val b = dressed.paint(1f)
                // Head down, so a place on the body is as far below the middle as it was above.
                for (x in -44..44 step 4) for (k in 2..9) {
                    val y = mix(dressed.neck, 304f, .12f + k * .07f)
                    val at = (EDGE + 2 * 180f - y - dressed.rig.lift).toInt() * SIZE + (MID - x).toInt()
                    if (at !in a.indices) continue
                    val coral = b[at] == P.coral || b[at] == P.caramel
                    assertFalse("${dressed.who} wears its $gear on its wings at $x, $y", coral && a[at] != b[at])
                }
            }
        }
    }

    /** Wings in front of its chest or wings behind its back. And whoever has them in front has no hands to show. */
    private fun twoWingsAndTwoHands(kid: Sitter, t: Float, what: String): Boolean {
        val open = kid.without(t) { flap += 24f }.count { it } > 0
        val chest = kid.without(t) { wrap = 0f }
        var blanket = 0
        // Around whatever is being held, and above and below it.
        for (x in listOf(-34f, 0f, 34f)) for (k in listOf(.2f, .5f, .8f)) blanket += chest.near(kid.onTurned(x, kid.neck + k * (304f - kid.neck)), 5f)
        val hands = kid.without(t) { arms(0f, 0f, 0f); prop = Prop.NONE }.count { it } > 0
        assertTrue("${kid.who} has ${if (open) 4 else 0} wings $what", open != blanket > 0)
        assertFalse("${kid.who} has hands outside its blanket $what", blanket > 0 && hands)
        return open
    }

    @Test
    fun aBatHasTwoWingsWhileItCuddles() {
        for (stage in hatched) for (gear in listOf(Accessory.none, Accessory.cozy_scarf, Accessory.explorer_pack)) {
            val kid = Sitter(Species.bat, stage, gear)
            var least = 1e9f
            var most = -1e9f
            for (t in List(27) { it * .1f }) {
                kid.act(t) { pose(it, Pose.cuddle, Mood.happy, t) }
                assertEquals(Prop.HEART, kid.rig.prop)
                assertTrue("${kid.who} holds on with its hands at $t", twoWingsAndTwoHands(kid, t, "at $t of a cuddle"))
                least = min(least, kid.rig.flap)
                most = max(most, kid.rig.flap)
            }
            assertTrue("${kid.who} hugs with its wings as well: $least to $most", most - least > 10f)
        }
    }

    /** Wings that are a blanket carry nobody, and wings that hold somebody don't beat. Unless it hangs, such a bat stands on its feet. */
    @Test
    fun aBatOnlyFliesWithItsWings() {
        for (stage in hatched) for (gear in listOf(Accessory.none, Accessory.explorer_pack)) for (pose in Pose.entries) {
            val kid = Portrait(Species.bat, Coat.classic, stage, Mood.happy, pose, gear)
            val art = KinlingArt(kid, Storybook)
            val image = Bitmap.createBitmap(170, 170, Bitmap.Config.ARGB_8888)
            fun grounded(rig: Rig, what: String) {
                if (rig.wrapped && rig.ground != Ground.PERCH) assertEquals("A $stage bat is in the air in its own blanket $what", 0f, rig.lift, 0f)
            }
            val own = Rig()
            /** The same hug as anywhere else, and not a wingbeat more. */
            fun hugs(rig: Rig, t: Float, what: String) {
                SpeciesMotion(Species.bat, stage).pose(own, Pose.cuddle, Mood.happy, t)
                assertTrue(own.wing in .7f.. .9f)
                assertEquals("A $stage bat lets go $what", own.wing, rig.wing, .001f)
                assertEquals("A $stage bat beats its wings $what", own.flap, rig.flap, .01f)
                assertEquals("A $stage bat takes off $what", 0f, rig.lift, 0f)
            }
            art.signature(Canvas(image), 170f, 170f)
            grounded(art.rig, "in a still picture as $pose")
            if (pose == Pose.peek) assertTrue(art.rig.wrapped)
            if (pose == Pose.cuddle) hugs(art.rig, .62f, "in a still picture")
            for (act in Act.entries) for (i in 0..40) {
                val t = .05f + i * .17f
                art.draw(Canvas(image), 170f, 170f, t, act = act)
                grounded(art.rig, "at $t of $act as $pose")
            }
            image.recycle()
            // And in a room, where somebody asks for it, and where something rattles meanwhile.
            val hangout = Hangout(Species.bat, stage, 5)
            val noise = RoomImpulse()
            hangout.mind(Room.nursery, Daylight.Afternoon, kid, true)
            hangout.stage(1098f, 540f, 36f, 99f)
            for (i in 0..120) {
                val t = i / 30f
                if (i == 90) noise.tap(RoomProp.WINDOW)
                noise.settle(t)
                hangout.settle(t, noise)
                grounded(hangout.rig, "at $t in the nursery as $pose")
                if (pose == Pose.cuddle && i in 1..89) hugs(hangout.rig, t, "at $t in the nursery")
            }
            if (pose == Pose.peek) assertTrue(hangout.rig.wrapped)
        }
    }

    /** Out of the blanket and back into it, from and to whatever else a bat does. */
    @Test
    fun aBatHasTwoWingsOnTheWayToTheNextThing() {
        val wrapped = listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>("lounge" to { lounge(it, .3f, 0, 1.3f) }, "sleep" to { sleep(it, 1.3f) }, "peek" to { peek(it, 1.3f) })
        val open = listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>(
            "walk" to { walk(it, 1.3f, 1f, 1.3f) }, "cuddle" to { pose(it, Pose.cuddle, Mood.happy, 1.3f) },
            "rest" to { rest(it, Mood.happy, 1.3f) }, "game" to { game(it, .3f, 0, 1.3f) },
            "read" to { read(it, .3f, 0, 1.3f) }, "doodle" to { doodle(it, .5f, 1.3f) },
        )
        for (stage in hatched) for (gear in listOf(Accessory.none, Accessory.cozy_scarf, Accessory.explorer_pack)) for (a in wrapped) for (b in open) for ((from, to) in listOf(a to b, b to a)) {
            val before = Sitter(Species.bat, stage, gear).act(1.3f, from.second).rig
            val kid = Sitter(Species.bat, stage, gear)
            var changes = 0
            var was: Boolean? = null
            for (part in listOf(0f, .2f, .3f, .4f, .49f, .5f, .51f, .6f, .7f, .8f, 1f)) {
                kid.act(1.3f, to.second)
                kid.rig.mix(before, part)
                val now = twoWingsAndTwoHands(kid, 1.3f, "$part of the way from ${from.first} to ${to.first}")
                if (was != null && was != now) changes++
                was = now
            }
            assertEquals("${kid.who} changes its mind between ${from.first} and ${to.first}", 1, changes)
        }
    }

    /** Whatever a bat does upside down it does between its chin and its feet, and those hold on to the perch. */
    @Test
    fun aHangingBatHoldsOnWithItsFeet() {
        val deeds = listOf<Triple<String, Float, SpeciesMotion.(Rig, Float) -> Unit>>(
            Triple("game", 32f) { r, u -> game(r, u, 0, u * 3.2f) },
            Triple("read", 41f) { r, u -> read(r, u, 0, u * 4.1f) },
            Triple("doodle", 42f) { r, u -> doodle(r, u, u * 4.1f) },
        )
        val worst = sortedMapOf<String, Int>()
        for (stage in hatched) for ((name, down, deed) in deeds) for (u in moments) {
            val kid = Sitter(Species.bat, stage).act(u) { deed(it, u) }
            val rig = kid.rig
            val t = u * 4
            assertEquals("${kid.who} sits down in the air during $name", 0f, rig.sit, 0f)
            assertEquals(Ground.PERCH, rig.ground)
            rig.lean = 0f
            // The bar is 14 thick around y = 21, and has a rim.
            val end = kid.onTurned(0f, kid.neck + rig.propY + down * rig.propSize).y - EDGE
            assertTrue("${kid.who} holds its $name into the perch at $u: $end", end > 30f)
            // And the other end of it stays at or below the chin, which is lower for a mouth that stands open.
            val chin = kid.onFace(0f, if (rig.mouth > .08f) 41f + 14f * rig.mouth else 46f).y
            val start = kid.onTurned(0f, kid.neck + rig.propY - down * rig.propSize).y
            assertTrue("${kid.who} eats its $name at $u: $start, and its chin is at $chin", start < chin + 3f)
            val taken = kid.without(t) { arms(0f, 0f, 0f); prop = Prop.NONE }
            val long = (304f - kid.neck) / 100f
            for (side in -1..1 step 2) {
                val foot = if (stage == Stage.baby) kid.onTurned(side * 25f, 300f) else kid.onTurned(side * (if (stage == Stage.toddler) 41f else 37f), kid.neck + 92f * long)
                worst.merge("${kid.who} hides its feet behind its $name", taken.near(foot, 7f), ::max)
                // A screen throws some light on a face, and nothing else.
                if (name != "game") worst.merge("${kid.who} has its $name in its eyes", taken.near(kid.onFace(side * 40f, 9f), 13f * kid.scale), ::max)
            }
            if (name == "game") continue
            worst.merge("${kid.who} has its $name on its nose", taken.near(kid.onFace(0f, 27f), 8f * kid.scale), ::max)
            worst.merge("${kid.who} has its $name in its mouth", taken.near(kid.onFace(0f, 41f), 4f * kid.scale), ::max)
        }
        assertEquals("", worst.filterValues { it > 0 }.entries.joinToString("\n") { "${it.key}: ${it.value}" })
    }

    /** From there into its blanket it never touches the floor, and the blanket stays at its chin even for whoever did. */
    @Test
    fun aBlanketComesAlongWithItsBat() {
        val busy = listOf<SpeciesMotion.(Rig) -> Unit>({ game(it, .3f, 0, 1.3f) }, { read(it, .3f, 0, 1.3f) }, { doodle(it, .5f, 1.3f) })
        val calm = listOf<SpeciesMotion.(Rig) -> Unit>({ lounge(it, .3f, 0, 1.3f) }, { sleep(it, 1.3f) })
        for (stage in hatched) {
            for (a in busy) for (b in calm) for ((from, to) in listOf(a to b, b to a)) for (part in moments) {
                val before = Sitter(Species.bat, stage).act(1.3f, from).rig
                val kid = Sitter(Species.bat, stage).act(1.3f, to)
                kid.rig.mix(before, part)
                assertEquals("${kid.who} sits down halfway", 0f, kid.rig.sit, 0f)
            }
            // From the floor there is some of that left when the wings come round.
            fun top(sit: Float): Int {
                val kid = Sitter(Species.bat, stage).act(1.3f) { peek(it, 1.3f); it.wrap = 1f; it.sit = sit }
                return kid.without(1.3f) { wrap = 0f }.indexOfFirst { it } / SIZE
            }
            val long = (304f - Sitter(Species.bat, stage).neck) / 100f
            assertEquals("A $stage bat comes out of its blanket", 15f * long * .48f, (top(.48f) - top(0f)).toFloat(), 1.5f)
        }
    }

    /** No end of a scarf points at the ceiling. */
    @Test
    fun upsideDownScarvesHangDown() {
        val deeds = listOf<Pair<String, SpeciesMotion.(Rig, Float) -> Unit>>(
            "sleep" to { r, u -> sleep(r, 1 + u) },
            "lounge" to { r, u -> lounge(r, u, 0, u) },
            "game" to { r, u -> game(r, u, 0, u) },
            "read" to { r, u -> read(r, u, 0, u) },
            "doodle" to { r, u -> doodle(r, u, u) },
            "groom" to { r, u -> groom(r, u, 0, u) },
        )
        for (stage in hatched) {
            val bare = Sitter(Species.bat, stage)
            val dressed = Sitter(Species.bat, stage, Accessory.cozy_scarf)
            for ((name, deed) in deeds) for (u in listOf(.1f, .45f, .8f)) {
                for (kid in listOf(bare, dressed)) { kid.act(u) { deed(it, u) }; kid.rig.lean = 0f }
                val a = bare.paint(u)
                val b = dressed.paint(u)
                val neck = EDGE + 360f - dressed.neck - dressed.rig.lift
                var above = 0
                var below = 0
                for (i in a.indices) if (b[i] != a[i] && b[i] == P.coral) if (i / SIZE < neck - 62f) above++ else if (i / SIZE > neck + 20f) below++
                assertEquals("${dressed.who} defies gravity while it does $name", 0, above)
                assertTrue("${dressed.who} has lost the end of its scarf to $name: $below", below > 60)
            }
        }
    }

    @Test
    fun aScarfTrailsBehindAPenguin() {
        for (stage in hatched) for (way in listOf(-1f, 1f)) {
            val bare = Sitter(Species.penguin, stage)
            val dressed = Sitter(Species.penguin, stage, Accessory.cozy_scarf)
            for (kid in listOf(bare, dressed)) kid.act(1f) { quirk(it, .45f, way, 1f) }
            assertEquals(Form.GLIDE, dressed.rig.form)
            val a = bare.paint(1f)
            val b = dressed.paint(1f)
            val worn = b.indices.filter { b[it] != a[it] }.map { it % SIZE - MID }
            val head = 62f * way * if (stage == Stage.baby) .82f else 1f
            val behind = worn.maxOf { (head - it) * way }
            val ahead = worn.maxOf { (it - head) * way }
            assertTrue("${dressed.who} going $way: $behind behind and $ahead ahead", behind > ahead + 20f)
        }
    }

    /** It is there before the walk, during it and after. */
    @Test
    fun aSnakeKeepsItsScarfOnTheWay() {
        for (stage in hatched) for (way in listOf(-1f, 1f)) for (u in listOf(0f, .3f, .6f, .9f)) {
            val bare = Sitter(Species.snake, stage)
            val dressed = Sitter(Species.snake, stage, Accessory.cozy_scarf)
            for (kid in listOf(bare, dressed)) kid.act(u) { walk(it, 2 + u, way, u) }
            assertEquals(Form.SLITHER, dressed.rig.form)
            val a = bare.paint(u)
            val b = dressed.paint(u)
            val coral = b.indices.count { b[it] != a[it] && b[it] == P.coral }
            assertTrue("${dressed.who} going $way shows $coral of its scarf", coral > 500)
        }
    }

    // -- Faces ------------------------------------------------------------------------------------

    /** Whatever flies around a head flies around it, not across it. */
    @Test
    fun nothingFliesInFrontOfAFace() {
        fun clear(kid: Sitter, size: Float, what: String) {
            val p = kid.fromNeck(kid.rig.propX, kid.rig.propY)
            val room = size * kid.rig.propSize / kid.scale
            // Every skull fits into this.
            val k = (abs(p.x) / (97f + room)).pow(2.4f) + (abs(p.y + 2f) / (80f + room)).pow(2.4f)
            assertTrue("${kid.who}: $what at ${p.x}, ${p.y} of its head", k >= 1f)
        }
        for (stage in hatched) for (u in List(240) { it / 240f }) {
            val otter = Sitter(Species.otter, stage)
            for (deed in listOf<SpeciesMotion.(Rig) -> Unit>({ play(it, Prop.PEBBLE, u, 0, u) }, { quirk(it, u, 1f, u) }, { cheer(it, u * 3, .42f) })) {
                otter.act(u, deed)
                assertEquals(Prop.PEBBLE, otter.rig.prop)
                clear(otter, 15f, "pebble")
                val p = otter.fromNeck(otter.rig.propX, otter.rig.propY)
                for (side in -1..1 step 2) assertTrue("${otter.who} gets it on the ear at ${p.x}, ${p.y}", hypot(p.x - side * 78f, p.y + 39f) > 24f + 15f * otter.rig.propSize / otter.scale)
            }
            for (species in Species.entries) {
                val kid = Sitter(species, stage)
                if (kid.motion.toy(Room.backyard, 0) == Prop.FLUTTER) {
                    kid.act(u) { play(it, Prop.FLUTTER, u, 0, u) }
                    clear(kid, 19f, "butterfly")
                } else if (species != Species.otter) {
                    kid.act(u) { play(it, Prop.LEAF, u, 0, u) }
                    clear(kid, 17f, "leaf")
                }
            }
        }
    }

    /** Eyes, and mostly noses too, can be seen whatever the paws are doing. */
    @Test
    fun pawsStayOffFaces() {
        val deeds = mutableListOf<Triple<Species, String, SpeciesMotion.(Rig, Float) -> Unit>>()
        for (species in Species.entries - Species.snake) {
            val motion = SpeciesMotion(species, Stage.toddler)
            if (motion.toy(Room.backyard, 0) != Prop.PEBBLE) deeds += Triple(species, "toy") { r, u -> play(r, toy(Room.backyard, 0), u, 0, u) }
            for (pick in 0..1) deeds += Triple(species, "snack $pick") { r, u -> snack(r, u, 0, u, treat(pick)) }
        }
        deeds += Triple(Species.otter, "toy") { r, u -> play(r, Prop.PEBBLE, u, 0, u) }
        for (loop in 0..1) deeds += Triple(Species.kitten, "groom") { r, u -> groom(r, u, loop, u) }
        deeds += Triple(Species.puppy, "groom") { r, u -> groom(r, u, 0, u) }
        deeds += Triple(Species.penguin, "sleep") { r, u -> sleep(r, u * 7) }
        for (loop in 0..1) deeds += Triple(Species.penguin, "groom") { r, u -> groom(r, u, loop, u) }
        for (species in Species.entries - Species.snake) {
            deeds += Triple(species, "snatch") { r, u -> snatch(r, u * 3, if (u < .5f) -.8f else .8f) }
            deeds += Triple(species, "cheer") { r, u -> cheer(r, u * 3, .42f) }
        }
        val worst = sortedMapOf<String, Int>()
        for ((species, name, deed) in deeds) for (stage in hatched) for (u in moments) {
            val kid = Sitter(species, stage).act(u) { deed(it, u) }
            val moved = kid.without(u) { arms(0f, 0f, 0f) }
            for (side in -1..1 step 2) worst.merge("${kid.who} has a paw in its eye during $name", moved.near(kid.eye(side), 13f * kid.scale), ::max)
            if (name != "groom") worst.merge("${kid.who} has a paw on its nose during $name", moved.near(kid.nose(), 5f * kid.scale), ::max)
        }
        assertEquals("", worst.filterValues { it > 0 }.entries.joinToString("\n") { "${it.key}: ${it.value}" })
    }

    /** Places all over a muzzle, with everything a mouth does in it. */
    private fun Sitter.muzzle(): List<PointF> {
        val (middle, wide, high) = when (species) {
            Species.froglet -> Triple(24f, 30f, 19f)
            Species.snake -> Triple(42f, 20f, 13f)
            Species.penguin -> Triple(29f, 17f, 14f)
            else -> Triple(34f, if (species == Species.otter) 32f else 26f, 19f + 4f * rig.mouth)
        }
        return buildList { for (i in -10..10) for (j in -10..10) if (i * i + j * j <= 100) add(onFace(wide * i / 10, middle + high * j / 10)) }
    }

    /** Whoever draws looks over the top of its pad, rings and all, which stands on the floor and not in it. */
    @Test
    fun aSketchpadStaysBelowTheMouth() {
        val worst = sortedMapOf<String, Int>()
        for (species in Species.entries) for (stage in hatched) for (seated in listOf(true, false)) for (u in moments) {
            // Upside down has rules of its own.
            if (seated && species == Species.bat) continue
            val t = 3 * u + if (seated) 1.3f else 3f
            val kid = Sitter(species, stage).act(t) { if (seated) doodle(it, u, t) else pose(it, Pose.draw, Mood.happy, t) }
            val rig = kid.rig
            val what = if (seated) "doodle" else "pose"
            assertEquals(Prop.PAD, rig.prop)
            assertTrue("${kid.who} needs glasses for its $what: ${rig.propSize}", rig.propSize >= .58f)
            val taken = kid.without(t) { arms(0f, 0f, 0f); prop = Prop.NONE }
            val hidden = kid.muzzle().sumOf { taken.near(it, 1f) }
            worst.merge("${kid.who} has its pad over its mouth in a $what", hidden, ::max)
            val pad = kid.without(t) { prop = Prop.NONE }
            worst.merge("${kid.who} pushes its pad through the floor in a $what", pad.indexOfLast { it } / SIZE - (EDGE + 314f - rig.lift).toInt(), ::max)
        }
        assertEquals("", worst.filterValues { it > 0 }.entries.joinToString("\n") { "${it.key}: ${it.value}" })
    }

    /** The same for everything else that is held in a lap: a book, a game and a ducky. And paws that hold on to it, however small it had to get. */
    @Test
    fun whateverIsInALapStaysBelowTheMouth() {
        // How far each of them goes to either side, up and down from its own middle, with its rim.
        class Lap(val prop: Prop, val wide: Float, val up: Float, val down: Float, val deed: SpeciesMotion.(Rig, Float, Float) -> Unit)
        val laps = listOf(
            Lap(Prop.CONSOLE, 53f, 31f, 32f) { r, u, t -> game(r, u, 0, t) },
            Lap(Prop.BOOK, 62f, 41f, 41f) { r, u, t -> read(r, u, 0, t) },
            Lap(Prop.DUCKY, 39f, 36f, 27f) { r, u, t -> play(r, Prop.DUCKY, u, 0, t) },
        )
        val worst = sortedMapOf<String, Int>()
        for (species in Species.entries) for (stage in hatched) for (lap in laps) for (u in List(80) { it / 80f }) {
            // Upside down has rules of its own. Only the ducky is for a bat in the air.
            if (species == Species.bat && lap.prop != Prop.DUCKY) continue
            val t = 3.7f * u + 1.3f
            val kid = Sitter(species, stage).act(t) { lap.deed(this, it, u, t) }
            val rig = kid.rig
            val what = "${lap.prop}".lowercase()
            assertEquals(lap.prop, rig.prop)
            assertTrue("${kid.who} needs glasses for its $what: ${rig.propSize}", rig.propSize >= .58f)
            /** Where that is on the thing it holds, before anybody made it smaller. */
            fun onProp(x: Float, y: Float): PointF {
                val a = -rig.propTurn * RAD
                val dx = (x - rig.propX) / rig.propSize
                val dy = (y - rig.propY) / rig.propSize
                return PointF(dx * cos(a) - dy * sin(a), dx * sin(a) + dy * cos(a))
            }
            val taken = kid.without(t) { arms(0f, 0f, 0f); prop = Prop.NONE }
            // A screen throws some light on a face, and nothing else. So its light doesn't count, but its edge does.
            val dark = if (lap.prop == Prop.CONSOLE) kid.without(t) { arms(0f, 0f, 0f) } else taken
            worst.merge("${kid.who} has its $what over its mouth", kid.muzzle().sumOf { dark.near(it, 1f) }, ::max)
            if (lap.prop == Prop.CONSOLE) {
                // The upper edge of it from one round corner to the other.
                val top = (-36..36 step 4).minOf { x ->
                    val a = rig.propTurn * RAD
                    kid.onBody(rig.propX + rig.propSize * (x * cos(a) + lap.up * sin(a)), kid.neck + kid.drop + rig.propY + rig.propSize * (x * sin(a) - lap.up * cos(a))).y
                }
                worst.merge("${kid.who} has its $what over its mouth", ceil(kid.muzzle().maxOf { it.y } - top).toInt(), ::max)
            }
            val thing = kid.without(t) { prop = Prop.NONE }
            worst.merge("${kid.who} pushes its $what through the floor", thing.indexOfLast { it } / SIZE - (EDGE + 314f - rig.lift).toInt(), ::max)
            // Whatever moves over a page has let go of it, and a tail has only one end.
            val paws = if (species == Species.snake || lap.prop == Prop.BOOK) listOf(rig.armLX to rig.armLY) else listOf(rig.armLX to rig.armLY, rig.armRX to rig.armRY)
            if (species != Species.snake) for ((x, y) in paws) {
                val p = onProp(x, y)
                assertTrue("${kid.who} holds on to nothing at $u, ${p.x}, ${p.y} from the middle of its $what", abs(p.x) < lap.wide && p.y > -lap.up && p.y < lap.down)
            }
        }
        assertEquals("", worst.filterValues { it > 0 }.entries.joinToString("\n") { "${it.key}: ${it.value}" })
    }

    /** Food is held in fists, and they leave something of it to be seen. */
    @Test
    fun snacksAreHeldNotHiddenBehindOpenPaws() {
        for (species in Species.entries - Species.snake - Species.penguin) for (stage in hatched) for (pick in 0..1) for (u in moments) {
            val kid = Sitter(species, stage).act(u) { snack(it, u, 0, u, treat(pick)) }
            if (kid.rig.prop == Prop.BUG) continue
            val picture = kid.paint(u)
            for ((x, y) in listOf(kid.rig.armLX to kid.rig.armLY, kid.rig.armRX to kid.rig.armRY)) {
                // Right where the pad of an open paw would be.
                val p = kid.onBody(x, kid.neck + kid.drop + y + 5f)
                assertNotEquals("${kid.who} shows its palm at $u", Storybook.paints.rose.toArgb(), picture[p.y.toInt() * SIZE + p.x.toInt()])
            }
            val gap = kid.rig.armRX - kid.rig.armLX
            if (kid.rig.prop != Prop.HONEY) assertTrue("${kid.who} hides its snack between its paws: $gap", gap >= 46f)
        }
    }

    // -- What was asked for before ----------------------------------------------------------------

    /** A server remembers the last thing somebody asked for. Nobody who is doing something else by now looks like it. */
    @Test
    fun anOldPoseIsOver() {
        fun picture(species: Species, stage: Stage, pose: Pose, act: Act, t: Float): IntArray {
            val image = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
            val art = KinlingArt(Portrait(species, Coat.classic, stage, Mood.happy, pose), Storybook)
            art.look(.5f, -.4f)
            art.draw(Canvas(image), 200f, 200f, t, act = act)
            return IntArray(200 * 200).also { image.getPixels(it, 0, 200, 0, 0, 200, 200); image.recycle() }
        }
        val left = mutableSetOf<String>()
        for (species in Species.entries) for (stage in hatched) for (act in Act.entries - Act.POSE) for (t in listOf(.4f, 1.7f, 2.9f)) {
            val idle = picture(species, stage, Pose.idle, act, t)
            for (pose in STALE) if (!idle.contentEquals(picture(species, stage, pose, act, t))) left += "$species $stage still shows its $pose during $act"
        }
        assertEquals("", left.joinToString("\n"))
    }

    /** Whoever hides does it behind something, whatever it was asked for last. And nobody else has that in its face. */
    @Test
    fun aSnakeOnlyHidesBehindItsCoilWhileItHides() {
        for (stage in hatched) for (pose in STALE + Pose.idle) {
            val scale = when (stage) { Stage.baby -> 1.1f; Stage.big_kid -> .84f; Stage.little_kid -> .94f; else -> 1f }
            val chin = when (stage) { Stage.baby -> 184f; Stage.toddler -> 157f; Stage.little_kid -> 145f; else -> 128f }
            val art = KinlingArt(Portrait(Species.snake, Coat.classic, stage, Mood.happy, pose), Storybook)
            /** How much of the white of its belly lies across its throat. */
            fun belly(act: Act): Int {
                val image = Bitmap.createBitmap(340, 340, Bitmap.Config.ARGB_8888)
                art.draw(Canvas(image), 340f, 340f, 1.7f, act = act)
                var n = 0
                for (x in 60 until 280) for (y in (chin + 84f * scale + 14f).toInt()..(chin + 84f * scale + 26f).toInt()) if (image.getPixel(x, y) == P.milk) n++
                image.recycle()
                return n
            }
            val hidden = belly(Act.PEEK)
            val out = belly(Act.FOLLOW)
            assertTrue("A $stage snake hides behind $hidden after $pose, and $out without", hidden > 900 && hidden > out * 1.5f)
        }
    }

    // -- Hiding -----------------------------------------------------------------------------------

    @Test
    fun hidingTakesBothHandsAndLeavesBothEyes() {
        for (species in Species.entries) for (stage in hatched) for (t in List(60) { .05f + it * .07f }) {
            val kid = Sitter(species, stage).act(t) { rest(it, Mood.happy, t); peek(it, t) }
            assertEquals("${kid.who} has something else in its paws", Prop.NONE, kid.rig.prop)
            if (species != Species.bat) continue
            assertEquals("Wings or arms, but not both", 0f, max(kid.rig.armL, kid.rig.armR), 0f)
            assertTrue("${kid.who} opens its wings far enough to show its paws: ${kid.rig.wrap}", kid.rig.wrap > .7f)
        }
        for (stage in hatched) for (gear in listOf(Accessory.none, Accessory.cozy_scarf, Accessory.explorer_pack)) for (t in List(24) { .05f + it * .08f }) {
            val kid = Sitter(Species.bat, stage, gear).act(t) { rest(it, Mood.happy, t); peek(it, t) }
            val covered = kid.without(t) { wrap = 0f }
            for (side in -1..1 step 2) assertEquals("${kid.who} hides its eyes at $t", 0, covered.near(kid.eye(side), 14f * kid.scale))
        }
    }

    // -- Ears, feet and blocks --------------------------------------------------------------------

    /** The foot that scratches gets to the ear, on a leg. */
    @Test
    fun aScratchingFootReachesTheEar() {
        for (stage in hatched) {
            val kid = Sitter(Species.puppy, stage)
            for (u in listOf(.58f, .65f, .72f, .8f)) {
                kid.act(u) { groom(it, u, 0, u) }
                val baby = stage == Stage.baby
                val x = (if (baby) 25f else if (stage == Stage.big_kid) 41f else 46f) + kid.rig.footRX
                val y = (if (baby) 300f else 285f) + kid.rig.footRY
                val p = kid.fromNeck(x, y - kid.neck - kid.drop)
                // An ear hangs from (52, -52) down to (100, 55).
                assertTrue("${kid.who} scratches at ${p.x}, ${p.y} of its head", p.x in 70f..125f && p.y in 15f..75f)
                val leg = kid.without(u) { footRX = 0f; footRY = 0f }
                // All the way down, without a gap.
                for (k in 1..6) assertTrue("${kid.who} has no leg at $k", leg.near(kid.onBody(mix(x + 12f, 84f, k / 7f), mix(y + 8f, 286f, k / 7f)), 24f) > 30)
            }
        }
    }

    /** From the moment it leaves the floor until it's back there: a foot is always at the end of a leg, and never blinks. */
    @Test
    fun aScratchingFootIsNeverByItself() {
        for (stage in hatched) for (loop in 0..1) {
            val kid = Sitter(Species.puppy, stage)
            val baby = stage == Stage.baby
            var lifted = 0
            // Three seconds and a half for all of it, thirty times a second.
            for (i in 0..57) {
                val u = .46f + i * .0088f
                val t = 20f + loop * 1.7f + u * 3.7f
                kid.act(t) { groom(it, u, loop, t) }
                if (kid.rig.footRX < 10f) continue
                lifted++
                val x = (if (baby) 25f else if (stage == Stage.big_kid) 41f else 46f) + kid.rig.footRX
                val y = (if (baby) 300f else 285f) + kid.rig.footRY
                // Everything that goes with it if only this foot is taken far away.
                val leg = kid.without(t) { footRX = 400f }
                assertTrue("${kid.who} has lost its foot at $u", leg.near(kid.onBody(x, y), 10f) > 60)
                // From the sole down to the hip, along the knee, nothing is missing.
                val up = ease(hypot(kid.rig.footRX, kid.rig.footRY) / 40f)
                val hip = PointF(34f, if (baby) 288f else 279f)
                for (k in 1..9) {
                    val s = k / 10f
                    fun along(a: Float, b: Float, c: Float, d: Float) = (1 - s).pow(3) * a + 3 * (1 - s).pow(2) * s * b + 3 * (1 - s) * s * s * c + s.pow(3) * d
                    val p = kid.onBody(along(hip.x, x + 2f * up, x + 27f * up, x), along(hip.y, mix(y, if (baby) 304f else 301f, up), mix(y, 296f, .66f * up), y))
                    val color = kid.paint(t)[p.y.toInt() * SIZE + p.x.toInt()]
                    // Fur in front of fur can't be told apart, but there is always some.
                    assertTrue("${kid.who} has no leg at $u, $s of the way: ${Integer.toHexString(color)}", color == P.milk || leg.near(p, 6f) > 20)
                }
            }
            assertTrue("${kid.who} scratches for $lifted frames", lifted > 35)
        }
    }

    /** Called away in the middle of it: the leg goes back to where the next thing wants it, and is there until it has. */
    @Test
    fun aDisturbedFootStaysOnItsLeg() {
        val next = listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>(
            "bounce" to { pose(it, Pose.bounce, Mood.happy, 2.6f) }, "cheer" to { rest(it, Mood.happy, 2.6f, true); cheer(it, 2.6f, .8f) },
            "cuddle" to { pose(it, Pose.cuddle, Mood.happy, 2.6f) }, "walk" to { walk(it, 2.3f, 1f, 2.6f) }, "idle" to { pose(it, Pose.idle, Mood.happy, 2.6f) },
        )
        for (stage in hatched) for ((name, deed) in next) for (u in listOf(.6f, .7f)) {
            val before = Sitter(Species.puppy, stage).act(2.6f) { groom(it, u, 0, 2.6f) }.rig
            assertEquals(1f, before.scratch, 0f)
            val kid = Sitter(Species.puppy, stage)
            /** As much as there is to be seen of it, whatever it is drawn as. */
            fun seen(part: Float): BooleanArray {
                kid.act(2.6f, deed)
                kid.rig.mix(before, part)
                return kid.without(2.6f) { scratch = 0f; footRX = 2000f }
            }
            var last = seen(0f).count { it }
            val first = last
            var risen = false
            for (i in 1..50) {
                val part = i / 50f
                val leg = seen(part)
                val now = leg.count { it }
                // Getting up is the one moment in which more than that changes.
                val rises = stage != Stage.baby && kid.rig.sit <= .5f && !risen
                if (rises) risen = true
                assertTrue("${kid.who} on the way to $name, at $part: from $last to $now of its leg", abs(now - last) < (if (rises) .6f else .17f) * first)
                last = now
                // While the foot is anywhere else than it is going to be, it is at the end of a leg.
                if (stage != Stage.baby || part > .9f) continue
                assertTrue("${kid.who} forgets its leg at $part of the way to $name", kid.rig.scratch > .02f)
                for (k in 2..8 step 2) {
                    val x = mix(34f, 25f + kid.rig.footRX, k / 10f)
                    val y = mix(288f, 300f + kid.rig.footRY, k / 10f)
                    assertTrue("${kid.who} has lost its leg at $part of the way to $name", leg.near(kid.onBody(x, y), 24f) > 20)
                }
            }
        }
    }

    /** A foot that is only on its way to the next step has nothing to do with ears. */
    @Test
    fun nobodyScratchesWhileItGetsUp() {
        val deeds = listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>(
            "game" to { game(it, .3f, 0, 1.3f) }, "read" to { read(it, .3f, 0, 1.3f) }, "doodle" to { doodle(it, .3f, 1.3f) },
            "snack" to { snack(it, .3f, 0, 1.3f, treat(0)) }, "blocks" to { play(it, Prop.BLOCKS, .3f, 0, 1.3f) },
        )
        for (stage in hatched) for ((name, deed) in deeds) for (step in listOf(.05f, .25f, .55f, .8f)) for (way in listOf(-1f, 1f)) {
            val before = Sitter(Species.puppy, stage).act(1.3f, deed).rig
            for (part in moments) {
                val kid = Sitter(Species.puppy, stage).act(1.3f) { walk(it, 2 + step, way, 1.3f) }
                kid.rig.mix(before, part)
                assertEquals("${kid.who} scratches itself between $name and a walk", 0f, kid.rig.scratch, 0f)
                if (part != .45f) continue
                // And what is drawn is the sole of its foot or the foot itself, where a leg would reach up to its hip.
                val foot = kid.without(1.3f) { footRX = 2000f }
                val plain = kid.without(1.3f) { scratch = 1f }
                assertTrue("${kid.who} would look the same with a leg", foot.count { it } > 0 && plain.count { it } > 100)
            }
        }
    }

    // -- Eyes that have something to look at ------------------------------------------------------

    /** A happy bear laughs with its eyes shut, until there is anything to see. */
    @Test
    fun aHappyBearLooksWhereItLooks() {
        /** Right in the middle of an eye, where there's either a pupil or fur. */
        fun open(kid: Sitter, t: Float) = listOf(-1, 1).all { side ->
            val turned = sin(kid.rig.yaw * RAD) * 62f
            val nod = (if (kid.rig.lookY > 0f) 6.5f else 4f) * kid.rig.lookY
            val p = kid.onHead(turned + (side * 40f + 4.6f * kid.rig.lookX) * cos(kid.rig.yaw * RAD), 9f + nod + 4f * kid.rig.lookY + 2f)
            kid.paint(t)[p.y.toInt() * SIZE + p.x.toInt()] == P.eyeliner
        }
        for (stage in hatched) {
            val kid = Sitter(Species.bear, stage)
            // Not while it blinks.
            for (t in listOf(.4f, 1.1f, 2.3f, 3.1f)) {
                for ((name, deed) in listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>(
                    "follows left" to { follow(it, t, -.8f, -.7f, .8f) }, "follows right" to { follow(it, t, .8f, .5f, .8f) },
                    "walks" to { walk(it, t, 1f, t) }, "stands about" to { pause(it, Mood.happy, t / 4, 1f, t) },
                    "hears something" to { pose(it, Pose.idle, Mood.happy, t); notice(it, .8f, -.3f, 1f, t) },
                    "hears something in its chair" to { lounge(it, t / 4, 0, t); notice(it, .8f, -.3f, 1f, t) },
                )) {
                    kid.act(t, deed)
                    assertTrue("${kid.who} $name with its eyes shut at $t", kid.rig.glee < .5f)
                    if (kid.rig.form == Form.UPRIGHT) assertTrue("${kid.who} $name and nobody can tell at $t", open(kid, t))
                }
                for (deed in listOf<SpeciesMotion.(Rig) -> Unit>({ pose(it, Pose.idle, Mood.happy, t) }, { rest(it, Mood.happy, t) })) {
                    kid.act(t, deed)
                    assertEquals("${kid.who} isn't happy any more", 1f, kid.rig.glee, 0f)
                    assertFalse("${kid.who} isn't happy any more", open(kid, t))
                }
            }
        }
        // And the way the games ask for it.
        fun game(x: Float): IntArray {
            val image = Bitmap.createBitmap(340, 340, Bitmap.Config.ARGB_8888)
            KinlingArt(Portrait(Species.bear, Coat.classic, Stage.toddler, Mood.happy), Storybook).apply { look(x, -.5f) }.draw(Canvas(image), 340f, 340f, 1.1f, act = Act.FOLLOW)
            return IntArray(340 * 340).also { image.getPixels(it, 0, 340, 0, 0, 340, 340); image.recycle() }
        }
        for (x in listOf(-.8f, 0f, .8f)) assertTrue("A bear doesn't watch its tower at $x", game(x).count { it == P.eyeliner } > 500)
    }

    // -- Toys on the floor ------------------------------------------------------------------------

    /** They come and go where they are, and that's nowhere near anybody's face. */
    @Test
    fun toysComeAndGoOnTheFloor() {
        val sizes = listOf(.05f, .1f, .2f, .35f, .5f, .65f, .8f, .9f, 1f)
        for (species in Species.entries) for (stage in hatched) for (toy in listOf(Prop.BLOCKS, Prop.YARN)) for (u in listOf(.02f, .6f)) {
            val kid = Sitter(species, stage).act(u) { play(it, toy, u, 0, u) }
            kid.rig.propSize = 1f
            fun seen(size: Float): BooleanArray {
                val whole = kid.rig.propSize
                kid.rig.propSize = size
                return kid.without(u) { prop = Prop.NONE }.also { kid.rig.propSize = whole }
            }
            // The smallest may be behind a paw.
            fun top(all: BooleanArray) = all.indexOfFirst { it }.let { if (it < 0) SIZE else it / SIZE }
            fun left(all: BooleanArray) = all.indices.filter { all[it] }.minOfOrNull { it % SIZE } ?: SIZE
            val whole = seen(1f)
            val area = whole.count { it }
            var last = 0
            for (size in sizes) {
                val some = seen(size)
                val now = some.count { it }
                assertTrue("${kid.who} has its $toy in the air at $size", top(some) >= top(whole) - 1 && left(some) >= left(whole) - 1)
                assertTrue("${kid.who} has $now of its $toy at $size, and had $last", now >= last * .97f && now <= area * (1.3f * size + .02f))
                for (side in -1..1 step 2) assertEquals("${kid.who} has $toy in its eye at $size", 0, some.near(kid.eye(side), 13f * kid.scale))
                assertEquals("${kid.who} has $toy on its nose at $size", 0, some.near(kid.nose(), 6f * kid.scale))
                last = now
            }
            assertEquals("${kid.who} leaves some of its $toy behind", 0, seen(.02f).count { it })
        }
    }

    /** A bat turns over on its way to bed. Its blocks don't. */
    @Test
    fun toysStayDownWhenABatGoesUp() {
        for (stage in hatched) for (toy in listOf(Prop.BLOCKS, Prop.YARN)) for ((name, next) in listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>("sleep" to { sleep(it, 1.3f) }, "lounge" to { lounge(it, .3f, 0, 1.3f) })) {
            val kid = Sitter(Species.bat, stage).act(1.3f) { play(it, toy, .6f, 0, 1.3f) }
            val from = Rig().apply { copy(kid.rig) }
            fun rows() = kid.without(1.3f) { propSize = 0f }.let { all -> all.indices.filter { all[it] }.map { it / SIZE } }
            val whole = rows()
            for (part in listOf(.03f, .08f, .15f, .22f, .3f, .4f)) {
                kid.act(1.3f, next)
                kid.rig.mix(from, part)
                val now = rows()
                val where = "${kid.who} on its way to $name has its $toy"
                assertTrue("$where nowhere at $part", now.isNotEmpty() || part > .1f)
                if (now.isNotEmpty()) assertTrue("$where at ${now.min()}..${now.max()} at $part, and not in ${whole.min()}..${whole.max()}", now.min() >= whole.min() - 2 && now.max() <= whole.max() + 1)
            }
        }
    }

    /** What a red panda holds on to sits down with it, once. */
    @Test
    fun aHuggedTailStaysInTheLap() {
        for (stage in hatched - Stage.baby) {
            val kid = Sitter(Species.red_panda, stage)
            fun bottom(t: Float): Float {
                // Without it there's the one behind its back, so only what is fur while it is hugged counts.
                val hugged = kid.paint(t)
                val tail = kid.without(t) { reach = 0f }
                val last = tail.indices.last { tail[it] && hugged[it] == P.vermilion }
                return last / SIZE - EDGE
            }
            kid.act(1f) { pose(it, Pose.cuddle, Mood.happy, 1f); it.lean = 0f }
            val standing = bottom(1f)
            for (u in listOf(.1f, .35f, .6f, .85f)) for ((name, deed) in listOf<Pair<String, SpeciesMotion.(Rig) -> Unit>>("lounge" to { lounge(it, u, 0, u) }, "groom" to { groom(it, .56f + .3f * u, 0, u) })) {
                kid.act(u, deed)
                kid.rig.lean = 0f
                val low = bottom(u)
                // Its own soles end at 308, rim and all.
                assertTrue("${kid.who} drags its tail through the floor during $name: $low", low <= 306f)
                assertTrue("${kid.who} sits down and its tail doesn't during $name: $low after $standing", low > standing)
            }
        }
    }

    @Test
    fun thePawThatStacksIsAtTheBlock() {
        for (species in Species.entries - Species.snake) for (stage in hatched) for (u in listOf(.3f, .36f, .42f, .46f)) {
            val kid = Sitter(species, stage).act(u) { play(it, Prop.BLOCKS, u, 0, u) }
            val dx = kid.rig.armRX - SpeciesMotion.blockX(u)
            val dy = kid.neck + kid.drop + kid.rig.armRY - SpeciesMotion.blockY(u)
            assertTrue("${kid.who} holds on to nothing at $u: $dx, $dy from it", abs(dx) < 16f && dy in 10f..28f)
        }
    }

    // -- Both ways --------------------------------------------------------------------------------

    /** Whatever somebody does to the right it can do to the left, and either way it has two paws, next to each other. */
    @Test
    fun everyQuirkGoesBothWays() {
        val wrong = sortedMapOf<String, Float>()
        for (species in Species.entries - Species.snake) for (stage in hatched) for (u in List(120) { it / 120f }) {
            val left = Sitter(species, stage).act(u) { quirk(it, u, -1f, u) }.rig
            val right = Sitter(species, stage).act(u) { quirk(it, u, 1f, u) }.rig
            for ((way, rig) in listOf("left" to left, "right" to right)) {
                assertTrue("$species $stage has a joint nowhere", rig.joints.all(Float::isFinite))
                if (min(rig.armL, rig.armR) < .5f) continue
                // A paw is as wide as this, and one may well be held above the other.
                val apart = hypot(rig.armRX - rig.armLX, rig.armRY - rig.armLY)
                if (apart < 38f || rig.armRX < rig.armLX) wrong.merge("$species $stage has one paw on the other on its way $way", apart, ::min)
            }
            if (species != Species.fox) continue
            assertEquals("A $stage fox leaps another way to the left at $u", right.armRX, -left.armLX, .001f)
            assertEquals("A $stage fox leaps another way to the left at $u", right.armLX, -left.armRX, .001f)
            assertEquals(right.armRY, left.armLY, .001f)
            assertEquals(right.lean, -left.lean, .001f)
            // In the air, both of them reach for where it's going.
            if (right.armR > .9f && right.lift > 40f) assertTrue("A $stage fox reaches for ${right.armLX} and ${right.armRX} at $u", right.armRX + right.armLX > 20f)
        }
        assertEquals("", wrong.entries.joinToString("\n") { "${it.key}: ${it.value}" })
    }

    // -- Whoever is upside down -------------------------------------------------------------------

    /** Wherever its head is by now, its eyes and its face go to where the noise came from in the picture. */
    @Test
    fun aHangingBatLooksWhereItLooks() {
        /** Where the pupils are, on average, with [change] made to whoever hears something from ([dir], [high]). */
        fun eyes(stage: Stage, roll: Float, dir: Float, high: Float): PointF {
            val kid = Sitter(Species.bat, stage).act(1.1f) { game(it, .3f, 0, 1.1f); notice(it, dir, high, 0f, 1f); it.roll = roll; notice(it, dir, high, 1f, 1f) }
            // Only its eyes, and not what it wears or holds.
            kid.rig.prop = Prop.NONE
            val picture = kid.paint(1.1f)
            var x = 0f
            var y = 0f
            var n = 0
            for (side in -1..1 step 2) {
                val a = kid.onFace(sin(kid.rig.yaw * RAD) * 62f + side * 40f * cos(kid.rig.yaw * RAD), 9f)
                for (py in (a.y - 17f).toInt()..(a.y + 17f).toInt()) for (px in (a.x - 17f).toInt()..(a.x + 17f).toInt()) if (picture[py * SIZE + px] == P.eyeliner) {
                    x += px
                    y += py
                    n++
                }
            }
            assertTrue("A $stage bat shows its eyes at $roll: $n", n > 200)
            return PointF(x / n, y / n)
        }
        for (stage in hatched) for (roll in listOf(0f, 30f, 60f, 90f, 120f, 150f, 180f, 210f, 270f, 330f, -180f)) {
            val across = eyes(stage, roll, 1f, 0f).x - eyes(stage, roll, -1f, 0f).x
            assertTrue("A $stage bat turned by $roll looks $across to the right for what is on the right", across > 3f)
            val down = eyes(stage, roll, 0f, 1f).y - eyes(stage, roll, 0f, -1f).y
            assertTrue("A $stage bat turned by $roll looks $down down for what is below", down > 3f)
        }
    }

    /** And on its way over, its face, eyes and ears are never suddenly somewhere else. */
    @Test
    fun whoeverTurnsOverKeepsLooking() {
        for (species in listOf(Species.bat, Species.panda, Species.chinchilla)) for (asleep in listOf(false, true)) for ((dir, high) in listOf(1f to -1f, -1f to .6f, .25f to -1f, -.25f to 1f)) {
            var last: Rig? = null
            for (i in -720..720) {
                val roll = i * .5f
                val now = Sitter(species, Stage.toddler).act(1.1f) { it.roll = roll; if (asleep) it.dozing = 1f; notice(it, dir, high, 1f, .2f) }.rig
                val a = roll * RAD
                if (!asleep) {
                    // What it does with its eyes, turned back into the picture.
                    val x = now.lookX * cos(a) - now.lookY * sin(a)
                    val y = now.lookX * sin(a) + now.lookY * cos(a)
                    assertTrue("A $species turned by $roll looks at $x, $y for $dir, $high", x * dir + y * high > .6f * (dir * dir + high * high))
                    assertTrue(abs(now.lookX) <= 1f && abs(now.lookY) <= 1f)
                }
                last?.let { before ->
                    for ((name, joint) in listOf("yaw" to 11, "gaze" to 12, "gaze" to 13, "head" to 9, "tilt" to 10, "left ear" to 21, "right ear" to 22, "lift" to 1, "lean" to 2, "foot" to 28)) {
                        val step = abs(now.joints[joint] - before.joints[joint])
                        assertTrue("The $name of a $species goes by $step at $roll for $dir, $high", step < if (joint == 12 || joint == 13) .03f else 1.2f)
                    }
                }
                last = now
            }
        }
    }

    // -- On the way from one thing to the next ----------------------------------------------------

    private fun around(a: Float, b: Float) = abs(a - b - 360f * round((a - b) / 360f))

    /** The same deed a moment later, for as long as it takes to get from [from] into it. */
    private fun Sitter.into(from: Rig, part: Float, t: Float, deed: SpeciesMotion.(Rig) -> Unit) = act(t, deed).apply { rig.mix(from, part) }

    /** Whoever walks to the window turns its back on us when it has turned, and not with the first step of it. */
    @Test
    fun aFaceIsThereUntilItHasTurnedAway() {
        for (species in Species.entries) for (stage in hatched) for (way in listOf(-1f, 1f)) for (loop in 0..1) {
            val from = Sitter(species, stage).act(1f) { walk(it, 1.3f, way, 1f) }.rig
            val kid = Sitter(species, stage)
            var last = from.yaw
            var front = 0
            var back = 0
            for (i in 1..100) {
                val part = i / 100f
                val u = part * .034f
                kid.into(from, part, 1f + u) { watch(it, u, loop, 1f + u, false) }
                val who = "${kid.who} that walked $way, $part of the way to the window"
                val yaw = kid.rig.yaw
                assertTrue("$who is turned by $yaw", abs(yaw) <= 180f)
                assertTrue("$who turns from $last to $yaw at once", around(yaw, last) < 4f)
                // It had 24 degrees already, and has 156 or 204 to go.
                if (part < .32f) assertTrue("$who shows its back at $yaw", abs(yaw) <= 90f)
                if (abs(yaw) > 90f) back++ else front++
                last = yaw
            }
            assertTrue("${kid.who}: $front in front and $back behind", front > 30 && back > 40)
        }
    }

    /** What it turns to moves on while it turns. That is no reason to go round the other way all of a sudden. */
    @Test
    fun nobodyChangesSidesHalfwayRound() {
        for (start in -40..40) for (loop in 0..1) {
            val kid = Sitter(Species.fox, Stage.toddler)
            val from = Rig().apply { yaw = start.toFloat() }
            val back = Sitter(Species.fox, Stage.toddler).act(1f) { watch(it, .13f, loop, 1f, false) }.rig
            var last = from.yaw
            var home = back.yaw
            for (i in 1..40) {
                val part = ease(i / 40f)
                kid.into(from, part, 1f) { watch(it, i / 40f * .15f, loop, 1f, false) }
                assertTrue("From $start to the window: $last, and then ${kid.rig.yaw}", around(kid.rig.yaw, last) < 12f)
                last = kid.rig.yaw
                // And away from it, to something that looks about.
                kid.into(back, part, 1f) { it.yaw = start * sin(i / 8f) }
                assertTrue("From the window to $start: $home, and then ${kid.rig.yaw}", around(kid.rig.yaw, home) < 24f)
                home = kid.rig.yaw
            }
        }
    }

    /** How far whoever lies along the floor reaches to the left and to the right of where it is. */
    private fun Sitter.reaches(t: Float): Pair<Int, Int> {
        val all = paint(t)
        var left = SIZE
        var right = 0
        for (i in all.indices) if (all[i] ushr 24 > 128) {
            left = min(left, i % SIZE)
            right = max(right, i % SIZE)
        }
        return MID.toInt() - left to right - MID.toInt()
    }

    /** A snake on its way and a penguin on its belly go on headfirst, whatever there is to be seen behind them. */
    @Test
    fun aBodyOnTheFloorNeverTurnsWithItsHead() {
        val walk: SpeciesMotion.(Rig, Float) -> Unit = { r, way -> walk(r, 2.3f, way, 1f) }
        val slide: SpeciesMotion.(Rig, Float) -> Unit = { r, way -> quirk(r, .45f, way, 1f) }
        for ((species, form, deed) in listOf(Triple(Species.snake, Form.SLITHER, walk), Triple(Species.penguin, Form.GLIDE, slide))) for (stage in hatched) for (way in listOf(-1f, 1f)) {
            fun headed(kid: Sitter, what: String) {
                assertEquals("${kid.who}, $what", form, kid.rig.form)
                assertEquals("${kid.who}, $what", way, kid.rig.way, 0f)
                // Nobody is cut off, so whoever minds the walls has the same idea of where its tail is.
                val before = Rig().apply { copy(kid.rig) }
                Silhouette(species, stage).keep(kid.rig, -150f, 150f, -50f, 320f)
                val (left, right) = kid.reaches(1f)
                assertTrue("${kid.who}, $what, is $left to the left and $right to the right of a middle with 150 to either side", left <= 154 && right <= 154)
                kid.rig.copy(before)
            }
            val calm = Sitter(species, stage).act(1f) { deed(it, way) }
            val (left, right) = calm.reaches(1f)
            for (i in 0..22 step 2) {
                val age = i * .1f
                val g = hold(age, 0f, .2f, 1.5f, 2.2f)
                val kid = Sitter(species, stage).act(1f) { deed(it, way); notice(it, -way, -.6f, g, age) }
                val what = "going $way with a noise behind it $age ago"
                if (g > .9f) assertTrue("${kid.who} looks at ${kid.rig.yaw}, $what", kid.rig.yaw * way < 0f)
                headed(kid, what)
                val (l, r) = kid.reaches(1f)
                assertTrue("${kid.who}, $what, reaches from $left, $right to $l, $r", abs(l - left) < 24 && abs(r - right) < 24)
                if (species == Species.penguin) {
                    val all = kid.paint(1f)
                    val feet = all.indices.count { all[it] == P.marigold && (it % SIZE - MID) * -way > 90f }
                    assertTrue("${kid.who}, $what, shows $feet of its feet behind it", feet > 40)
                }
            }
            val kid = Sitter(species, stage)
            for (i in 1..49 step 4) {
                kid.into(calm.rig, i / 100f, 1f) { rest(it, Mood.happy, 1f); it.yaw = -60f * way }
                headed(kid, "$i hundredths of the way to looking back from going $way")
            }
            kid.into(calm.rig, .5f, 1f) { rest(it, Mood.happy, 1f) }
            assertEquals(Form.UPRIGHT, kid.rig.form)
            // It lies down the way it is going to go, too.
            val up = Sitter(species, stage).act(1f) { rest(it, Mood.happy, 1f); it.yaw = -60f * way }.rig
            for (i in 50..99 step 7) {
                kid.into(up, i / 100f, 1f) { deed(it, way) }
                headed(kid, "$i hundredths of the way to going $way")
            }
        }
    }

    /** Arms that are up already go on from there when something moves, and back to there afterwards. */
    @Test
    fun nobodyDropsItsArmsWhenSomethingMoves() {
        val deeds = listOf<Triple<String, Float, SpeciesMotion.(Rig, Float, Int, Float) -> Unit>>(
            Triple("walking", 2f) { r, u, loop, t -> walk(r, loop + u, 1f, t) },
            Triple("looking about", 2f) { r, u, _, t -> pause(r, Mood.happy, u, 1f, t) },
            Triple("its own thing", 2.4f) { r, u, _, t -> quirk(r, u, 1f, t) },
            Triple("gaming", 3.2f) { r, u, loop, t -> game(r, u, loop, t) },
            Triple("playing", 3.2f) { r, u, loop, t -> play(r, toy(Room.nursery, 3), u, loop, t) },
            Triple("reading", 4.1f) { r, u, loop, t -> read(r, u, loop, t) },
            Triple("drawing", 4.1f) { r, u, _, t -> doodle(r, u, t) },
            Triple("eating", 4.3f) { r, u, loop, t -> snack(r, u, loop, t, treat(1)) },
            Triple("at the window", 3.7f) { r, u, loop, t -> watch(r, u, loop, t, false) },
            Triple("grooming", 4.2f) { r, u, loop, t -> groom(r, u, loop, t) },
            Triple("lounging", 3.6f) { r, u, loop, t -> lounge(r, u, loop, t) },
        )
        for (species in Species.entries) for (stage in hatched) for ((what, cycle, deed) in deeds) for (start in listOf(0f, .2f, .45f, .7f)) for (dir in listOf(-1f, 1f)) {
            val calm = Sitter(species, stage)
            val kid = Sitter(species, stage)
            val rest = if (species == Species.froglet) 80f else if (species == Species.penguin) 74f else 56f
            /** Where its paws are drawn. */
            fun hands(r: Rig) = floatArrayOf(mix(-rest, r.armLX, r.armL), mix(.4f * (304f - kid.neck), r.armLY, r.armL), mix(rest, r.armRX, r.armR), mix(.4f * (304f - kid.neck), r.armRY, r.armR), 100f * r.armL, 100f * r.armR)
            var before: Pair<FloatArray, FloatArray>? = null
            var form = Form.UPRIGHT
            for (i in 0..138) {
                val age = i / 60f
                val k = start + age / cycle
                val act: SpeciesMotion.(Rig) -> Unit = { deed(it, k - floor(k), k.toInt(), 1f + age) }
                calm.act(1f + age, act)
                kid.act(1f + age) { act(it); notice(it, dir, -.5f, hold(age, 0f, .2f, 1.5f, 2.2f), age) }
                val now = hands(calm.rig) to hands(kid.rig)
                before?.let { (still, then) ->
                    if (form == kid.rig.form) for (j in now.second.indices) {
                        val own = abs(now.first[j] - still[j])
                        val step = abs(now.second[j] - then[j])
                        assertTrue("${kid.who} $what from $start: ${listOf("left x", "left y", "right x", "right y", "left reach", "right reach")[j]} goes by $step at $age, and by $own undisturbed", step < own + 16f)
                    }
                }
                before = now
                form = kid.rig.form
                if (i == 138) for (j in now.first.indices) assertEquals("${kid.who} $what goes on", now.first[j], now.second[j], .01f)
            }
        }
    }

    /** What is in the air around a hanging bat stays with its head, from the first moment it lets go. */
    @Test
    fun whatIsInTheAirComesAlongWithABatThatTurnsOver() {
        for (stage in hatched) for (fizz in listOf(Fizz.SNORES, Fizz.PIXELS, Fizz.NOTES, Fizz.HEARTS, Fizz.CRUMBS)) {
            val from = Sitter(Species.bat, stage).act(1.3f) { sleep(it, 1.3f); it.air(fizz) }.rig
            val kid = Sitter(Species.bat, stage)
            /** The middle of all of it. */
            fun height(part: Float): Float {
                kid.into(from, part, 1.3f) { pose(it, Pose.idle, Mood.happy, 1.3f) }
                kid.rig.fizzes = 1f
                if (part < .5f) assertEquals(fizz, kid.rig.fizz) else kid.rig.fizz = fizz
                val seen = kid.without(1.3f) { fizzes = 0f }
                var sum = 0f
                var n = 0
                for (i in seen.indices) if (seen[i]) {
                    sum += i / SIZE
                    n++
                }
                assertTrue("A $stage bat has $n of its $fizz at $part", n > 20)
                return sum / n + kid.rig.lift
            }
            val hung = height(0f)
            val first = height(.05f)
            assertTrue("$fizz of a $stage bat go from $hung to $first with the first frame", abs(first - hung) < 3f)
            var last = hung
            for (i in 1..50) {
                val now = height(i / 50f)
                assertTrue("$fizz of a $stage bat go from $last to $now at $i", abs(now - last) < 9f)
                last = now
            }
        }
    }

    private companion object {
        /** What somebody may have asked for hours ago. */
        val STALE = listOf(Pose.peek, Pose.wave, Pose.think, Pose.splash, Pose.cuddle, Pose.bounce)
        const val EDGE = 90f
        const val SIZE = 520
        const val MID = SIZE / 2f
        const val RAD = .017453293f
    }
}
