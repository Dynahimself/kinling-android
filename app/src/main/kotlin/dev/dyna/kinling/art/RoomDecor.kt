package dev.dyna.kinling.art

import dev.dyna.kinling.net.Room

/** What lies on the floor: a rug, a runner, a bath mat or a picnic blanket, depending on the room. Names are persisted. */
enum class RugStyle(val label: String, val line: String) {
    CLASSIC("Classic", "The one it has always had"),
    CHECKER("Checkered", "Gingham, like a picnic"),
    STARLIGHT("Starlight", "A night sky to stand on"),
    PATCHWORK("Patchwork", "Every scrap has a story"),
}

/** What glows after dark. Names are persisted. */
enum class LampStyle(val label: String, val line: String) {
    FAIRY_LIGHTS("Fairy lights", "Tiny bulbs that take turns"),
    PAPER_LANTERNS("Paper lanterns", "Round ones and tall ones"),
    STAR_GARLAND("Star garland", "A wish on every string"),
    COZY_CANDLES("Cozy candles", "Little flames in jam jars"),
}

/** What stands in the front corner, and what a kid would rather do because it's there. Names are persisted. */
enum class RoomToy(val label: String, val line: String, internal val prop: RoomProp?, internal val loves: HangoutActivity?) {
    CLASSIC("Just as it was", "A little of everything", null, null),
    GAME_NOOK("Game nook", "For more handheld time", RoomProp.NOOK, HangoutActivity.PLAY_GAME),
    ART_EASEL("Art easel", "For more drawing", RoomProp.EASEL, HangoutActivity.DOODLE_READ),
    SNACK_TRAY("Snack tray", "For more nibbling", RoomProp.TRAY, HangoutActivity.SNACK),
    TOY_BASKET("Toy basket", "For more playing", RoomProp.BASKET, HangoutActivity.PLAY_TOY),
    BEANBAG("Beanbag", "For more lounging", RoomProp.BEANBAG, HangoutActivity.LOUNGE_VIBE),
}

/** How a family has done up one room. Whatever it never touched stays [classic]. */
data class RoomDecor(val rug: RugStyle, val lamp: LampStyle, val toy: RoomToy) {
    /** Everything there is to know about it, for a drawer in the store and for telling two widgets apart. */
    val code get() = "${rug.name} ${lamp.name} ${toy.name}"

    companion object {
        private val classics = Room.entries.map { RoomDecor(RugStyle.CLASSIC, own(it), RoomToy.CLASSIC) }

        /** The lights that came with the room. */
        private fun own(room: Room) = when (room) {
            Room.nursery, Room.kitchen -> LampStyle.FAIRY_LIGHTS
            Room.bath -> LampStyle.COZY_CANDLES
            Room.backyard -> LampStyle.PAPER_LANTERNS
        }

        fun classic(room: Room) = classics[room.ordinal]

        /** Reads [code] back. A word it doesn't know only costs that one thing. */
        fun read(room: Room, code: String?): RoomDecor {
            val words = code.orEmpty().split(' ')
            val classic = classic(room)
            return RoomDecor(
                RugStyle.entries.find { it.name == words.getOrNull(0) } ?: classic.rug,
                LampStyle.entries.find { it.name == words.getOrNull(1) } ?: classic.lamp,
                RoomToy.entries.find { it.name == words.getOrNull(2) } ?: classic.toy,
            )
        }
    }
}
