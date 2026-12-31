package dev.dyna.kinling.data

import android.content.Context
import dev.dyna.kinling.net.*
import org.json.JSONObject

internal data class ActivityOption(
    val id: String, val label: String, val action: Action, val description: String,
    val motif: String, val room: Room?, val pose: Pose, val xp: Int,
    val cost: Int = 0, val suitedSpecies: Set<String> = emptySet(), val unsuitedSpecies: Set<String> = emptySet(),
) {
    /** Made for this species, or already known to be one of its favorites. */
    fun suits(kid: KidSummary) = kid.species.name in suitedSpecies || id in kid.speciesProfile?.lovedFoods.orEmpty()

    /** Kids try these with a grumble, so nobody should spend coins on one by accident. */
    fun annoys(kid: KidSummary) = kid.species.name in unsuitedSpecies && !suits(kid)

    val game get() = Game.entries.find { it.name == id && it != Game.music_jam }

    fun interaction(message: String? = null) = Interaction(
        if (action == Action.minigame && game == null) Action.play else action, id,
        message?.trim()?.takeIf(String::isNotBlank),
    )
}

internal class Catalog private constructor(
    val groups: Map<String, List<ActivityOption>>,
    val hints: Map<String, String>,
    private val natures: Map<Species, SpeciesProfile> = emptyMap(),
) {
    /** What a species is like to live with. The live catalog first, then the one in this app. */
    fun nature(species: Species) = natures[species]
    operator fun get(group: String) = groups.getValue(group)
    fun option(id: String?) = groups.values.firstNotNullOfOrNull { options -> options.find { it.id == id } }

    companion object {
        private fun JSONObject.names(key: String) =
            optJSONArray(key)?.run { List(length()) { getString(it) } }.orEmpty().toSet()

        private val keys = listOf("foods", "bath_routines", "sleep_routines", "play", "minigames",
            "art_and_learning", "adventures", "comfort_actions", "egg_care")

        fun bundled(context: Context): Catalog {
            val text = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
            return decode(JSONObject(text))
        }

        fun decode(json: JSONObject, fallback: Catalog? = null): Catalog {
            val groups = keys.associateWith { key ->
                runCatching {
                    json.list(key) {
                        ActivityOption(it.getString("id"), it.getString("label"),
                            Action.valueOf(it.getString("action_type")), it.getString("description"),
                            it.getString("doodle_tag"),
                            if (it.isNull("room")) null else Room.valueOf(it.getString("room")),
                            Pose.valueOf(it.getString("pose")), it.getInt("xp"),
                            it.optInt("cost").coerceAtLeast(0),
                            it.names("suited_species"), it.names("unsuited_species"))
                    }.also { require(it.isNotEmpty()) }
                }.getOrElse { fallback?.get(key) ?: throw it }
            }
            val hints = runCatching {
                json.list("accessories") {
                    it.getString("id") to it.getJSONObject("unlock").getString("hint")
                }.toMap()
            }.getOrElse { emptyMap() }
            val natures = runCatching {
                json.list("species") {
                    val species = Species.entries.find { s -> s.name == it.optString("id") }
                    val profile = Wire.profile(it.optJSONObject("species_profile") ?: it)
                    if (species == null || profile == null) null else species to profile
                }.filterNotNull().toMap()
            }.getOrElse { emptyMap() }
            return Catalog(groups, fallback?.hints.orEmpty() + hints, fallback?.natures.orEmpty() + natures)
        }
    }
}

/** Short enough for a chip beside its icon. */
internal val SleepSchedule.title
    get() =
        when (this) {
            SleepSchedule.diurnal -> "Day kid"
            SleepSchedule.nocturnal -> "Nocturnal"
            SleepSchedule.crepuscular -> "Twilight kid"
            SleepSchedule.basker -> "Sun-basker"
        }

internal val BathStyle.title
    get() =
        when (this) {
            BathStyle.bubble -> "Bubble bath"
            BathStyle.dust -> "Dust bath"
            BathStyle.mist -> "Warm mist"
            BathStyle.splash -> "Splash bath"
        }

/** The doodle that says it at a glance. */
internal val SleepSchedule.motif
    get() =
        when (this) {
            SleepSchedule.diurnal -> "sun"
            SleepSchedule.nocturnal -> "moon"
            SleepSchedule.crepuscular -> "twilight"
            SleepSchedule.basker -> "sunbeam"
        }

internal val BathStyle.motif
    get() =
        when (this) {
            BathStyle.bubble -> "bubbles"
            BathStyle.dust -> "dust"
            BathStyle.mist -> "mist"
            BathStyle.splash -> "duck"
        }
