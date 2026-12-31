package dev.dyna.kinling.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.*
import dev.dyna.kinling.notify.CareNotifier
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*

/** What may knock, and when. Everything here is a tap on one of a few choices. */
@Composable
internal fun CareAlerts(home: Family) {
    val context = LocalContext.current
    val p = palette
    val store = home.store
    var allowed by remember { mutableStateOf(CareNotifier.allowed(context)) }
    var refused by remember { mutableStateOf(false) }
    var word by remember { mutableStateOf<String?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = CareNotifier.allowed(context)
        refused = !allowed
    }
    // The answer can also change in the system's own settings while we're away.
    LifecycleResumeEffect(Unit) {
        allowed = CareNotifier.allowed(context)
        onPauseOrDispose {}
    }
    Paper {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Doodle("bell", Modifier.size(34.dp))
                Text("Care alerts", style = type.titleLarge, modifier = Modifier.weight(1f))
                Pill("On", store.alerts) {
                    store.alert(true)
                    home.sound(Cue.Chime)
                }
                Pill("Quiet", !store.alerts) {
                    store.alert(false)
                    word = null
                }
            }
            if (!store.alerts) {
                Text("Nobody will knock. Everything still waits for you in the nursery.", style = type.bodyMedium)
                return@Column
            }
            Text(
                "A small knock when somebody needs you. The same wish never asks twice in three hours.",
                style = type.bodyMedium,
            )
            if (!allowed) {
                val dialog = Build.VERSION.SDK_INT >= 33 && !refused
                Column(
                    Modifier.fillMaxWidth()
                        .background(p.butter, RoundedCornerShape(20.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (dialog) "Your phone keeps these to itself until you say it’s all right."
                        else "Notifications are switched off for Kinling in your phone’s settings.",
                        style = type.bodyMedium,
                    )
                    Continue(if (dialog) "Allow notifications" else "Open notification settings") {
                        if (dialog) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                    }
                }
            }
            Text("Knock for", style = type.labelLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (topic in AlertTopic.entries) {
                    val on = topic !in store.muted
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier.weight(1f)
                            .clip(shape)
                            .background(if (on) p.sage else p.paper)
                            .border(if (on) 2.5.dp else 1.dp, if (on) p.primary else p.edge, shape)
                            .toggleable(on, role = Role.Switch) {
                                store.mute(topic, !it)
                                home.sound(Cue.Drop)
                            }
                            .padding(vertical = 7.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Doodle(topic.motif, Modifier.size(34.dp).alpha(if (on) 1f else .4f))
                        Text(topic.label, style = type.labelMedium, textAlign = TextAlign.Center)
                        Text(if (on) "On" else "Off", style = type.labelSmall, color = p.quiet)
                    }
                }
            }
            Text("Cuddles and eggs about to hatch always get through.", style = type.labelMedium, color = p.quiet)
            Text("Quiet hours", style = type.labelLarge)
            Wrap {
                for (hours in QuietHours.entries) Pill(hours.label, hours == store.quietHours) { store.rest(hours) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Test alert", false, enabled = allowed, ground = p.sage) {
                    CareNotifier.test(context, store)
                    word = "Knock, knock. Have a peek at your notifications."
                }
                Text(word ?: "See what a knock looks like.", style = type.labelMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

private val AlertTopic.motif
    get() =
        when (this) {
            AlertTopic.BATH -> "bubbles"
            AlertTopic.TUMMY -> "feed"
            AlertTopic.SLEEP -> "moon"
            AlertTopic.NOTES -> "note"
        }
