package dev.dyna.kinling.data

import android.content.Context
import dev.dyna.kinling.net.*
import org.json.JSONObject

internal data class ActivityOption(
    val id: String, val label: String, val action: Action, val description: String,
    val motif: String, val room: Room?, val pose: Pose, val xp: Int,
) {
    val game get() = Game.entries.find { it.name == id && it != Game.music_jam }

    fun interaction(message: String? = null) = Interaction(
        if (action == Action.minigame && game == null) Action.play else action, id,
        message?.trim()?.takeIf(String::isNotBlank),
    )
}

internal class Catalog private constructor(
    val groups: Map<String, List<ActivityOption>>,
    val hints: Map<String, String>,
) {
    operator fun get(group: String) = groups.getValue(group)
    fun option(id: String?) = groups.values.firstNotNullOfOrNull { options -> options.find { it.id == id } }

    companion object {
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
                            Pose.valueOf(it.getString("pose")), it.getInt("xp"))
                    }.also { require(it.isNotEmpty()) }
                }.getOrElse { fallback?.get(key) ?: throw it }
            }
            val hints = runCatching {
                json.list("accessories") {
                    it.getString("id") to it.getJSONObject("unlock").getString("hint")
                }.toMap()
            }.getOrElse { emptyMap() }
            return Catalog(groups, fallback?.hints.orEmpty() + hints)
        }
    }
}
