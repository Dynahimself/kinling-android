package dev.dyna.kinling.ui.adopt

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.Host
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import dev.dyna.nullblock.ui.components.shrunk

@Composable
internal fun AdoptScreen(
    busy: Boolean,
    error: String?,
    back: () -> Unit,
    nature: (Species) -> SpeciesProfile? = { null },
    submit: (Adopt) -> Unit,
) {
    val p = palette
    var name by rememberSaveable { mutableStateOf("") }
    var species by rememberSaveable { mutableStateOf(Species.panda) }
    var coat by rememberSaveable { mutableStateOf(Coat.classic) }
    var spark by rememberSaveable { mutableStateOf(Spark.gentle) }
    var egg by rememberSaveable { mutableStateOf(false) }
    val kid =
        Portrait(
            species,
            coat,
            if (egg) Stage.egg else Stage.baby,
            when (spark) {
                Spark.gentle -> Mood.cozy
                Spark.curious -> Mood.curious
                Spark.chaotic -> Mood.excited
                Spark.dreamy -> Mood.sleepy
                Spark.bold -> Mood.proud
            },
        )
    BackHandler { if (!busy) back() }
    BoxWithConstraints(Modifier.widthIn(max = 980.dp).fillMaxSize().padding(horizontal = 15.dp)) {
        val wide = Host.wide(maxWidth.value, maxHeight.value)
        val previewHeight =
            if (wide) (maxHeight * .65f).coerceAtMost(388.dp)
            else (maxHeight * .205f).coerceAtMost(227.dp)
        val preview: @Composable (Modifier) -> Unit = { mod ->
            Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Adopt a Kinling",
                    style = type.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Paper {
                    Playroom(
                        Room.nursery,
                        Daylight.Morning,
                        kid,
                        Modifier.fillMaxWidth().height(previewHeight),
                        act = Act.ROAM,
                    )
                }
                nature(species)?.let { Nature(it) }
            }
        }
        val choices: @Composable (Modifier) -> Unit = { mod ->
            Column(
                mod.verticalScroll(rememberScrollState()).padding(vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Field("Name", name, "What shall we call you?", !busy) { name = it }
                Text("Species  ·  ${species.label()}", style = type.labelLarge)
                SpeciesGrid(species) { species = it }
                Text("Coat  ·  ${coat.label()}", style = type.labelLarge)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (item in Coat.entries) {
                        val active = coat == item
                        val color = Color(P.coat[item.ordinal])
                        Box(
                            Modifier.size(45.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    if (active) 3.dp else 1.dp,
                                    if (active) p.ink else p.edge,
                                    CircleShape,
                                )
                                .semantics {
                                    selected = active
                                    contentDescription = item.label()
                                }
                                .clickable(role = Role.RadioButton) { coat = item },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (active) BadgeArt(Badge.heart, Modifier.size(27.dp), p.card)
                        }
                    }
                }
                Text("Starting spark", style = type.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (item in Spark.entries) Pill(
                        item.label(),
                        item == spark,
                        ground = p.tints[item.ordinal],
                        compact = true,
                    ) {
                        spark = item
                    }
                }
                Text("How shall we meet?", style = type.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Pill("Start as an egg", egg) { egg = true }
                    Pill("Hatch ready", !egg) { egg = false }
                }
                Text(
                    if (egg) "Keep your egg warm together until it’s time to hatch."
                    else "Welcome a little one straight into your arms.",
                    color = p.quiet,
                    style = type.bodyMedium,
                )
                Feedback(error)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BackLink("Back") { if (!busy) back() }
                    Box(Modifier.weight(1f)) {
                        Continue(
                            if (busy) "Getting ready…" else "Bring them home",
                            !busy && name.isNotBlank(),
                        ) {
                            submit(Adopt(name.trim(), species, coat, spark, egg))
                        }
                    }
                }
            }
        }
        if (wide) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                preview(Modifier.weight(.94f))
                choices(Modifier.weight(1f))
            }
        } else {
            Column {
                if (this@BoxWithConstraints.maxHeight >= 380.dp) preview(Modifier.fillMaxWidth())
                choices(Modifier.weight(1f))
            }
        }
    }
}

/** What living with this animal is really like, before anyone commits to it. */
@Composable
private fun Nature(profile: SpeciesProfile) {
    val p = palette
    Column(
        Modifier.fillMaxWidth().padding(top = 3.dp).semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(profile.sleepSchedule.title, p.lavender, profile.sleepSchedule.motif)
            Tag(profile.bathStyle.title, p.sky, profile.bathStyle.motif)
        }
        Text(profile.careTip, style = type.labelLarge, textAlign = TextAlign.Center)
    }
}

private val words = Species.entries.flatMap { it.label().split(' ') }

@Composable
private fun SpeciesGrid(species: Species, change: (Species) -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(17.dp)
    val gap = 5.dp
    val inset = 6.dp
    // Reserve four em for the widest single word. "Red panda" can wrap at its space.
    val minWidth = with(LocalDensity.current) { type.labelSmall.fontSize.toDp() * 4 + inset * 2 }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + gap) / (minWidth + gap)).toInt().coerceIn(1, 5)
        val pitch = (maxWidth + gap) / columns
        // And no word is ever broken in two, however little is left for it.
        val labelStyle = shrunk(words, type.labelSmall, pitch - gap - inset * 2)
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (row in Species.entries.chunked(columns)) Row(
                Modifier.width(pitch * row.size - gap).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (animal in row) {
                    val active = species == animal
                    Column(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(if (active) p.chosen else p.card)
                            .border(
                                if (active) 2.5.dp else p.borderWidth,
                                if (active) p.primary else p.edge,
                                shape,
                            )
                            .semantics {
                                selected = active
                                contentDescription = animal.label()
                            }
                            .clickable(role = Role.RadioButton) { change(animal) }
                            .padding(horizontal = inset, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Kinling(
                            Portrait(animal),
                            Modifier.fillMaxWidth().height(57.dp).clip(shape),
                            frozen,
                        )
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(animal.label(), style = labelStyle, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
