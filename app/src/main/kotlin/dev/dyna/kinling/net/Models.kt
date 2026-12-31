package dev.dyna.kinling.net

import org.json.JSONObject

// Names are persisted verbatim in v1.
enum class Species {
    panda,
    red_panda,
    fox,
    bunny,
    bear,
    kitten,
    puppy,
    penguin,
    otter,
    froglet,
    bat,
    chinchilla,
    snake,
}

/** When a species is naturally up and about. */
enum class SleepSchedule {
    diurnal,
    nocturnal,
    crepuscular,
    basker,
}

enum class BathStyle {
    bubble,
    dust,
    mist,
    splash,
}

enum class Coat {
    classic,
    cream,
    cinnamon,
    berry,
    sky,
    moss,
}

enum class Spark {
    gentle,
    chaotic,
    curious,
    dreamy,
    bold,
}

enum class Stage {
    egg,
    baby,
    toddler,
    little_kid,
    big_kid,
}

enum class Mood {
    happy,
    cozy,
    excited,
    curious,
    sleepy,
    hungry,
    messy,
    shy,
    clingy,
    proud,
}

enum class Pose {
    idle,
    wave,
    eat,
    splash,
    sleep,
    bounce,
    draw,
    cuddle,
    peek,
    think,
}

enum class Room {
    nursery,
    kitchen,
    bath,
    backyard,
}

enum class Accessory {
    none,
    leaf_crown,
    star_beanie,
    cozy_scarf,
    rain_hat,
    flower_clip,
    tiny_overalls,
    sleep_cap,
    ribbon_bow,
    explorer_pack,
}

enum class AvatarColor {
    sage,
    peach,
    sky,
    lavender,
    butter,
    rose,
}

enum class Badge {
    star,
    heart,
    moon,
    leaf,
    sun,
    cloud,
}

enum class Action {
    feed,
    bath,
    sleep,
    wake,
    play,
    comfort,
    adventure,
    story,
    draw,
    teach,
    chat,
    warm_egg,
    minigame,
}

enum class Game {
    peek_a_boo,
    block_tower,
    music_jam,
    star_catch,
}

enum class Category {
    promise,
    habit,
    moment,
    preference,
    inside_joke,
}

/** For a question, kept means answered. Passed means it won't happen, and nobody is to blame. */
enum class PromiseStatus {
    open,
    kept,
    passed,
}

data class Health(
    val ok: Boolean,
    val app: String,
    val version: String,
    val householdName: String,
    val llmConfigured: Boolean,
    val model: String?,
    val parentCount: Int,
    val kidCount: Int,
)

data class Parent(
    val id: String,
    val displayName: String,
    val kidCallsMe: String,
    val color: AvatarColor,
    val badge: Badge,
    val lastSeenAt: String?,
)

data class Verified(val ok: Boolean, val householdName: String, val parents: List<Parent>)

data class Session(val token: String, val parent: Parent, val householdName: String) {
    override fun toString() = "Session(parentId=${parent.id})"
}

data class Parents(val parents: List<Parent>, val me: Parent)

data class Needs(
    val hunger: Double,
    val energy: Double,
    val hygiene: Double,
    val comfort: Double,
    val curiosity: Double,
)

/** How a species likes to be looked after. Null on a kid means the server is older than 1.2. */
data class SpeciesProfile(
    val sleepSchedule: SleepSchedule,
    val bathStyle: BathStyle,
    val careTip: String,
    val lovedFoods: List<String>,
)

/** What an alert asks for. The server's own words stay on the alert, whatever it calls the kind. */
enum class CareNeed {
    Bath,
    Tummy,
    Sleep,
    Cuddle,
    Hatch,
    Play,
    Note,
    Other,
}

data class CareAlert(val kind: String, val urgency: String, val title: String, val body: String) {
    val need
        get() =
            when (kind) {
                "bath", "dust_bath", "mist_bath", "hygiene", "messy" -> CareNeed.Bath
                "feed", "food", "hunger", "hungry", "tummy" -> CareNeed.Tummy
                "sleep", "sleepy", "energy", "bedtime", "nap", "rest" -> CareNeed.Sleep
                "comfort", "cuddle", "cuddles", "clingy", "hug", "lonely" -> CareNeed.Cuddle
                "hatch", "egg", "egg_ready", "ready_to_hatch" -> CareNeed.Hatch
                "play", "curiosity", "bored" -> CareNeed.Play
                "note", "notes", "fridge_note" -> CareNeed.Note
                else -> CareNeed.Other
            }

    /** Lower comes first. An urgency we've never heard of sits in the middle. */
    val rank
        get() =
            when (urgency) {
                "now", "urgent", "high", "critical" -> 0
                "low", "later", "gentle", "info" -> 2
                else -> 1
            }
}

data class KidSummary(
    val id: String,
    val name: String,
    val species: Species,
    val coat: Coat,
    val spark: Spark,
    val stage: Stage,
    val growthXp: Int,
    val nextStageXp: Int?,
    val mood: Mood,
    val pose: Pose,
    val room: Room,
    val isSleeping: Boolean,
    val equippedAccessory: Accessory,
    val unlockedAccessories: List<Accessory>,
    val needs: Needs,
    val widgetThought: String,
    val unreadNotesCount: Int,
    val lastInteractionAt: String?,
    val lastParentName: String?,
    val createdAt: String,
    val speciesProfile: SpeciesProfile? = null,
    val careAlerts: List<CareAlert> = emptyList(),
)

/** A server older than 1.2 has no wallet, so its coins are null and everything is free. */
data class Nursery(
    val kids: List<KidSummary>,
    val householdName: String,
    val householdCoins: Int? = null,
)

data class Personality(
    val warmth: Double,
    val curiosity: Double,
    val playfulness: Double,
    val bravery: Double,
    val gentleness: Double,
    val expressiveness: Double,
)

data class Favorite(
    val id: String,
    val kind: String,
    val item: String,
    val sentiment: String,
    val note: String?,
    val createdAt: String,
)

data class Bond(
    val parentId: String,
    val closeness: Double,
    val trust: Double,
    val dynamicNote: String?,
    val interactionCount: Int,
    val lastSeenAt: String?,
)

data class CoParent(
    val parentId: String,
    val displayName: String,
    val kidCallsMe: String,
    val color: AvatarColor,
    val badge: Badge,
    val lastInteractionAt: String?,
    val lastActionSummary: String?,
)

data class KidDetail(
    val kid: KidSummary,
    val personality: Personality,
    val favorites: List<Favorite>,
    val myBond: Bond?,
    val coParents: List<CoParent>,
    val recentJournal: List<JournalEntry>,
    val unreadNotes: List<FridgeNote>,
)

data class Reply(
    val text: String,
    val emote: String,
    val mood: Mood,
    val pose: Pose,
    val doodleTag: String?,
)

data class Adoption(val kid: KidDetail, val arrivalReply: Reply)

data class ToolEffect(val type: String, val summary: String)

data class StageUp(
    val previousStage: Stage,
    val newStage: Stage,
    val unlockedAccessories: List<Accessory>,
    val celebrationNote: String,
)

data class JournalEntry(
    val id: String,
    val kidId: String,
    val parentId: String?,
    val parentName: String?,
    val actionType: String,
    val optionId: String?,
    val parentMessage: String?,
    val kidReply: String,
    val mood: Mood,
    val emote: String,
    val toolEffects: List<ToolEffect>,
    val createdAt: String,
)

data class Journal(val entries: List<JournalEntry>, val hasMore: Boolean)

data class InteractionResponse(
    val kid: KidDetail,
    val reply: Reply,
    val toolEffects: List<ToolEffect>,
    val stageUp: StageUp?,
    val journalEntry: JournalEntry,
    val llmUsed: Boolean,
    val householdCoins: Int? = null,
    val coinsDelta: Int = 0,
)

/** Coins found or spent. Sources stay strings, since care and new games can add their own. */
data class WalletEvent(
    val id: String,
    val parentName: String,
    val delta: Int,
    val source: String,
    val detail: String,
    val createdAt: String,
)

data class WalletState(val coins: Int, val recent: List<WalletEvent>)

data class EarnResponse(val coins: Int, val earned: Int, val capped: Boolean, val note: String)

data class ParentMemory(
    val id: String,
    val category: String,
    val fact: String,
    val emotionalWeight: Int,
    val pinned: Boolean,
    val source: String,
    val createdAt: String,
    val updatedAt: String,
    // Who it's about. A 1.0 server only sends our own and leaves these out.
    val parentId: String = "",
    val parentName: String = "",
)

data class Milestone(
    val id: String,
    val title: String,
    val detail: String,
    val mood: Mood,
    val involvedParents: List<String>,
    val createdAt: String,
)

// Kinds and statuses stay strings, so a newer server can add one without breaking the page.
data class Keepsake(
    val id: String,
    val kind: String,
    val title: String,
    val detail: String,
    val madeWith: List<String>,
    val createdAt: String,
)

data class KidPromise(
    val id: String,
    val kind: String,
    val title: String,
    val detail: String,
    val status: String,
    val visibility: String,
    val withParentName: String?,
    val note: String,
    val createdAt: String,
    val updatedAt: String,
)

data class CoParentHighlight(
    val parentId: String,
    val displayName: String,
    val kidCallsMe: String,
    val recentActions: List<String>,
    val lastInteractionAt: String?,
)

data class TopOption(val optionId: String, val label: String, val count: Int)

data class ActionStats(
    val totalInteractions: Int,
    val byAction: Map<String, Int>,
    val bestMinigames: Map<String, Int>,
    val topOptions: List<TopOption>,
)

data class KidWorld(
    val keepsakes: List<Keepsake>,
    val promises: List<KidPromise>,
    val coParentHighlights: List<CoParentHighlight>,
    val actionStats: ActionStats,
)

/** Everything after [myBond] is new in 1.1 and stays empty with an older server. */
data class Memories(
    val myMemories: List<ParentMemory>,
    val sharedMilestones: List<Milestone>,
    val favorites: List<Favorite>,
    val myBond: Bond?,
    val familyMemories: List<ParentMemory> = emptyList(),
    val keepsakes: List<Keepsake> = emptyList(),
    val promises: List<KidPromise> = emptyList(),
    val coParentHighlights: List<CoParentHighlight> = emptyList(),
)

data class FridgeNote(
    val id: String,
    val kidId: String,
    val fromParentName: String,
    val targetParentId: String,
    val message: String,
    val doodleMotif: String?,
    val isRead: Boolean,
    val createdAt: String,
)

data class WidgetSnapshot(
    val kidId: String,
    val name: String,
    val species: Species,
    val coat: Coat,
    val stage: Stage,
    val mood: Mood,
    val pose: Pose,
    val room: Room,
    val isSleeping: Boolean,
    val equippedAccessory: Accessory,
    val thoughtBubble: String,
    val needs: Needs,
    val unreadNotesCount: Int,
    val lastParentName: String?,
    val updatedAt: String,
    val householdCoins: Int? = null,
    // The server trims these to the two most pressing.
    val careAlerts: List<CareAlert> = emptyList(),
    val speciesProfile: SpeciesProfile? = null,
)

sealed interface Event {
    data class Connected(val parentId: String, val onlineParentIds: List<String>) : Event

    data class Updated(val kidId: String, val kid: KidSummary) : Event

    data class Interaction(val kidId: String, val journalEntry: JournalEntry, val kid: KidSummary) :
        Event

    data class Note(val kidId: String, val targetParentId: String, val note: FridgeNote) : Event

    data class Wallet(
        val coins: Int,
        val delta: Int,
        val parentName: String,
        val source: String,
        val detail: String,
    ) : Event

    data class Presence(val onlineParentIds: List<String>) : Event

    data class Ping(val ts: String) : Event
}

data class ParentFields(
    val displayName: String? = null,
    val kidCallsMe: String? = null,
    val color: AvatarColor? = null,
    val badge: Badge? = null,
) {
    fun json() =
        JSONObject()
            .put("display_name", displayName)
            .put("kid_calls_me", kidCallsMe)
            .put("avatar_color", color?.name)
            .put("avatar_badge", badge?.name)
}

data class Adopt(
    val name: String,
    val species: Species,
    val coat: Coat,
    val spark: Spark,
    val startAsEgg: Boolean,
) {
    fun json() =
        JSONObject()
            .put("name", name)
            .put("species", species.name)
            .put("coat", coat.name)
            .put("spark", spark.name)
            .put("start_as_egg", startAsEgg)
}

data class KidPatch(
    val name: String? = null,
    val room: Room? = null,
    val coat: Coat? = null,
    val accessory: Accessory? = null,
) {
    fun json() =
        JSONObject()
            .put("name", name)
            .put("room", room?.name)
            .put("coat", coat?.name)
            .put("equipped_accessory", accessory?.name)
}

data class GameResult(val game: Game, val score: Int, val detail: String) {
    fun json() = JSONObject().put("game", game.name).put("score", score).put("detail", detail)
}

data class Interaction(
    val action: Action,
    val optionId: String? = null,
    val message: String? = null,
    val result: GameResult? = null,
) {
    fun json() =
        JSONObject()
            .put("action_type", action.name)
            .put("option_id", optionId)
            .put("message", message)
            .put("minigame_result", result?.json())
}

/** The server works out the payout. It never takes our word for a number of coins. */
data class EarnRequest(
    val source: String,
    val mode: String,
    val score: Int,
    val durationSeconds: Int,
    val kidId: String? = null,
) {
    fun json() =
        JSONObject()
            .put("source", source)
            .put("mode", mode)
            .put("score", score)
            .put("duration_seconds", durationSeconds)
            .put("kid_id", kidId)
}

data class MemoryFields(
    val category: Category? = null,
    val fact: String? = null,
    val emotionalWeight: Int? = null,
    val pinned: Boolean? = null,
) {
    fun json() =
        JSONObject()
            .put("category", category?.name)
            .put("fact", fact)
            .put("emotional_weight", emotionalWeight)
            .put("pinned", pinned)
}
