package dev.dyna.kinling

import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.nullblock.ui.*
import org.junit.Assert.*
import org.junit.Test

/** The drawer full of rugs, lamps and toys, and the nursery they end up in, on every kind of screen. */
class DecorScreensTest : HouseHarness() {
    private class Look(val width: Int, val height: Int, val text: Float, val theme: Theme, val room: Room, val time: Daylight, val weather: SpaceWeather, val decor: RoomDecor,
        val species: Species = Species.panda, val asleep: Boolean = false)

    private val looks = listOf(
        Look(320, 660, 1.3f, Theme.STORYBOOK, Room.nursery, Daylight.Morning, SpaceWeather.BREEZY, RoomDecor(RugStyle.CHECKER, LampStyle.STAR_GARLAND, RoomToy.ART_EASEL)),
        Look(390, 844, 1.3f, Theme.CATPPUCCIN_MOCHA, Room.nursery, Daylight.Night, SpaceWeather.SNOWY, RoomDecor(RugStyle.STARLIGHT, LampStyle.PAPER_LANTERNS, RoomToy.GAME_NOOK), Species.bat, true),
        Look(1050, 590, 1f, Theme.COTTAGE, Room.backyard, Daylight.Evening, SpaceWeather.PETALS, RoomDecor(RugStyle.PATCHWORK, LampStyle.COZY_CANDLES, RoomToy.SNACK_TRAY)),
        Look(1050, 590, 1f, Theme.AMOLED_BLACK, Room.kitchen, Daylight.Night, SpaceWeather.RAINY, RoomDecor(RugStyle.PATCHWORK, LampStyle.STAR_GARLAND, RoomToy.BEANBAG), Species.bat, true),
        Look(390, 844, 1f, Theme.STICKERBOOK, Room.bath, Daylight.Afternoon, SpaceWeather.PETALS, RoomDecor(RugStyle.CLASSIC, LampStyle.PAPER_LANTERNS, RoomToy.TOY_BASKET), Species.otter),
    )

    private fun look(i: Int) {
        val s = looks[i]
        KinlingStore(context).apply {
            atmosphere(s.weather)
            decorate(s.room, s.decor)
        }
        val kid = mochi.copy(room = s.room, species = s.species, isSleeping = s.asleep, pose = if (s.asleep) Pose.sleep else Pose.wave, equippedAccessory = Accessory.none)
        house(s.width, s.height, s.theme, s.text, kid = kid, time = s.time) {
            home.parents = listOf(Parent("p2", "Sam", "Mama", AvatarColor.rose, Badge.heart, null))
            home.online = listOf("p2")
            idle(400)
            png("decor_${i}_nursery")
            assertEquals("the nursery", emptyList<String>(), cut())
            home.panel = Panel.Decor
            idle(700)
            png("decor_${i}_floor")
            assertEquals("the floor", emptyList<String>(), cut())
            click("Lights")
            idle(200)
            png("decor_${i}_lights")
            assertEquals("the lights", emptyList<String>(), cut())
            click("Corner")
            idle(200)
            png("decor_${i}_corner")
            assertEquals("the corner", emptyList<String>(), cut())
        }
    }

    @Test fun onASmallPhone() = look(0)
    @Test fun atNightWithABat() = look(1)
    @Test fun inAWideWindow() = look(2)
    @Test fun inADarkWindowWithABat() = look(3)
    @Test fun onAPhone() = look(4)
}
