package dev.dyna.nullblock

import androidx.compose.runtime.Stable
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.nullblock.ui.ActiveGame
import dev.dyna.nullblock.ui.Tab

/** One finished run, in the words the family's jar understands. [runId] never repeats, so nobody can be paid twice for it. */
data class ArcadeRun(val game: ActiveGame, val mode: String, val score: Long, val activeMs: Long, val runId: String) {
    /** The game as the server spells it. */
    val source get() = game.name.lowercase()
    val seconds get() = (activeMs / 1000).coerceIn(0, 604_800).toInt()

    companion object {
        /** PURE_DAILY is every other game's DAILY. The other modes go by their own names. */
        fun mode(name: String) = if (name == "PURE_DAILY") "daily" else name.lowercase()
    }
}

/**
 * The door between the games and the house around them. The games never ask who lives there. They read these few
 * things while composing, so a new theme or a co-parent's coins arrive in the middle of a run and disturb nothing.
 */
@Stable
class ArcadeBridge(
    private val theme: () -> Theme,
    private val coins: () -> Int?,
    private val full: () -> Boolean,
    private val online: () -> Boolean,
    private val household: () -> String,
    /** Pays a finished run into the jar and says what it is worth, or null when there is nothing to pay. */
    val onRunCompleted: (ArcadeRun) -> Int?,
    val onBackToHub: () -> Unit,
    /** Told which page is being left. The games turn their own pages, so nobody outside can know. */
    val onOpenSettings: (Tab) -> Unit
) {
    /** What [dev.dyna.nullblock.data.AppTheme.MATCH_KINLING] looks like right now. */
    val kinlingTheme get() = theme()
    /** The shared jar, or null with a server that has none. */
    val householdCoins get() = coins()
    /** The jar takes no more for a while. */
    val jarFull get() = full()
    /** Coins earned away from home wait for the way back. */
    val connected get() = online()
    val householdName get() = household()
}
