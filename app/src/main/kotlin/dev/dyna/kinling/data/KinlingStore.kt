package dev.dyna.kinling.data

import android.content.Context
import androidx.compose.runtime.*
import dev.dyna.kinling.art.Motion
import dev.dyna.kinling.art.RoomDecor
import dev.dyna.kinling.art.SpaceWeather
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import dev.dyna.kinling.widget.WidgetStyle
import java.time.Instant
import org.json.*

/** No alert makes a sound inside these hours. They wait for the next check after them. */
enum class QuietHours(val label: String, private val from: Int, private val until: Int) {
    OFF("Off", 0, 0),
    TEN_TO_EIGHT("10 PM – 8 AM", 22, 8),
    ELEVEN_TO_SEVEN("11 PM – 7 AM", 23, 7);

    fun covers(hour: Int) = this != OFF && (hour >= from || hour < until)
}

/** Alerts a parent can mute on their own. Cuddles and hatching days follow the main switch. */
enum class AlertTopic(val label: String) {
    BATH("Bath"),
    TUMMY("Tummy"),
    SLEEP("Sleep"),
    NOTES("Notes"),
}

/**
 * What this parent is up to. It hangs on the widget of this phone and is never sent anywhere: whoever wants the others to
 * know asks the kid to leave them a note. Names are persisted.
 */
enum class ParentVibe(val label: String, internal val icon: String) {
    NONE("No badge", "blank"),
    COZY("Cozy", "cuddle"),
    MISSING_YOU("Missing you", "heart"),
    STUDYING("Studying", "book"),
    GAMING("Gaming", "gamepad"),
    NAPPING("Napping", "moon"),
    FREE_TO_HANG("Free to hang", "sun"),
}

/**
 * Main-thread state. Preferences apply in one edit per session transition, including its private
 * cache.
 */
class KinlingStore(context: Context) {
    private val prefs = context.getSharedPreferences("kinling", Context.MODE_PRIVATE)

    private fun <T> read(key: String, decode: (JSONObject) -> T) =
        prefs.getString(key, null)?.let { runCatching { decode(JSONObject(it)) }.getOrNull() }

    var server by mutableStateOf(prefs.getString("server", "").orEmpty())
        private set

    var session by mutableStateOf(read("session", Wire::session))
        private set

    var nursery by mutableStateOf(read("nursery", Wire::nursery))
        private set

    var widget by mutableStateOf(read("widget", Wire::widget))
        private set

    var theme by
        mutableStateOf(
            Theme.entries.find { it.name == prefs.getString("theme", null) } ?: Theme.STORYBOOK
        )
        private set

    var motion by
        mutableStateOf(
            Motion.entries.find { it.name == prefs.getString("motion", null) } ?: Motion.LIVELY
        )
        private set

    /** What it is like outside every room, here and on the home screen. */
    var weather by
        mutableStateOf(
            SpaceWeather.entries.find { it.name == prefs.getString("weather", null) } ?: SpaceWeather.BREEZY
        )
        private set

    private val decors =
        mutableStateMapOf<Room, RoomDecor>().apply {
            for (room in Room.entries) put(room, RoomDecor.read(room, prefs.getString("decor_${room.name}", null)))
        }

    /** How this family has done up [room], here and on the home screen. */
    fun decor(room: Room) = decors[room] ?: RoomDecor.classic(room)

    fun decorate(room: Room, value: RoomDecor) {
        decors[room] = value
        prefs.edit().apply {
            if (value == RoomDecor.classic(room)) remove("decor_${room.name}") else putString("decor_${room.name}", value.code)
        }.apply()
    }

    /** What the home screen shows: the whole room, a card full of news, or a window to look through. */
    var widgetStyle by
        mutableStateOf(
            WidgetStyle.entries.find { it.name == prefs.getString("widget_style", null) } ?: WidgetStyle.LIVING_ROOM
        )
        private set

    fun frame(value: WidgetStyle) {
        widgetStyle = value
        prefs.edit().putString("widget_style", value.name).apply()
    }

    var vibe by
        mutableStateOf(ParentVibe.entries.find { it.name == prefs.getString("vibe", null) } ?: ParentVibe.NONE)
        private set

    fun feel(value: ParentVibe) {
        vibe = value
        prefs.edit().putString("vibe", value.name).apply()
    }

    var sound by mutableStateOf(prefs.getBoolean("sound", true))
        private set

    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set

    var alerts by mutableStateOf(prefs.getBoolean("alerts", true))
        private set

    var quietHours by
        mutableStateOf(
            QuietHours.entries.find { it.name == prefs.getString("quiet_hours", null) }
                ?: QuietHours.TEN_TO_EIGHT
        )
        private set

    var muted by
        mutableStateOf(
            AlertTopic.entries
                .filter { it.name in prefs.getStringSet("muted_alerts", null).orEmpty() }
                .toSet()
        )
        private set

    /** True while a parent has the nursery open in front of them. Never saved. */
    var looking = false

    fun touch(value: Boolean) {
        haptics = value
        prefs.edit().putBoolean("haptics", value).apply()
    }

    fun alert(value: Boolean) {
        alerts = value
        prefs.edit().putBoolean("alerts", value).apply()
    }

    fun rest(value: QuietHours) {
        quietHours = value
        prefs.edit().putString("quiet_hours", value.name).apply()
    }

    fun mute(topic: AlertTopic, value: Boolean) {
        muted = if (value) muted + topic else muted - topic
        prefs.edit().putStringSet("muted_alerts", muted.map { it.name }.toSet()).apply()
    }

    /** Best mini-game rounds on this device, until its parent signs out. */
    fun best(game: Game) = prefs.getInt("best_${game.name}", 0)

    fun keepBest(game: Game, score: Int) {
        if (score > best(game)) prefs.edit().putInt("best_${game.name}", score).apply()
    }

    /** The last finished round, while its kid might still hear about it. It was still played if the app is swiped away meanwhile. */
    var untold by mutableStateOf(read("untold", Wire::earn))
        private set

    @Synchronized
    fun owe(run: EarnRequest?) {
        untold = run
        prefs.edit().putString("untold", run?.json()?.toString()).apply()
    }

    /**
     * Rounds left behind and not sent yet, oldest first. They wait here for as long as the server is out of reach.
     * Changed under the lock, by the main thread and by OkHttp's in [claim], and read without it.
     */
    @Volatile
    var owed = read("owed") { it.list("runs", Wire::earn) }.orEmpty()
        private set

    private fun owed(runs: List<EarnRequest>) =
        prefs.edit().putString("owed", JSONObject().put("runs", JSONArray(runs.map { it.json() })).toString())

    /** Moves in one edit, so a crash can neither lose [run] nor leave it in both places. */
    @Synchronized
    fun bank(run: EarnRequest) {
        owed = owed + run
        val edit = owed(owed)
        if (untold === run) {
            untold = null
            edit.remove("untold")
        }
        edit.apply()
    }

    /** Arcade runs that were already paid. A run comes back from its last save if the app dies right after it ended. */
    private var paid = prefs.getString("paid_runs", null)?.split(',').orEmpty()

    /** [bank] for a run with a name of its own. False if it was banked before, and then nothing changes. */
    @Synchronized
    fun bankOnce(id: String, run: EarnRequest): Boolean {
        if (id in paid) return false
        paid = (paid + id).takeLast(64)
        owed = owed + run
        owed(owed).putString("paid_runs", paid.joinToString(",")).apply()
        return true
    }

    /**
     * Whoever takes [run] off the list may send it, once. Written to disk before returning, because
     * after a crash an unpaid round is a pity and a round paid twice is a bug. Not for the main thread.
     */
    @Synchronized
    fun claim(run: EarnRequest): Boolean {
        if (run !in owed) return false
        owed = owed - run
        return owed(owed).commit()
    }

    fun appearance(value: Theme) {
        theme = value
        prefs.edit().putString("theme", value.name).apply()
    }

    fun animate(value: Motion) {
        motion = value
        prefs.edit().putString("motion", value.name).apply()
    }

    fun atmosphere(value: SpaceWeather) {
        weather = value
        prefs.edit().putString("weather", value.name).apply()
    }

    fun audio(value: Boolean) {
        sound = value
        prefs.edit().putBoolean("sound", value).apply()
    }

    @Synchronized
    fun signIn(url: String, value: Session) {
        server = normalizeUrl(url)
        session = value
        nursery = null
        widget = null
        untold = null
        owed = emptyList()
        prefs
            .edit()
            .putString("server", server)
            .putString("session", value.json().toString())
            .remove("nursery")
            .remove("widget")
            .remove("untold")
            .remove("owed")
            .apply()
    }

    fun profile(parent: Parent) {
        val current = session ?: return
        require(parent.id == current.parent.id)
        session = current.copy(parent = parent)
        prefs.edit().putString("session", session!!.json().toString()).apply()
    }

    fun cacheWidget(snapshot: WidgetSnapshot?) {
        widget = snapshot
        prefs.edit().putString("widget", snapshot?.json()?.toString()).apply()
    }

    @Synchronized
    fun signOut() {
        session = null
        nursery = null
        widget = null
        untold = null
        owed = emptyList()
        prefs
            .edit()
            .remove("session")
            .remove("nursery")
            .remove("widget")
            .remove("untold")
            .remove("owed")
            .apply { for (game in Game.entries) remove("best_${game.name}") }
            .apply()
    }

    fun cache(value: Nursery, focusId: String? = widget?.kidId) {
        val kids = value.kids
        val selected = kids.find { it.id == focusId } ?: kids.firstOrNull()
        nursery = value
        widget = selected?.snapshot(Instant.now().toString(), value.householdCoins)
        prefs
            .edit()
            .putString("nursery", value.json().toString())
            .putString("widget", widget?.json()?.toString())
            .apply()
    }

    fun update(kid: KidSummary, focus: Boolean = false) {
        val family = session ?: return
        val kids = nursery?.kids.orEmpty().toMutableList()
        val index = kids.indexOfFirst { it.id == kid.id }
        if (index == -1) kids.add(kid) else kids[index] = kid
        cache(
            Nursery(kids, family.householdName, nursery?.householdCoins),
            if (focus) kid.id else widget?.kidId,
        )
    }

    /** Goes up with every balance we hear, even an unchanged one. A slow reply uses it to notice newer news. */
    var coinVersion = 0
        private set

    /** The shared jar. An unknown balance never overwrites a known one. */
    fun coins(value: Int?) {
        if (value == null) return
        coinVersion++
        val family = nursery ?: return
        if (value != family.householdCoins) cache(family.copy(householdCoins = value))
    }
}
