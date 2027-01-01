package dev.dyna.kinling.ui.nursery

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*

internal fun coins(count: Int) = if (count == 1) "1 coin" else "$count coins"

/** Everybody's coins. Counts up and gives a little hop when a game pays or a treat is bought anywhere. */
@Composable
internal fun CoinPill(home: Family) {
    val coins = home.coins ?: return
    val p = palette
    val lively = LocalMotion.current == Motion.LIVELY
    val shown by animateIntAsState(coins, if (lively) tween(650) else snap(), label = "coins")
    val hop = remember { Animatable(1f) }
    var before by remember { mutableIntStateOf(coins) }
    LaunchedEffect(coins, lively) {
        if (coins != before && lively) {
            hop.snapTo(if (coins > before) 1.16f else .9f)
            hop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        }
        before = coins
        hop.snapTo(1f)
    }
    Row(
        Modifier.graphicsLayer {
                scaleX = hop.value
                scaleY = hop.value
            }
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .background(p.butter)
            .border(p.borderWidth, p.edge, CircleShape)
            .clickable(role = Role.Button) {
                home.error = null
                home.panel = Panel.Coins
                home.sound(Cue.Drop)
            }
            .semantics(mergeDescendants = true) { contentDescription = "${coins(coins)} in our jar" }
            .padding(start = 7.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Doodle("coin", Modifier.size(25.dp))
        Text(
            if (shown < 10_000) "$shown" else "${shown / 1000}k",
            style = type.labelLarge,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** When this animal is up, and how it likes to get clean. */
@Composable
internal fun RhythmChip(profile: SpeciesProfile, modifier: Modifier = Modifier, style: TextStyle = type.labelSmall) {
    val p = palette
    Row(
        modifier.background(p.card, CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${profile.sleepSchedule.title}, ${profile.bathStyle.title}"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Doodle(profile.sleepSchedule.motif, Modifier.size(18.dp))
        Text(profile.sleepSchedule.title, style = style, maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
        Doodle(profile.bathStyle.motif, Modifier.size(18.dp))
    }
}

/** The one need worth a banner right now. Gentle mentions stay with the need bars, and notes with the bell. */
internal val KidSummary.pressing
    get() = careAlerts.filter { it.rank < 2 && it.need != CareNeed.Note }.minByOrNull { it.rank }

@Composable
internal fun AlertBanner(home: Family, kid: KidSummary, alert: CareAlert) {
    val p = palette
    val egg = kid.stage == Stage.egg
    val (icon, action, target) =
        when (alert.need) {
            CareNeed.Bath -> Triple((kid.speciesProfile?.bathStyle ?: BathStyle.bubble).motif, "Bath time", Panel.Bath)
            CareNeed.Tummy -> Triple("feed", "Feed", Panel.Food)
            CareNeed.Sleep -> Triple(if (kid.speciesProfile?.sleepSchedule == SleepSchedule.basker) "sunbeam" else "moon", "Tuck in", Panel.Bedtime)
            CareNeed.Cuddle -> Triple("heart", if (egg) "Warm up" else "Cuddle", if (egg) Panel.Egg else Panel.Cuddle)
            CareNeed.Hatch -> Triple("egg", "Warm up", Panel.Egg)
            CareNeed.Play -> Triple("play", "Play", Panel.Play)
            CareNeed.Note -> Triple("note", "Read", Panel.Notes)
            CareNeed.Other -> Triple("bell", null, null)
        }
    val ground =
        when (alert.need) {
            CareNeed.Bath -> p.sky
            CareNeed.Sleep -> p.lavender
            CareNeed.Cuddle -> p.rose
            else -> p.butter
        }
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(ground)
            .border(p.borderWidth, p.edge, shape)
            .clickable(enabled = !home.busy && target != null, role = Role.Button) {
                home.error = null
                home.panel = target
                home.sound(Cue.Drop)
            }
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Doodle(icon, Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Text(alert.title, style = type.labelLarge)
            Text(alert.body, style = type.labelSmall)
        }
        if (action != null)
            Text(
                action,
                style = type.labelMedium,
                color = p.legible(p.ink, p.primary),
                modifier = Modifier.background(p.primary, CircleShape).padding(horizontal = 12.dp, vertical = 9.dp),
            )
    }
}

/** Shown instead of a cold error when someone else spent the last coins first. */
@Composable
internal fun ShortagePrompt(home: Family, missing: Shortage) {
    val p = palette
    Paper(color = p.butter) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) {
                Doodle("jar", Modifier.size(45.dp))
                Column {
                    Text("The jar needs a few more", style = type.titleLarge)
                    Text(
                        if (missing.required != null && missing.balance != null)
                            "That treat is ${coins(missing.required)}, and we have ${missing.balance}. One quick game helps."
                        else "One quick game helps.",
                        style = type.bodyMedium,
                    )
                }
            }
            Continue("Play a game to earn coins!", !home.busy) { home.playForCoins() }
        }
    }
}

/** The jar belongs to the household, so it opens without a kid as well. */
@Composable
internal fun CoinJarSheet(home: Family, wide: Boolean) = Sheet("Our coin jar", "coin", wide, {
    home.panel = null
    home.error = null
}) { CoinJar(home) }

/** What's in the jar, and where it came from. */
@Composable
private fun CoinJar(home: Family) {
    val p = palette
    val coins = home.coins ?: 0
    var recent by remember { mutableStateOf<List<WalletEvent>?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(coins) {
        try {
            val before = home.store.coinVersion
            val wallet = home.api.wallet()
            recent = wallet.recent
            failed = null
            home.balance(before, wallet.coins)
        } catch (e: ApiError) {
            if (e.status == 401) home.fail(e) else failed = e.detail
        }
    }
    Paper(color = p.butter) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Doodle("jar", Modifier.size(82.dp))
            Column {
                Text(coins(coins), style = type.headlineMedium)
                Text("Shared by everyone in ${home.session.householdName}.", style = type.bodyMedium)
            }
        }
    }
    Text("Games fill the jar, treats empty it. Toast, washcloths, naps and cuddles are always free.", style = type.bodyMedium)
    Continue("Play a game to earn coins!", !home.busy) { home.playForCoins() }
    Text("Lately", style = type.titleMedium)
    val events = recent
    when {
        failed != null -> Feedback(failed)
        events == null -> Text("Counting…", style = type.bodyMedium, color = p.quiet)
        events.isEmpty() -> Text("Nothing in or out yet.", style = type.bodyMedium, color = p.quiet)
        else -> for (event in events.take(12)) Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(event.detail, style = type.labelLarge)
                Text("${event.parentName} · ${ago(event.createdAt)}", style = type.labelSmall, color = p.quiet)
            }
            Tag(if (event.delta > 0) "+${event.delta}" else "−${-event.delta}", if (event.delta > 0) p.sage else p.peach, "coin")
        }
    }
}
