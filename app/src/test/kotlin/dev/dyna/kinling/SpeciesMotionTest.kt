package dev.dyna.kinling

import android.graphics.*
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import java.lang.management.ManagementFactory
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpeciesMotionTest : TidyLooper() {
    /** One animal that does as it's told. */
    private class Actor(species: Species, val stage: Stage = Stage.toddler, mood: Mood = Mood.happy, gear: Accessory = Accessory.none, p: Palette = Storybook, coat: Coat = Coat.classic) {
        val motion = SpeciesMotion(species, stage)
        val rig = Rig()
        private val mood = mood
        val art = KinlingArt(Portrait(species, coat, stage, mood, Pose.idle, gear, 60), p)

        fun act(t: Float, deed: SpeciesMotion.(Rig) -> Unit): Actor {
            motion.fresh(rig, mood, t)
            motion.deed(rig)
            return this
        }

        /** In a cell 230 wide, with room around it. */
        fun draw(c: Canvas, t: Float, scale: Float = .6f) = art.draw(c, rig, 115f, 206f, scale, t)
    }

    private fun sheet(name: String, p: Palette = Storybook, moments: FloatArray = floatArrayOf(.3f, .7f), stage: (Species) -> Stage = { Stage.entries[1 + it.ordinal % 4] }, gear: (Species) -> Accessory = { Accessory.none }, deed: SpeciesMotion.(Rig, Float, Float) -> Unit) {
        val cols = 7
        val n = Species.entries.size * moments.size
        grid(name, cols, (n + cols - 1) / cols, 230, 262, n, p) { i ->
            val species = Species.entries[i / moments.size]
            val u = moments[i % moments.size]
            val t = 1.3f + u * 3
            Actor(species, stage(species), gear = gear(species), p = p).act(t) { deed(it, u, t) }.draw(this, t)
            "$species ${stage(species)}"
        }
    }

    @Test
    fun hangingOut() {
        val tot: (Species) -> Stage = { Stage.toddler }
        sheet("motion_game", stage = tot) { r, u, t -> game(r, u, 0, t) }
        sheet("motion_read", moments = floatArrayOf(.3f, .86f), stage = { Stage.little_kid }) { r, u, t -> read(r, u, 0, t) }
        sheet("motion_doodle", moments = floatArrayOf(.5f, .9f), stage = tot) { r, u, t -> doodle(r, u, t) }
        sheet("motion_snack", moments = floatArrayOf(.05f, .58f), stage = tot) { r, u, t -> snack(r, u, 0, t, treat(0)) }
        sheet("motion_toy", stage = tot) { r, u, t -> play(r, toy(Room.nursery, 0), u, 0, t) }
        // And whoever has coils instead of a back, in all it can wear there.
        val gears = listOf(Accessory.none, Accessory.tiny_overalls, Accessory.explorer_pack)
        grid("motion_watch", 7, 5, 230, 262, 35) { i ->
            val species = if (i < 26) Species.entries[i / 2] else Species.snake
            val stage = if (i < 26) Stage.toddler else Stage.entries[2 + (i - 26) / 3]
            val gear = if (i < 26) Accessory.none else gears[(i - 26) % 3]
            val u = if (i < 26 && i % 2 == 1) .76f else .2f
            val t = 1.3f + u * 3
            Actor(species, stage, gear = gear).act(t) { watch(it, u, 0, t, false) }.draw(this, t)
            if (i < 26) "$species $stage" else "$stage ${if (gear == Accessory.none) "" else gear.name.substringAfter('_')}"
        }
        sheet("motion_groom", moments = floatArrayOf(.22f, .72f), stage = tot) { r, u, t -> groom(r, u, 0, t) }
        sheet("motion_lounge", stage = tot) { r, u, t -> lounge(r, u, 0, t) }
    }

    /** What needs a closer look. */
    @Test
    fun closely() {
        val deeds = listOf<Pair<Species, SpeciesMotion.(Rig, Float) -> Unit>>(
            Species.red_panda to { r, t -> lounge(r, .3f, 0, t) },
            Species.red_panda to { r, t -> groom(r, .7f, 0, t) },
            Species.chinchilla to { r, t -> sleep(r, t) },
            Species.fox to { r, t -> watch(r, .2f, 0, t, false) },
            Species.froglet to { r, t -> snack(r, .215f, 0, t, Prop.BUG) },
            Species.kitten to { r, t -> game(r, .3f, 0, t) },
            Species.otter to { r, t -> play(r, Prop.PEBBLE, .17f, 0, t) },
            Species.bat to { r, t -> walk(r, .78f, 1f, t) },
        )
        grid("motion_close", 4, 2, 400, 440) { i ->
            val actor = Actor(deeds[i].first).act(1.7f) { deeds[i].second(this, it, 1.7f) }
            actor.art.draw(this, actor.rig, 200f, 350f, 1f, 1.7f)
            deeds[i].first.name
        }
    }

    private fun between(species: Species, stage: Stage, part: Float, from: SpeciesMotion.(Rig) -> Unit, to: SpeciesMotion.(Rig) -> Unit): Actor {
        val before = Actor(species, stage).act(1.3f, from).rig
        return Actor(species, stage).act(1.3f, to).apply { rig.mix(before, part) }
    }

    /** From one thing to the next, a few frames at a time: where a wing, a leg or a coil could be in two places at once. */
    @Test
    fun inBetween() {
        val parts = floatArrayOf(0f, .2f, .35f, .45f, .55f, .65f, .8f, 1f)
        val puppies = floatArrayOf(.485f, .5f, .51f, .52f, .7f, .9f, .915f, .93f)
        val rows = listOf<Pair<String, (Int) -> Actor>>(
            "bat to flutter" to { i -> Actor(Species.bat).apply { act(1.3f) { lounge(it, .3f, 0, 1.3f) }; val from = Rig().also { it.copy(rig) }; act(1.3f) { walk(it, 1.3f, 1f, 1.3f) }; rig.mix(from, parts[i]) } },
            "bat to peek" to { i -> Actor(Species.bat, Stage.big_kid, gear = Accessory.explorer_pack).apply { act(1.3f) { rest(it, Mood.happy, 1.3f) }; val from = Rig().also { it.copy(rig) }; act(1.3f) { peek(it, 1.3f) }; rig.mix(from, parts[i]) } },
            "bat cuddle" to { i -> Actor(Species.bat, Stage.entries[1 + i % 4], gear = if (i < 4) Accessory.cozy_scarf else Accessory.explorer_pack).act(.3f + i * .37f) { pose(it, Pose.cuddle, Mood.happy, .3f + i * .37f) } },
            "puppy" to { i -> Actor(Species.puppy).act(puppies[i] * 3.7f) { groom(it, puppies[i], 0, puppies[i] * 3.7f) } },
            "puppy baby" to { i -> Actor(Species.puppy, Stage.baby).act(puppies[i] * 3.7f) { groom(it, puppies[i], 0, puppies[i] * 3.7f) } },
            "puppy disturbed" to { i -> Actor(Species.puppy, Stage.big_kid).apply { act(2.6f) { groom(it, .7f, 0, 2.6f) }; val from = Rig().also { it.copy(rig) }; act(2.6f) { pose(it, Pose.cuddle, Mood.happy, 2.6f) }; rig.mix(from, parts[i]) } },
            "baby to bounce" to { i -> between(Species.puppy, Stage.baby, parts[i], { groom(it, .7f, 0, 2.6f) }) { pose(it, Pose.bounce, Mood.happy, 2.6f) } },
            "baby to cuddle" to { i -> between(Species.puppy, Stage.baby, parts[i], { groom(it, .7f, 0, 2.6f) }) { pose(it, Pose.cuddle, Mood.happy, 2.6f) } },
            "puppy to walk" to { i -> between(Species.puppy, Stage.toddler, parts[i], { groom(it, .7f, 0, 2.6f) }) { walk(it, 2.05f, 1f, 2.6f) } },
            "game to walk" to { i -> between(Species.puppy, Stage.toddler, parts[i], { game(it, .3f, 0, 2.6f) }) { walk(it, 2.55f, 1f, 2.6f) } },
            "bat game" to { i -> Actor(Species.bat, Stage.entries[1 + i % 4]).act(1.3f) { game(it, if (i < 4) .3f else .9f, 0, 1.3f) } },
            "bat read" to { i -> Actor(Species.bat, Stage.entries[1 + i % 4]).act(1.3f) { read(it, if (i < 4) .3f else .84f, 0, 1.3f) } },
            "bat doodle" to { i -> Actor(Species.bat, Stage.entries[1 + i % 4]).act(1.3f) { doodle(it, if (i < 4) .5f else .9f, 1.3f) } },
            "bat to lounge" to { i -> between(Species.bat, Stage.baby, parts[i], { game(it, .3f, 0, 1.3f) }) { lounge(it, .3f, 0, 1.3f) } },
            "bat to sleep" to { i -> between(Species.bat, Stage.little_kid, parts[i], { read(it, .3f, 0, 1.3f) }) { sleep(it, 1.3f) } },
            "blocks to bed" to { i -> between(Species.bat, Stage.toddler, parts[i], { play(it, Prop.BLOCKS, .6f, 0, 1.3f) }) { sleep(it, 1.3f) } },
            "blocks" to { i -> between(Species.bear, Stage.entries[1 + i % 2], parts[i], { rest(it, Mood.happy, 1.3f) }) { play(it, Prop.BLOCKS, .6f, 0, 1.3f) } },
            "yarn" to { i -> between(Species.kitten, Stage.entries[1 + i % 2], parts[i], { play(it, Prop.YARN, .1f, 0, 1.3f) }) { rest(it, Mood.happy, 1.3f) } },
            "snake to peek" to { i -> Actor(Species.snake, Stage.entries[1 + i % 2 * 3]).apply { act(1.3f) { rest(it, Mood.happy, 1.3f) }; val from = Rig().also { it.copy(rig) }; act(1.3f) { peek(it, 1.3f) }; rig.mix(from, parts[i]) } },
            "tail" to { i -> Actor(Species.red_panda, Stage.entries[2 + i % 3]).act(1.7f) { if (i < 4) lounge(it, .3f, 0, 1.7f) else groom(it, .7f, 0, 1.7f) } },
            "walk to window" to { i -> between(Species.fox, Stage.toddler, parts[i], { walk(it, 1.3f, -1f, 1.3f) }) { watch(it, .02f, 0, 1.3f, false) } },
            "snake to window" to { i -> between(Species.snake, Stage.toddler, parts[i], { walk(it, 1.3f, -1f, 1.3f) }) { watch(it, .02f, 0, 1.3f, false) } },
            "snake hears" to { i -> Actor(Species.snake).act(1.3f) { walk(it, 1.3f, 1f, 1.3f); notice(it, -1f, -.4f, i / 7f, .6f) } },
            "penguin hears" to { i -> Actor(Species.penguin).act(1.3f) { quirk(it, .45f, 1f, 1.3f); notice(it, -1f, -.4f, i / 7f, .6f) } },
            "panda startled" to { i -> Actor(Species.red_panda).act(1.3f) { watch(it, .2f, 0, 1.3f, false); notice(it, 1f, -.4f, i / 7f, .6f) } },
            "penguin startled" to { i -> Actor(Species.penguin).act(1.3f) { lounge(it, .2f, 0, 1.3f); notice(it, 1f, -.4f, i / 7f, .6f) } },
            "bat wakes up" to { i -> between(Species.bat, Stage.toddler, parts[i] * .6f, { sleep(it, 1.3f) }) { rest(it, Mood.happy, 1.3f) } },
            "bat stops gaming" to { i -> between(Species.bat, Stage.toddler, parts[i] * .6f, { game(it, .86f, 0, 1.3f) }) { walk(it, 1.3f, 1f, 1.3f) } },
            "egg" to { i -> Actor(Species.fox, Stage.egg).apply { rig.clear(); motion.snuggle(rig, i > 3, .2f + i * .27f) } },
        )
        grid("motion_between", 8, rows.size, 230, 262, rows.size * 8) { i ->
            val actor = rows[i / 8].second(i % 8)
            actor.draw(this, 1.3f + i % 8 * .1f)
            "${rows[i / 8].first} ${i % 8}"
        }
    }

    @Test
    fun asleep() {
        for (p in listOf(Storybook, Theme.CATPPUCCIN_MOCHA.palette())) grid("motion_sleep_${if (p.isDark) "dark" else "light"}", 7, 4, 230, 262, 26, p) { i ->
            val species = Species.entries[i % 13]
            val stage = if (i < 13) Stage.toddler else if (i % 2 == 0) Stage.baby else Stage.big_kid
            val actor = Actor(species, stage, p = p)
            actor.motion.sleep(actor.rig, 1f)
            actor.draw(this, 1f)
            "$species $stage"
        }
    }

    /** Nobody takes its hat off to sleep, or its scarf. */
    @Test
    fun dressedForBed() {
        val gears = listOf(Accessory.cozy_scarf, Accessory.explorer_pack, Accessory.star_beanie)
        grid("motion_sleep_dressed", 7, 6, 230, 262, 39) { i ->
            val species = Species.entries[i % 13]
            val stage = if (i % 2 == 0) Stage.baby else Stage.little_kid
            KinlingArt(Portrait(species, Coat.classic, stage, Mood.shy, Pose.sleep, gears[i / 13], 47), Storybook).draw(this, 230f, 230f, .31f)
            "$species $stage"
        }
    }

    @Test
    fun gettingAround() {
        for ((part, species) in Species.entries.chunked(7).withIndex()) grid("motion_walk_$part", 6, species.size, 260, 240, species.size * 6) { i ->
            val actor = Actor(species[i / 6])
            val u = (i % 6) / 6f
            val t = .4f + u * actor.motion.beat
            actor.act(t) { walk(it, 2 + u, 1f, t) }
            actor.art.draw(this, actor.rig, 130f, 186f, .5f, t)
            "${species[i / 6]} ${i % 6}"
        }
        for ((way, name) in listOf(1f to "motion_quirk", -1f to "motion_quirk_left")) for ((part, species) in Species.entries.chunked(7).withIndex()) grid("${name}_$part", 6, species.size, 260, 240, species.size * 6) { i ->
            val actor = Actor(species[i / 6])
            val u = .08f + (i % 6) / 6.6f
            val t = .4f + u * 2
            actor.act(t) { quirk(it, u, way, t, .6f) }
            actor.art.draw(this, actor.rig, 130f, 186f, .5f, t)
            "${species[i / 6]} ${(u * 100).toInt()}"
        }
    }

    /** A bat looks at what is tapped in any corner: on its feet, halfway over, and hanging by them. */
    @Test
    fun lookingAround() = grid("motion_bat_glance", 4, 3, 260, 260, 12) { i ->
        val dir = if (i % 2 == 0) -1f else 1f
        val high = if (i % 4 < 2) -1f else 1f
        val roll = i / 4 * 90f
        val actor = Actor(Species.bat)
        actor.act(1.1f) {
            game(it, .3f, 0, 1.1f)
            it.prop = Prop.NONE
            it.roll = roll
            notice(it, dir, high, 1f, .6f)
        }
        actor.art.draw(this, actor.rig, 130f, 196f, .5f, 1.1f)
        "${roll.toInt()}: ${if (high < 0f) "top" else "bottom"} ${if (dir < 0f) "left" else "right"}"
    }

    /** Plain numbers in, or the test itself would have to wrap up every one of them. */
    private fun interface Deed {
        fun SpeciesMotion.go(r: Rig, u: Float, loop: Int, t: Float)
    }

    private val activities = listOf<Pair<HangoutActivity, Deed>>(
        HangoutActivity.WANDER to Deed { r, u, loop, t -> walk(r, loop + u, 1f, t) },
        HangoutActivity.PLAY_GAME to Deed { r, u, loop, t -> game(r, u, loop, t) },
        HangoutActivity.PLAY_TOY to Deed { r, u, loop, t -> play(r, toy(Room.entries[loop % 4], loop), u, loop, t) },
        HangoutActivity.DOODLE_READ to Deed { r, u, loop, t -> if (loop % 2 == 0) read(r, u, loop, t) else doodle(r, u, t) },
        HangoutActivity.SNACK to Deed { r, u, loop, t -> snack(r, u, loop, t, treat(loop)) },
        HangoutActivity.WINDOW_WATCH to Deed { r, u, loop, t -> watch(r, u, loop, t, loop % 2 == 1) },
        HangoutActivity.GROOM_STRETCH to Deed { r, u, loop, t -> groom(r, u, loop, t) },
        HangoutActivity.LOUNGE_VIBE to Deed { r, u, loop, t -> lounge(r, u, loop, t) },
    )

    /** A scarf on the way somewhere: behind a penguin on its belly and a snake on its track, whichever way they go. */
    @Test
    fun wrappedUpOnTheWay() = grid("motion_scarves", 4, 5, 300, 220, 20) { i ->
        if (i >= 16) {
            // The same belly in something with a hem at either end.
            val actor = Actor(Species.penguin, Stage.entries[i - 15], gear = Accessory.tiny_overalls).act(.4f) { quirk(it, .4f, if (i % 2 == 0) 1f else -1f, .4f) }
            actor.art.draw(this, actor.rig, 150f, 150f, .55f, .4f)
            return@grid "overalls ${actor.stage}"
        }
        val species = if (i / 4 % 2 == 0) Species.penguin else Species.snake
        val way = if (i % 2 == 0) 1f else -1f
        val u = if (i % 4 < 2) .4f else .62f
        val actor = Actor(species, Stage.entries[1 + i / 8 * 2 + i % 4 / 2], gear = Accessory.cozy_scarf)
        actor.act(u) { if (species == Species.penguin) quirk(it, u, way, u) else walk(it, 2 + u, way, u) }
        actor.art.draw(this, actor.rig, 150f, 150f, .55f, u)
        "$species ${actor.stage} ${if (way > 0) "right" else "left"}"
    }

    /** Everybody, doing everything: one line each. */
    @Test
    fun everybodyDoesEverything() {
        val moments = floatArrayOf(.78f, .3f, .36f, .5f, .07f, .3f, .7f, .4f)
        for (p in listOf(Storybook, Theme.CATPPUCCIN_MOCHA.palette())) grid("hangout_all_${if (p.isDark) "dark" else "light"}", 8, 13, 216, 236, 104, p) { i ->
            val species = Species.entries[i / 8]
            val (what, deed) = activities[i % 8]
            val loop = if (what == HangoutActivity.PLAY_TOY && i / 8 % 3 != 2) i / 8 % 3 * 3 else 2
            val u = moments[i % 8]
            val t = 1.3f + u * 3
            val actor = Actor(species, Stage.entries[1 + i / 8 % 4], coat = Coat.entries[i / 8 % 6], p = p).act(t) { r -> with(deed) { go(r, u, loop, t) } }
            // Under the same kind of ceiling as in a room.
            if (actor.rig.ground != Ground.PERCH) Silhouette(species, actor.stage).keep(actor.rig, -190f, 190f, 304f - 170f / .55f, 340f)
            actor.art.draw(this, actor.rig, 108f, 184f, .55f, t)
            "$species ${what.name.substringAfter('_').lowercase()}"
        }
    }

    /** On the home screen, where nobody moves but everybody is still itself. */
    @Test
    fun onTheHomeScreen() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        for (dark in listOf(false, true)) grid("widget_species_${if (dark) "dark" else "light"}", 4, 4, 380, 250, 14, if (dark) Theme.CATPPUCCIN_MOCHA.palette() else Storybook) { i ->
            val species = Species.entries[i % 13]
            val kid = mochi.copy(species = species, coat = Coat.entries[i % 6], stage = Stage.entries[1 + i % 4], room = Room.entries[i % 4], mood = Mood.happy,
                pose = if (dark && i % 2 == 0) Pose.sleep else Pose.entries[i % Pose.entries.size], equippedAccessory = Accessory.none)
            val snapshot = kid.snapshot("2026-12-28T10:00:00Z")
            val image = dev.dyna.kinling.widget.WidgetRenderer.render(app, snapshot, if (dark) Theme.CATPPUCCIN_MOCHA else Theme.STORYBOOK, 360, 190, if (dark) Daylight.Night else Daylight.Morning)
            drawBitmap(image, 10f, 10f, null)
            "$species ${kid.pose}"
        }
    }

    /** Behind curtains, next to a tower and under the stars: a hiding, a watching, a catching and a happy one of each. */
    @Test
    fun atPlay() {
        val acts = listOf(Act.PEEK, Act.FOLLOW, Act.SNATCH, Act.CHEER)
        for ((part, species) in Species.entries.chunked(7).withIndex()) grid("motion_games_$part", 8, species.size, 200, 230, species.size * 8) { i ->
            val kid = species[i / 8]
            val act = acts[i % 8 / 2]
            val art = KinlingArt(Portrait(kid, Coat.classic, Stage.entries[1 + i / 8 % 4], Mood.happy), Storybook)
            art.look(if (i % 2 == 0) -.8f else .8f, -.7f)
            translate(15f, 12f)
            art.draw(this, 170f, 170f, if (i % 2 == 0) 1.1f else 1.31f, act = act)
            "$kid ${act.name.lowercase()}"
        }
    }

    /** At home, where the light and the furniture are. */
    @Test
    fun atHome() {
        for (p in listOf(Storybook, Theme.CATPPUCCIN_MOCHA.palette())) grid("hangout_rooms_${if (p.isDark) "dark" else "light"}", 4, 5, 470, 290, 20, p) { i ->
            val species = Species.entries[i % 13]
            val room = Room.entries[i % 4]
            val light = if (p.isDark) Daylight.Night else Daylight.Afternoon
            val stage = Stage.entries[1 + i % 4]
            val kid = Portrait(species, Coat.entries[i % 6], stage, Mood.happy, if (i >= 16) Pose.sleep else Pose.idle)
            val hangout = Hangout(species, stage, i)
            hangout.mind(room, light, kid, false)
            hangout.stage(460f, 240f, 14f, 39f)
            var t = 0f
            hangout.settle(t)
            val wanted = HangoutActivity.entries[(i * 3 + 1) % 8]
            while (i < 16 && t < 500f && (hangout.director.activity != wanted || hangout.director.travelling(t) || hangout.director.along(t) !in .3f..0.5f) || t < 5f) {
                t += .05f
                hangout.settle(t)
            }
            val art = RoomArt(room, light, p)
            translate(5f, 5f)
            clipRect(0f, 0f, 460f, 240f)
            art.draw(this, 460f, 240f, t)
            KinlingArt(kid, p).draw(this, hangout.rig, hangout.x, hangout.y, hangout.size, t)
            if (art.closer) art.drawNear(this, 460f, 240f, t)
            "$species: ${hangout.caption}"
        }
    }

    /** Thirty times a second for as long as the nursery is open: none of it may leave anything behind. */
    @Test
    fun movingAllocatesNothing() {
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().id
        val image = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val deeds = activities.map { it.first.name to it.second } + listOf<Pair<String, Deed>>(
            "sleep" to Deed { r, _, _, t -> sleep(r, t) },
            "quirk" to Deed { r, u, _, t -> quirk(r, u, 1f, t) },
            "pose" to Deed { r, _, loop, t -> pose(r, Pose.entries[loop % Pose.entries.size], Mood.happy, t) },
            "notice" to Deed { r, u, _, t -> notice(r, .8f, -.4f, 1f, u * 2) },
            "follow" to Deed { r, _, _, t -> follow(r, t, .6f, -.5f, .8f) },
            "snatch" to Deed { r, _, _, t -> snatch(r, t, .6f) },
            "peek" to Deed { r, _, _, t -> peek(r, t) },
            "cheer" to Deed { r, _, _, t -> cheer(r, t) },
        )
        val worst = mutableListOf<String>()
        val spent = LongArray(48)
        for (species in Species.entries) {
            val p = if (species.ordinal % 2 == 0) Storybook else Theme.CATPPUCCIN_MOCHA.palette()
            val actor = Actor(species, Stage.entries[1 + species.ordinal % 4], gear = Accessory.entries[species.ordinal % Accessory.entries.size], p = p)
            val eggs = Actor(species, Stage.egg, p = p)
            for ((name, deed) in deeds) {
                fun frame(k: Int) {
                    val u = (k % 24) / 24f
                    val t = 1f + k * .131f
                    actor.motion.fresh(actor.rig, Mood.happy, t)
                    with(deed) { actor.motion.go(actor.rig, u, k / 24, t) }
                    actor.art.draw(canvas, actor.rig, 60f, 110f, .35f, t)
                }
                // Once through all of it, so every picture has been parsed.
                for (k in 0 until 96) frame(k)
                for (k in spent.indices) {
                    val before = threads.getThreadAllocatedBytes(me)
                    frame(k)
                    spent[k] = threads.getThreadAllocatedBytes(me) - before
                }
                spent.sort()
                if (spent[spent.size / 2] != 0L || spent.average() >= 64) worst += "$species $name: median ${spent[spent.size / 2]}, mean ${spent.average()}"
            }
            for (play in EggPlay.entries) {
                fun frame(k: Int) {
                    eggs.rig.clear()
                    eggs.motion.egg(eggs.rig, play, (k % 24) / 24f, k / 24, k * .1f)
                    eggs.art.draw(canvas, eggs.rig, 60f, 110f, .35f, k * .1f)
                }
                for (k in 0 until 60) frame(k)
                for (k in spent.indices) {
                    val before = threads.getThreadAllocatedBytes(me)
                    frame(k)
                    spent[k] = threads.getThreadAllocatedBytes(me) - before
                }
                spent.sort()
                if (spent[spent.size / 2] != 0L || spent.average() >= 64) worst += "$species egg $play: median ${spent[spent.size / 2]}, mean ${spent.average()}"
            }
        }
        image.recycle()
        assertEquals("Somebody leaves something behind", emptyList<String>(), worst)
    }

    /** The whole engine the way the nursery runs it: plans, blends, glances and all. New words once per activity are all it may cost. */
    @Test
    fun hangingOutAllocatesNothing() {
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().id
        val image = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        for (species in Species.entries) {
            val kid = Portrait(species, Coat.classic, Stage.little_kid)
            val art = KinlingArt(kid, Storybook)
            val hangout = Hangout(species, kid.stage, 3)
            val impulse = RoomImpulse()
            hangout.mind(Room.nursery, Daylight.Afternoon, kid, false)
            hangout.stage(160f, 90f, 6f, 15f)
            var t = 0f
            fun frame() {
                t += .1f
                impulse.settle(t)
                hangout.settle(t, impulse)
                art.draw(canvas, hangout.rig, hangout.x, hangout.y, hangout.size, t)
            }
            impulse.tap(RoomProp.WINDOW)
            repeat(1500) { frame() }
            val spent = LongArray(900)
            for (k in spent.indices) {
                if (k % 200 == 0) impulse.tap(RoomProp.WINDOW)
                val before = threads.getThreadAllocatedBytes(me)
                frame()
                spent[k] = threads.getThreadAllocatedBytes(me) - before
            }
            spent.sort()
            assertEquals("$species, most of the time", 0L, spent[spent.size * 9 / 10])
            assertTrue("$species averages ${spent.average()}", spent.average() < 64)
        }
        image.recycle()
    }
}
