package dev.dyna.nullblock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.ui.Doodle
import dev.dyna.nullblock.ArcadeBridge
import dev.dyna.nullblock.ui.components.Glyph
import dev.dyna.nullblock.ui.components.GlyphIcon
import dev.dyna.nullblock.ui.components.IconKey
import dev.dyna.nullblock.ui.components.Segmented
import dev.dyna.nullblock.ui.game.GOLDEN
import dev.dyna.nullblock.ui.theme.LocalPalette
import dev.dyna.nullblock.ui.theme.LocalTap
import dev.dyna.nullblock.ui.theme.Type

private val SIDE = 38.dp
private val round = RoundedCornerShape(11.dp)

/** What the board and its lab are called where the house's own tabs lie around them. */
private val Tab.word get() = if (this == Tab.PLAY) "Play" else "Lab"

/**
 * The arcade's one line of its own inside the house: out to the hub, over to the lab, the family's jar and the arcade's
 * settings. Where the tabs would be, the house has its own.
 */
@Composable
internal fun ArcadeBar(tab: Tab, bridge: ArcadeBridge, onTurn: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val tap = LocalTap.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val roomy = maxWidth / LocalDensity.current.fontScale >= 270.dp
        Row(Modifier.fillMaxWidth().height(SIDE), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Row(Modifier.fillMaxHeight().widthIn(min = SIDE).clip(round).background(p.surface)
                .clickable(role = Role.Button) {
                    tap()
                    bridge.onBackToHub()
                }.semantics(mergeDescendants = true) { contentDescription = "Back to all games" }
                .padding(start = if (roomy) 7.dp else 0.dp, end = if (roomy) 11.dp else 0.dp),
                Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                GlyphIcon(Glyph.BACK, p.text, side = 18.dp)
                if (roomy) Text("Hub", style = Type.key, color = p.text, maxLines = 1, softWrap = false)
            }
            Segmented(listOf(Tab.PLAY, Tab.TELEMETRY), tab, onTurn, Modifier.weight(1f), height = SIDE, fitted = true,
                icon = { it.glyph }) { it.word }
            Jar(bridge)
            IconKey(Glyph.SETTINGS, "Arcade settings", bridge.onOpenSettings, side = SIDE)
        }
    }
}

/** The very jar of the nursery, a tap away. Only this reads it, so a co-parent's coins never touch the board. */
@Composable
private fun Jar(bridge: ArcadeBridge) {
    val coins = bridge.householdCoins ?: return
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    // It speaks with the house's own voice, so it needs no tap of the arcade's.
    Row(Modifier.fillMaxHeight().clip(shape).background(p.wash(p.gilt, GOLDEN)).border(1.dp, p.gilt.copy(alpha = .6f), shape)
        .clickable(role = Role.Button, onClickLabel = "Open our coin jar", onClick = bridge.onOpenJar)
        .semantics(mergeDescendants = true) { contentDescription = "${grouped(coins.toLong())} coins in the jar" }
        .padding(start = 6.dp, end = 9.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Doodle("coin", Modifier.size(20.dp))
        Text(if (coins < 10_000) "$coins" else "${coins / 1000}k", style = Type.key, color = p.text, maxLines = 1, softWrap = false,
            modifier = Modifier.clearAndSetSemantics { })
    }
}
