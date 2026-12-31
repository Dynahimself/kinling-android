package dev.dyna.kinling.ui

import androidx.compose.runtime.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import kotlinx.coroutines.*

/** Owned by a single signed-in composition. Detail, replies and what they changed never enter preferences. */
internal class Family(
    val store: KinlingStore,
    val session: Session,
    val scope: CoroutineScope,
    bundled: Catalog,
    val sound: (Cue) -> Unit,
) {
    val api = KinlingApiClient(store.server, session.token)
    val me get() = store.session?.parent ?: session.parent
    val active get() = store.session?.token == session.token
    val kids get() = store.nursery?.kids.orEmpty()
    val selected get() = kids.find { it.id == store.widget?.kidId } ?: kids.firstOrNull()

    var tab by mutableStateOf(Tab.Nursery)
    var adopting by mutableStateOf(false)
    var connection by mutableStateOf(Connection.Paused)
    var online by mutableStateOf(emptyList<String>())
    var parents by mutableStateOf(emptyList<Parent>())
    var catalog by mutableStateOf(bundled)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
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
    var game by mutableStateOf<Game?>(null)
    private var snapshot: Job? = null
    private var detailRequest: Job? = null

    fun navigate(to: Tab) {
        tab = to
        error = null
        panel = null
        game = null
    }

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

    fun fail(e: ApiError) {
        if (!active) return
        when {
            e.status == 401 -> store.signOut()
            e.code == "kid_not_found" -> refresh()
            e.code in listOf("already_hatched", "still_an_egg", "accessory_locked") -> loadDetail()
            // Our co-parent already settled or removed it. Open pages catch up.
            e.code in listOf("memory_not_found", "promise_not_found") -> revision++
        }
        error = e.detail
    }

    fun action(work: suspend () -> Unit) {
        if (busy || !active) return
        busy = true
        error = null
        scope.launch {
            try {
                work()
            } catch (e: ApiError) {
                fail(e)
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
                    val result = api.kids()
                    if (!active) return@launch
                    if (store.nursery !== before) continue
                    val previous = selected?.id
                    store.cache(result)
                    if (previous != selected?.id) resetKid()
                    syncError = null
                    revision++
                    loadDetail()
                    break
                }
            } catch (e: ApiError) {
                if (e.status == 401) fail(e) else syncError = e.detail
            }
        }
    }

    fun loadDetail() {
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

    /** A null request is the explicit hatch endpoint. No write is automatically repeated. */
    fun care(request: Interaction?) = action {
        val id = selected?.id ?: return@action
        panel = null
        game = null
        thinking = true
        pending = catalog.option(request?.optionId)
        pendingRoom = pending?.room
        val result = try {
            if (request == null) api.hatch(id) else api.interact(id, request)
        } catch (e: ApiError) {
            if (e.status != 0 && e.code != "invalid_response") throw e
            error = "The reply got lost. Checking the journal before you try again…"
            loadDetail()
            val latest = api.journal(id, limit = 1).entries.firstOrNull()
            if (active && id == selected?.id) {
                if (latest != null && latest.id != speech?.entryId) speech = latest.speech()
                error = "The reply got lost. Check the last visit in your journal."
            }
            return@action
        }
        if (active && id == selected?.id) {
            detailRequest?.cancel()
            store.update(result.kid.kid)
            detail = result.kid
            speech = Speech(result.reply.text, result.reply.emote, result.toolEffects, result.journalEntry.id)
            celebration = result.stageUp
            revision++
            sound(if (result.stageUp != null) Cue.Giggle else if (result.kid.kid.isSleeping) Cue.Lullaby else Cue.Chime)
        }
    }
}

internal fun GameResult.interaction() = Interaction(Action.minigame, game.name, result = this)

internal enum class Panel { Food, Bath, Bedtime, Play, Egg, Clothes, Notes }
internal data class Speech(val text: String, val emote: String, val effects: List<ToolEffect> = emptyList(), val entryId: String? = null)
private fun JournalEntry.speech() = Speech(kidReply, emote, toolEffects, id)
