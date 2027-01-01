package dev.dyna.kinling.ui

import androidx.compose.runtime.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.settings.SettingsPage
import dev.dyna.nullblock.ArcadeRun
import dev.dyna.nullblock.ui.Tab as ArcadePage
import kotlin.math.ln
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*

/** Owned by a single signed-in composition. Detail, replies and what they changed never enter preferences. */
internal class Family(
    val store: KinlingStore,
    val session: Session,
    val scope: CoroutineScope,
    bundled: Catalog,
    val api: KinlingApiClient = KinlingApiClient(store.server, session.token),
    val sound: (Cue) -> Unit,
) {
    val me get() = store.session?.parent ?: session.parent
    val active get() = store.session?.token == session.token
    val kids get() = store.nursery?.kids.orEmpty()
    val selected get() = kids.find { it.id == store.widget?.kidId } ?: kids.firstOrNull()

    /** The jar everyone shares, or null with a server that has no wallet yet. Then nothing has a price. */
    val coins get() = store.nursery?.householdCoins
    fun affords(option: ActivityOption) = coins.let { it == null || option.cost <= it }

    var tab by mutableStateOf(Tab.Nursery)
    /**
     * The page of the puzzle arcade that the Games tab is open on, or null for its hub. It stays where it is while another
     * tab is looked at, so a board that was left is the first thing Games shows again.
     */
    var arcade by mutableStateOf<ArcadePage?>(null)
        private set
    /** The page of the arcade that somebody left to change its settings. Back leads there again. */
    var interrupted by mutableStateOf<ArcadePage?>(null)
        private set
    var settingsPage by mutableStateOf(SettingsPage.Kinling)
    var adopting by mutableStateOf(false)
    var connection by mutableStateOf(Connection.Paused)
    var online by mutableStateOf(emptyList<String>())
    var parents by mutableStateOf(emptyList<Parent>())
    var catalog by mutableStateOf(bundled)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    private var missing by mutableStateOf<Shortage?>(null)
    /** Lives and dies with [error], so every place that clears a message clears the prompt too. */
    val shortage get() = missing.takeIf { error != null }
    var syncError by mutableStateOf<String?>(null)
    var revision by mutableIntStateOf(0)
    var detail by mutableStateOf<KidDetail?>(null)
    var speech by mutableStateOf<Speech?>(null)
    var celebration by mutableStateOf<StageUp?>(null)
    var pending by mutableStateOf<ActivityOption?>(null)
    var pendingRoom by mutableStateOf<Room?>(null)
    var thinking by mutableStateOf(false)

    /** Us first, then our co-parents, the latest visitor before the others. */
    val family get() = listOf(me) + detail?.coParents.orEmpty()
        .sortedByDescending { it.lastInteractionAt.orEmpty() }
        .map { Parent(it.parentId, it.displayName, it.kidCallsMe, it.color, it.badge, it.lastInteractionAt) }
    var panel by mutableStateOf<Panel?>(null)
    private var playing by mutableStateOf<Game?>(null)
    /** Leaving a game by any door banks a round the kid never heard about. */
    var game
        get() = playing
        set(value) {
            playing = value
            settle()
        }
    private val till = Mutex()
    /** On its way to the kid's ears, so nobody else may bank it. */
    private var telling: EarnRequest? = null
    /** The server stops counting for a while after a lot of play. Only it knows when, so we remember its last word. */
    var jarFull by mutableStateOf(false)
        private set
    /** Nobody is in the room. Live events still update every kid, but the open page waits for our return. */
    var away = false
    private var snapshot: Job? = null
    private var recount: Job? = null
    private var detailRequest: Job? = null

    /** To any tab from anywhere. Pressing Games while it is open leads from a board or the lab to its hub. */
    fun navigate(to: Tab) {
        interrupted = arcade.takeIf { tab == Tab.Games && to == Tab.Settings }
        if (tab == Tab.Games && to == Tab.Games) arcade = null
        tab = to
        error = null
        panel = null
        game = null
    }

    /** To all the games, whatever Games was open on. */
    fun enterHub() {
        navigate(Tab.Games)
        arcade = null
    }

    /** Into the puzzle arcade, from its hub or back from its settings. */
    fun enterArcade(page: ArcadePage) {
        navigate(Tab.Games)
        arcade = page
    }

    /** The arcade turns between its board and its lab by itself, and says which one is in view. */
    fun turned(page: ArcadePage) {
        if (arcade != null) arcade = page
    }

    /** From the board or the lab straight to what changes it. Back is the way back to it. */
    fun tuneArcade() {
        navigate(Tab.Settings)
        if (settingsPage == SettingsPage.Kinling) settingsPage = SettingsPage.Look
    }

    /** A run is over and its coins are in the jar. Home with them, and Games is back at its hub. */
    fun bringHome() {
        navigate(Tab.Nursery)
        arcade = null
    }

    /** One step towards the nursery. */
    fun back() = interrupted?.let(::enterArcade) ?: navigate(Tab.Nursery)

    private fun resetKid() {
        detailRequest?.cancel()
        speech = null
        detail = null
        panel = null
        game = null
        celebration = null
        error = null
    }

    fun choose(id: String) {
        if (busy || kids.none { it.id == id }) return
        resetKid()
        store.cache(store.nursery ?: return, id)
        loadDetail()
        sound(Cue.Drop)
    }

    fun remove(id: String) {
        val before = selected?.id
        store.nursery?.let { store.cache(it.copy(kids = it.kids.filterNot { k -> k.id == id })) }
        if (id == before) {
            resetKid()
            navigate(Tab.Nursery)
            loadDetail()
        }
    }

    fun fail(e: ApiError, before: Int = store.coinVersion) {
        if (!active) return
        when {
            e.status == 401 -> store.signOut()
            e.code == "kid_not_found" -> refresh()
            e.code in listOf("already_hatched", "still_an_egg", "accessory_locked") -> loadDetail()
            // Our co-parent already settled or removed it. Open pages catch up.
            e.code in listOf("memory_not_found", "promise_not_found") -> revision++
            // Our co-parent can spend the last coins while a drawer is open here.
            e.code == "insufficient_coins" -> balance(before, e.balance)
        }
        missing = if (e.code == "insufficient_coins") Shortage(e.required, e.balance) else null
        error = e.detail
    }

    /** Straight to everything that pays, which is always free. */
    fun playForCoins() {
        celebration = null
        enterHub()
        sound(Cue.Drop)
    }

    /**
     * Every finished round pays exactly once. The server pays while a kid hears about it, so a round
     * waits here until it's either told or left behind, and only the second kind is banked by itself.
     */
    fun finish(run: EarnRequest) {
        settle()
        if (coins != null) store.owe(run)
    }

    fun settle() {
        store.untold?.takeIf { it !== telling }?.let(store::bank)
        collect()
    }

    /**
     * Sends what's owed, one round at a time. A round leaves the list right before its request is written:
     * without a connection it stays for next time, and once it may have been heard it's never repeated,
     * because a lost reply may still have filled the jar.
     */
    private fun collect() {
        if (store.owed.isEmpty()) return
        scope.launch {
            till.withLock {
                while (active) {
                    val run = store.owed.firstOrNull() ?: break
                    val before = store.coinVersion
                    val result = try {
                        api.earn(run) { store.claim(run) }
                    } catch (e: ApiError) {
                        if (e.status == 401) fail(e)
                        break
                    }
                    if (!active) break
                    // A run so good that it hits the most one run can pay is "capped" too, with plenty of room left.
                    jarFull = result.capped && result.earned < Coins.worth(run)
                    // Faster than the first look at the nursery, whose own count may already be old.
                    if (store.nursery == null) refresh() else balance(before, result.coins)
                }
            }
        }
    }

    /**
     * A balance is as old as its request. If the jar was heard from since [before], nobody can tell which
     * of the two is newer, so the server is asked again.
     */
    fun balance(before: Int, coins: Int?) {
        if (coins == null || !active) return
        if (store.coinVersion == before || coins == this.coins) {
            store.coins(coins)
            return
        }
        recount?.cancel()
        recount = scope.launch {
            try {
                while (active) {
                    val asked = store.coinVersion
                    val wallet = api.wallet()
                    if (!active) break
                    if (store.coinVersion != asked) continue
                    store.coins(wallet.coins)
                    break
                }
            } catch (e: ApiError) {
                if (e.status == 401) fail(e)
            }
        }
    }

    /**
     * A puzzle run just ended. It is banked the moment it does, on the same list as a mini-game the kid never heard
     * about, so it survives a dead connection and is sent at most once. Returns what it should be worth, or null
     * where nothing is paid: no points, an older server, or a run that was paid before.
     */
    fun earnArcade(run: ArcadeRun): Int? {
        if (run.score <= 0 || coins == null || !active) return null
        val request = EarnRequest(run.source, run.mode, run.score.coerceAtMost(1_000_000_000).toInt(), run.seconds, selected?.id)
        if (!store.bankOnce(run.runId, request)) return null
        collect()
        return Coins.worth(request)
    }

    private fun bank(run: EarnRequest) {
        store.bank(run)
        collect()
    }

    fun action(work: suspend () -> Unit) {
        if (busy || !active) return
        busy = true
        error = null
        val before = store.coinVersion
        scope.launch {
            try {
                work()
            } catch (e: ApiError) {
                fail(e, before)
            } finally {
                busy = false
                pending = null
                pendingRoom = null
                thinking = false
            }
        }
    }

    fun refresh() {
        snapshot?.cancel()
        snapshot = scope.launch {
            try {
                while (active && isActive) {
                    val before = store.nursery
                    val counted = store.coinVersion
                    val result = api.kids()
                    if (!active) return@launch
                    if (store.nursery !== before || store.coinVersion != counted) continue
                    val previous = selected?.id
                    store.cache(result)
                    store.coins(result.householdCoins)
                    if (previous != selected?.id) resetKid()
                    syncError = null
                    revision++
                    loadDetail()
                    // The server is there, so it can pay for rounds from before. One on screen may still be told.
                    if (game == null) settle() else collect()
                    break
                }
            } catch (e: ApiError) {
                if (e.status == 401) fail(e) else syncError = e.detail
            }
        }
    }

    fun loadDetail() {
        if (away) return
        val id = selected?.id ?: return
        detailRequest?.cancel()
        detailRequest = scope.launch {
            try {
                val data = api.kid(id)
                if (active && id == selected?.id) {
                    detail = data
                    if (selected != data.kid) store.update(data.kid)
                    val latest = data.recentJournal.firstOrNull()
                    if (latest != null && speech?.entryId != latest.id) speech = latest.speech()
                }
            } catch (e: ApiError) {
                if (e.code == "kid_not_found") {
                    if (active) remove(id)
                } else if (e.status == 401) fail(e)
            }
        }
    }

    fun event(event: Event) {
        if (!active) return
        when (event) {
            is Event.Connected -> {
                online = event.onlineParentIds
                refresh()
            }
            is Event.Presence -> online = event.onlineParentIds
            is Event.Updated -> {
                store.update(event.kid)
                if (event.kidId == selected?.id) loadDetail()
                revision++
            }
            is Event.Interaction -> {
                store.update(event.kid)
                if (event.kidId == selected?.id) {
                    // Keep our own HTTP reply over its echo, which a 1.0 server sends with fewer effects.
                    if (speech?.entryId != event.journalEntry.id) speech = event.journalEntry.speech()
                    loadDetail()
                }
                revision++
            }
            is Event.Note -> if (event.targetParentId == me.id && event.note.targetParentId == me.id) {
                val kid = kids.find { it.id == event.kidId }
                if (kid != null && kid.unreadNotesCount == 0) store.update(kid.copy(unreadNotesCount = 1))
                refresh()
            }
            is Event.Wallet -> store.coins(event.coins)
            is Event.Ping -> Unit
        }
    }

    fun adopt(choice: Adopt) = action {
        val result = api.adopt(choice)
        if (active) {
            resetKid()
            store.update(result.kid.kid, true)
            detail = result.kid
            speech = Speech(result.arrivalReply.text, result.arrivalReply.emote,
                entryId = result.kid.recentJournal.firstOrNull()?.id)
            sound(if (choice.startAsEgg) Cue.Lullaby else Cue.Giggle)
            navigate(Tab.Nursery)
            adopting = false
        }
    }

    fun patch(fields: KidPatch) = action {
        val id = selected?.id ?: return@action
        pendingRoom = fields.room
        val updated = api.updateKid(id, fields)
        if (active && id == selected?.id) {
            detailRequest?.cancel()
            detail = updated
            store.update(updated.kid)
            panel = null
            sound(Cue.Chime)
        }
    }

    /**
     * Nobody writes on the fridge but a kid, so a quick note is a word with it. It usually does, in words of its own. When
     * it didn't, its answer says so too, or a parent would wait for somebody who never heard a thing.
     */
    fun leaveNote(target: Parent, words: String) {
        if (busy) return
        navigate(Tab.Nursery)
        care(Interaction(Action.chat, message = "Could you leave ${target.displayName} a note on the fridge from me? It should say: “$words”"),
            ToolEffect("note", "No note for ${target.displayName} this time"))
    }

    /** A null request is the explicit hatch endpoint. No write is automatically repeated. [unless] a note was left, its words go with the answer. */
    fun care(request: Interaction?, unless: ToolEffect? = null) = action {
        val id = selected?.id ?: return@action
        // Set before the game closes, or closing it would bank the round as well.
        val told = store.untold?.takeIf { request?.result != null }
        telling = told
        val before = store.coinVersion
        panel = null
        game = null
        // The answer is given in the nursery, so whoever tells a story from the games hub goes home with it.
        if (tab == Tab.Games) tab = Tab.Nursery
        thinking = true
        pending = catalog.option(request?.optionId)
        pendingRoom = pending?.room
        val result = try {
            if (request == null) api.hatch(id)
            else api.interact(id, request) {
                // Kept until the last moment, like any other round.
                if (told != null && store.untold === told) store.owe(null)
                true
            }
        } catch (e: ApiError) {
            telling = null
            if (!e.sent || e.status != 0 && e.code != "invalid_response") {
                // Never sent, or turned away for certain, so the round is still ours to bank.
                // A server that broke halfway may have paid already.
                if (told != null && e.status != 401 && (!e.sent || e.status in 400..499)) bank(told)
                throw e
            }
            error = "The reply got lost. Checking the journal before you try again…"
            loadDetail()
            val latest = api.journal(id, limit = 1).entries.firstOrNull()
            if (active && id == selected?.id) {
                if (latest != null && latest.id != speech?.entryId) speech = latest.speech()
                error = "The reply got lost. Check the last visit in your journal."
            }
            return@action
        }
        telling = null
        if (active && id == selected?.id) {
            detailRequest?.cancel()
            store.update(result.kid.kid)
            balance(before, result.householdCoins)
            if (told != null) {
                if (result.toolEffects.any { it.type == "coins_earned" } || result.coinsDelta > 0)
                    jarFull = result.coinsDelta < Coins.worth(told)
                else bank(told)
            }
            detail = result.kid
            val missed = unless.takeIf { result.toolEffects.none { it.type == "fridge_note_left" } }
            speech = Speech(result.reply.text, result.reply.emote, result.toolEffects + listOfNotNull(missed), result.journalEntry.id)
            celebration = result.stageUp
            revision++
            sound(if (result.stageUp != null) Cue.Giggle else if (result.kid.kid.isSleeping) Cue.Lullaby else Cue.Chime)
        }
    }
}

internal fun GameResult.interaction() = Interaction(Action.minigame, game.name, result = this)

internal data class Shortage(val required: Int?, val balance: Int?)

/** What a round is worth, by the server's own published rule. Its answer is still the one that counts. */
internal object Coins {
    fun worth(run: EarnRequest) = when (run.source) {
        "block" -> arcade(run, 1000)
        "crystal" -> arcade(run, 2500)
        "words" -> arcade(run, 1500)
        else -> worth(run.source, run.score)
    }

    /** A little for turning up, a little for the time, and about eight more each time the score doubles past [par]. */
    private fun arcade(run: EarnRequest, par: Int): Int {
        val pace = when (run.mode) {
            "zen" -> .8
            "flux", "arcane", "cipher" -> 1.1
            "blitz", "daily" -> 1.2
            else -> 1.0
        }
        val earned = 4 + minOf(12.0, run.durationSeconds / 12.0) + 8 * ln(1 + run.score.toDouble() / par) / ln(2.0)
        return Math.rint(earned * pace).toInt().coerceIn(4, 60)
    }

    fun worth(game: String, score: Int): Int {
        val par = when (game) {
            Game.peek_a_boo.name -> 3
            Game.block_tower.name -> 4
            Game.star_catch.name -> 7
            else -> 5
        }
        return Math.rint(6 + 6 * ln(1 + score.toDouble() / par) / ln(2.0)).toInt().coerceIn(0, 25)
    }
}

internal enum class Panel { Food, Bath, Bedtime, Play, Cuddle, Egg, Clothes, Notes, Coins, Decor }
internal data class Speech(val text: String, val emote: String, val effects: List<ToolEffect> = emptyList(), val entryId: String? = null)
private fun JournalEntry.speech() = Speech(kidReply, emote, toolEffects, id)
