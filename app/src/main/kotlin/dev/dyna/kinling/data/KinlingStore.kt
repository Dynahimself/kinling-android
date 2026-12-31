package dev.dyna.kinling.data

import android.content.Context
import androidx.compose.runtime.*
import dev.dyna.kinling.art.Motion
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Theme
import java.time.Instant
import org.json.JSONObject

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

    var sound by mutableStateOf(prefs.getBoolean("sound", true))
        private set

    fun appearance(value: Theme) {
        theme = value
        prefs.edit().putString("theme", value.name).apply()
    }

    fun animate(value: Motion) {
        motion = value
        prefs.edit().putString("motion", value.name).apply()
    }

    fun audio(value: Boolean) {
        sound = value
        prefs.edit().putBoolean("sound", value).apply()
    }

    fun signIn(url: String, value: Session) {
        server = normalizeUrl(url)
        session = value
        nursery = null
        widget = null
        prefs
            .edit()
            .putString("server", server)
            .putString("session", value.json().toString())
            .remove("nursery")
            .remove("widget")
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

    fun signOut() {
        session = null
        nursery = null
        widget = null
        prefs.edit().remove("session").remove("nursery").remove("widget").apply()
    }

    fun cache(value: Nursery, focusId: String? = widget?.kidId) {
        val kids = value.kids
        val selected = kids.find { it.id == focusId } ?: kids.firstOrNull()
        nursery = value
        widget = selected?.snapshot(Instant.now().toString())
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
        cache(Nursery(kids, family.householdName), if (focus) kid.id else widget?.kidId)
    }
}
