package dev.dyna.kinling.net

import org.json.JSONArray
import org.json.JSONObject

private inline fun <reified T : Enum<T>> JSONObject.enum(key: String): T =
    enumValueOf(getString(key))

private fun JSONObject.optional(key: String) = if (isNull(key)) null else getString(key)

private fun JSONObject.strings(key: String) =
    getJSONArray(key).run { List(length()) { getString(it) } }

private fun JSONObject.gear() = strings("unlocked_accessories").map(Accessory::valueOf)

internal fun <T> JSONObject.list(key: String, read: (JSONObject) -> T) =
    getJSONArray(key).run { List(length()) { read(getJSONObject(it)) } }

/** For lists a 1.0 server doesn't send. */
private fun <T> JSONObject.extra(key: String, read: (JSONObject) -> T) =
    if (isNull(key)) emptyList() else list(key, read)

private fun JSONObject.number(key: String) = if (isNull(key)) null else getInt(key)

private fun JSONObject.counts(key: String): Map<String, Int> =
    if (isNull(key)) emptyMap()
    else getJSONObject(key).run { keys().asSequence().associateWith { getInt(it) } }

object Wire {
    fun health(json: JSONObject) =
        with(json) {
            Health(
                getBoolean("ok"),
                getString("app"),
                getString("version"),
                getString("household_name"),
                getBoolean("llm_configured"),
                optional("model"),
                getInt("parent_count"),
                getInt("kid_count"),
            )
        }

    fun parent(json: JSONObject) =
        with(json) {
            Parent(
                getString("id"),
                getString("display_name"),
                getString("kid_calls_me"),
                enum("avatar_color"),
                enum("avatar_badge"),
                optional("last_seen_at"),
            )
        }

    fun verified(json: JSONObject) =
        Verified(
            json.getBoolean("ok"),
            json.getString("household_name"),
            json.list("parents", ::parent),
        )

    fun session(json: JSONObject) =
        Session(
            json.getString("token"),
            parent(json.getJSONObject("parent")),
            json.getString("household_name"),
        )

    fun parents(json: JSONObject) =
        Parents(json.list("parents", ::parent), parent(json.getJSONObject("me")))

    private fun JSONObject.needs() =
        getJSONObject("needs").run {
            Needs(
                getDouble("hunger"),
                getDouble("energy"),
                getDouble("hygiene"),
                getDouble("comfort"),
                getDouble("curiosity"),
            )
        }

    /** A profile we can't read is the same as none: the kid still loads. */
    fun profile(json: JSONObject?) =
        json?.runCatching {
            SpeciesProfile(
                enum("sleep_schedule"),
                enum("bath_style"),
                optional("care_tip").orEmpty(),
                if (isNull("loved_foods")) emptyList() else strings("loved_foods"),
            )
        }?.getOrNull()

    private fun alert(json: JSONObject) =
        with(json) {
            CareAlert(
                getString("kind"),
                optional("urgency") ?: "soon",
                getString("title"),
                optional("body").orEmpty(),
            )
        }

    fun kid(json: JSONObject) =
        with(json) {
            KidSummary(
                getString("id"),
                getString("name"),
                enum("species"),
                enum("coat"),
                enum("spark"),
                enum("stage"),
                getInt("growth_xp"),
                number("next_stage_xp"),
                enum("mood"),
                enum("pose"),
                enum("room"),
                getBoolean("is_sleeping"),
                enum("equipped_accessory"),
                gear(),
                needs(),
                getString("widget_thought"),
                getInt("unread_notes_count"),
                optional("last_interaction_at"),
                optional("last_parent_name"),
                getString("created_at"),
                profile(optJSONObject("species_profile")),
                extra("care_alerts", ::alert),
            )
        }

    fun nursery(json: JSONObject) =
        Nursery(
            json.list("kids", ::kid),
            json.getString("household_name"),
            json.number("household_coins"),
        )

    fun wallet(json: JSONObject) =
        WalletState(
            json.getInt("coins"),
            json.extra("recent") {
                WalletEvent(
                    it.getString("id"),
                    it.optional("parent_name").orEmpty(),
                    it.getInt("delta"),
                    it.getString("source"),
                    it.optional("detail").orEmpty(),
                    it.getString("created_at"),
                )
            },
        )

    fun earn(json: JSONObject) =
        EarnRequest(
            json.getString("source"),
            json.getString("mode"),
            json.getInt("score"),
            json.getInt("duration_seconds"),
            json.optional("kid_id"),
        )

    fun earned(json: JSONObject) =
        EarnResponse(
            json.getInt("coins"),
            json.getInt("earned"),
            json.optBoolean("capped"),
            json.optional("note").orEmpty(),
        )

    private fun favorite(json: JSONObject) =
        with(json) {
            Favorite(
                getString("id"),
                getString("kind"),
                getString("item"),
                getString("sentiment"),
                optional("note"),
                getString("created_at"),
            )
        }

    private fun JSONObject.bond() =
        optJSONObject("my_bond")?.run {
            Bond(
                getString("parent_id"),
                getDouble("closeness"),
                getDouble("trust"),
                optional("dynamic_note"),
                getInt("interaction_count"),
                optional("last_seen_at"),
            )
        }

    private fun coParent(json: JSONObject) =
        with(json) {
            CoParent(
                getString("parent_id"),
                getString("display_name"),
                getString("kid_calls_me"),
                enum("avatar_color"),
                enum("avatar_badge"),
                optional("last_interaction_at"),
                optional("last_action_summary"),
            )
        }

    fun detail(json: JSONObject) =
        with(json) {
            val personality =
                getJSONObject("personality").run {
                    Personality(
                        getDouble("warmth"),
                        getDouble("curiosity"),
                        getDouble("playfulness"),
                        getDouble("bravery"),
                        getDouble("gentleness"),
                        getDouble("expressiveness"),
                    )
                }
            KidDetail(
                kid(this),
                personality,
                list("favorites", ::favorite),
                bond(),
                list("co_parents", ::coParent),
                list("recent_journal", ::entry),
                list("unread_notes", ::note),
            )
        }

    private fun reply(json: JSONObject) =
        with(json) {
            Reply(
                getString("text"),
                getString("emote"),
                enum("mood"),
                enum("pose"),
                optional("doodle_tag"),
            )
        }

    fun adoption(json: JSONObject) =
        Adoption(detail(json.getJSONObject("kid")), reply(json.getJSONObject("arrival_reply")))

    private fun JSONObject.effects() =
        list("tool_effects") { ToolEffect(it.getString("type"), it.getString("summary")) }

    private fun entry(json: JSONObject) =
        with(json) {
            JournalEntry(
                getString("id"),
                getString("kid_id"),
                optional("parent_id"),
                optional("parent_name"),
                getString("action_type"),
                optional("option_id"),
                optional("parent_message"),
                getString("kid_reply"),
                enum("mood"),
                getString("emote"),
                effects(),
                getString("created_at"),
            )
        }

    fun journal(json: JSONObject) =
        Journal(json.list("entries", ::entry), json.getBoolean("has_more"))

    fun interaction(json: JSONObject) =
        with(json) {
            val up =
                optJSONObject("stage_up")?.run {
                    StageUp(
                        enum("previous_stage"),
                        enum("new_stage"),
                        gear(),
                        getString("celebration_note"),
                    )
                }
            InteractionResponse(
                detail(getJSONObject("kid")),
                reply(getJSONObject("reply")),
                effects(),
                up,
                entry(getJSONObject("journal_entry")),
                getBoolean("llm_used"),
                number("household_coins"),
                number("coins_delta") ?: 0,
            )
        }

    fun memory(json: JSONObject) =
        with(json) {
            ParentMemory(
                getString("id"),
                getString("category"),
                getString("fact"),
                getInt("emotional_weight"),
                getBoolean("pinned"),
                getString("source"),
                getString("created_at"),
                getString("updated_at"),
                optional("parent_id").orEmpty(),
                optional("parent_name").orEmpty(),
            )
        }

    private fun milestone(json: JSONObject) =
        with(json) {
            Milestone(
                getString("id"),
                getString("title"),
                getString("detail"),
                enum("mood"),
                strings("involved_parents"),
                getString("created_at"),
            )
        }

    fun memories(json: JSONObject) =
        with(json) {
            Memories(
                list("my_memories", ::memory),
                list("shared_milestones", ::milestone),
                list("favorites", ::favorite),
                bond(),
                extra("family_memories", ::memory),
                extra("keepsakes", ::keepsake),
                extra("promises", ::promise),
                extra("co_parent_highlights", ::highlight),
            )
        }

    private fun keepsake(json: JSONObject) =
        with(json) {
            Keepsake(
                getString("id"),
                getString("kind"),
                getString("title"),
                optional("detail").orEmpty(),
                strings("made_with"),
                getString("created_at"),
            )
        }

    fun promise(json: JSONObject) =
        with(json) {
            KidPromise(
                getString("id"),
                getString("kind"),
                getString("title"),
                optional("detail").orEmpty(),
                getString("status"),
                optional("visibility") ?: "shared",
                optional("with_parent_name"),
                optional("note").orEmpty(),
                getString("created_at"),
                getString("updated_at"),
            )
        }

    private fun highlight(json: JSONObject) =
        with(json) {
            CoParentHighlight(
                getString("parent_id"),
                getString("display_name"),
                getString("kid_calls_me"),
                strings("recent_actions"),
                optional("last_interaction_at"),
            )
        }

    fun world(json: JSONObject) =
        with(json) {
            val stats =
                getJSONObject("action_stats").run {
                    ActionStats(
                        getInt("total_interactions"),
                        counts("by_action"),
                        counts("best_minigames"),
                        extra("top_options") {
                            TopOption(it.getString("option_id"), it.getString("label"), it.getInt("count"))
                        },
                    )
                }
            KidWorld(
                extra("keepsakes", ::keepsake),
                extra("promises", ::promise),
                extra("co_parent_highlights", ::highlight),
                stats,
            )
        }

    fun note(json: JSONObject) =
        with(json) {
            FridgeNote(
                getString("id"),
                getString("kid_id"),
                getString("from_parent_name"),
                getString("target_parent_id"),
                getString("message"),
                optional("doodle_motif"),
                getBoolean("is_read"),
                getString("created_at"),
            )
        }

    fun widget(json: JSONObject) =
        with(json) {
            WidgetSnapshot(
                getString("kid_id"),
                getString("name"),
                enum("species"),
                enum("coat"),
                enum("stage"),
                enum("mood"),
                enum("pose"),
                enum("room"),
                getBoolean("is_sleeping"),
                enum("equipped_accessory"),
                getString("thought_bubble"),
                needs(),
                getInt("unread_notes_count"),
                optional("last_parent_name"),
                getString("updated_at"),
                number("household_coins"),
                extra("care_alerts", ::alert),
                profile(optJSONObject("species_profile")),
            )
        }

    fun event(json: JSONObject): Event? =
        with(json.getJSONObject("payload")) {
            when (json.getString("type")) {
                "connected" -> Event.Connected(getString("parent_id"), strings("online_parent_ids"))
                "kid_updated" -> Event.Updated(getString("kid_id"), kid(getJSONObject("kid")))
                "interaction" ->
                    Event.Interaction(
                        getString("kid_id"),
                        entry(getJSONObject("journal_entry")),
                        kid(getJSONObject("kid")),
                    )
                "fridge_note" ->
                    Event.Note(
                        getString("kid_id"),
                        getString("target_parent_id"),
                        note(getJSONObject("note")),
                    )
                "wallet_updated" ->
                    Event.Wallet(
                        getInt("coins"),
                        number("delta") ?: 0,
                        optional("parent_name").orEmpty(),
                        optional("source").orEmpty(),
                        optional("detail").orEmpty(),
                    )
                "parent_presence" -> Event.Presence(strings("online_parent_ids"))
                "ping" -> Event.Ping(getString("ts"))
                else -> null
            }
        }
}

// Explicitly whitelist the fields that can land in the offline cache.
fun Session.json() =
    JSONObject()
        .put("token", token)
        .put("household_name", householdName)
        .put(
            "parent",
            ParentFields(parent.displayName, parent.kidCallsMe, parent.color, parent.badge)
                .json()
                .put("id", parent.id)
                .put("last_seen_at", parent.lastSeenAt),
        )

private fun Needs.json() =
    JSONObject()
        .put("hunger", hunger)
        .put("energy", energy)
        .put("hygiene", hygiene)
        .put("comfort", comfort)
        .put("curiosity", curiosity)

private fun SpeciesProfile.json() =
    JSONObject()
        .put("sleep_schedule", sleepSchedule.name)
        .put("bath_style", bathStyle.name)
        .put("care_tip", careTip)
        .put("loved_foods", JSONArray(lovedFoods))

private fun List<CareAlert>.json() =
    JSONArray().also { items ->
        for (alert in this) items.put(
            JSONObject()
                .put("kind", alert.kind)
                .put("urgency", alert.urgency)
                .put("title", alert.title)
                .put("body", alert.body)
        )
    }

fun WidgetSnapshot.json() =
    JSONObject()
        .put("kid_id", kidId)
        .put("name", name)
        .put("species", species.name)
        .put("coat", coat.name)
        .put("stage", stage.name)
        .put("mood", mood.name)
        .put("pose", pose.name)
        .put("room", room.name)
        .put("is_sleeping", isSleeping)
        .put("equipped_accessory", equippedAccessory.name)
        .put("thought_bubble", thoughtBubble)
        .put("needs", needs.json())
        .put("unread_notes_count", unreadNotesCount)
        .put("last_parent_name", lastParentName)
        .put("updated_at", updatedAt)
        .put("household_coins", householdCoins)
        .put("care_alerts", careAlerts.json())
        .put("species_profile", speciesProfile?.json())

fun KidSummary.snapshot(at: String, coins: Int? = null) =
    WidgetSnapshot(
        id,
        name,
        species,
        coat,
        stage,
        mood,
        pose,
        room,
        isSleeping,
        equippedAccessory,
        widgetThought,
        needs,
        unreadNotesCount,
        lastParentName,
        at,
        coins,
        careAlerts,
        speciesProfile,
    )

fun Nursery.json() =
    JSONObject()
        .put("household_name", householdName)
        .put("household_coins", householdCoins)
        .put(
            "kids",
            JSONArray().also { items ->
                for (kid in kids) with(kid) {
                    val json = snapshot("").json()
                    json.remove("kid_id")
                    json.remove("updated_at")
                    json.remove("thought_bubble")
                    items.put(
                        json
                            .put("id", id)
                            .put("widget_thought", widgetThought)
                            .put("spark", spark.name)
                            .put("growth_xp", growthXp)
                            .put("next_stage_xp", nextStageXp ?: JSONObject.NULL)
                            .put(
                                "unlocked_accessories",
                                JSONArray(unlockedAccessories.map { it.name }),
                            )
                            .put("last_interaction_at", lastInteractionAt)
                            .put("created_at", createdAt)
                    )
                }
            },
        )
