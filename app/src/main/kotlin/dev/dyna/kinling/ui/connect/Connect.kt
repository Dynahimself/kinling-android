package dev.dyna.kinling.ui.connect

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.theme.*
import kotlinx.coroutines.launch

private suspend fun KinlingApiClient.checkedHealth(): Health {
    val info = health()
    if (!info.ok || info.app != "kinling-server") {
        throw ApiError(0, "wrong_server", "This address isn’t a Kinling household.")
    }
    return info
}

@Composable
fun Connect(store: KinlingStore, chime: (Cue) -> Unit) {
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(store.server) }
    var password by remember { mutableStateOf("") }
    var health by remember { mutableStateOf<Health?>(null) }
    var verified by remember { mutableStateOf<Verified?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    fun attempt(block: suspend KinlingApiClient.() -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                KinlingApiClient(address).block()
            } catch (e: ApiError) {
                error = e.detail
            } finally {
                busy = false
            }
        }
    }
    fun back() {
        if (busy) return
        error = null
        val returnToPicker = creating && verified?.parents?.isNotEmpty() == true
        creating = false
        if (!returnToPicker) {
            verified = null
            password = ""
        }
    }
    fun enter(parentId: String?, fields: ParentFields?) = attempt {
        val result = session(password, parentId, fields)
        password = ""
        store.signIn(address, result)
        chime(Cue.Chime)
    }
    val family = verified
    BackHandler(family != null) { back() }
    when {
        family == null ->
            Welcome(
                address,
                password,
                health,
                busy,
                error,
                {
                    address = it
                    health = null
                    error = null
                },
                {
                    password = it
                    error = null
                },
                {
                    health = null
                    attempt {
                        health = checkedHealth()
                        chime(Cue.Drop)
                    }
                },
                {
                    attempt {
                        if (health == null) health = checkedHealth()
                        val result = verify(password)
                        if (!result.ok)
                            throw ApiError(
                                401,
                                "invalid_password",
                                "Try your household password again.",
                            )
                        verified = result
                        creating = result.parents.isEmpty()
                        chime(Cue.Chime)
                    }
                },
            )
        creating -> Join(busy, error, { back() }) { enter(null, it) }
        else ->
            ParentPicker(
                family,
                busy,
                error,
                { back() },
                {
                    creating = true
                    error = null
                },
            ) {
                enter(it.id, null)
            }
    }
}

@Composable
internal fun Welcome(
    address: String,
    password: String,
    health: Health?,
    busy: Boolean,
    error: String?,
    onAddress: (String) -> Unit,
    onPassword: (String) -> Unit,
    check: () -> Unit,
    next: () -> Unit,
) {
    val p = palette
    ScrollPage {
        Text("Kinling", style = type.displayLarge, color = p.primary)
        Text(
            "A little one to raise together",
            style = type.titleMedium,
            textAlign = TextAlign.Center,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().height(146.dp).clipToBounds(),
                contentAlignment = Alignment.TopCenter,
            ) {
                BadgeArt(Badge.heart, Modifier.offset(114.dp, 29.dp).size(36.dp).rotate(16f))
                BadgeArt(Badge.star, Modifier.offset((-110).dp, 61.dp).size(33.dp))
                Kinling(
                    Portrait(pose = Pose.wave),
                    Modifier.requiredSize(225.dp).offset(y = 13.dp),
                    closeUp = true,
                )
            }
            Paper {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Text("Find your household", style = type.headlineMedium)
                    Field(
                        "Server address",
                        address,
                        "100.64.0.1:8420",
                        !busy,
                        KeyboardType.Uri,
                        change = onAddress,
                    )
                    Text(
                        "For Tailscale, use the IP and port. For a public server, use https://kinling.example.com",
                        style = type.bodyMedium,
                        color = p.quiet,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Pill(
                            if (busy && health == null) "Checking…" else "Check server",
                            false,
                            enabled = !busy && address.isNotBlank(),
                            ground = p.butter,
                            onClick = check,
                        )
                        if (health != null) {
                            Column(
                                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                            ) {
                                Text("●  Online", color = p.primary, style = type.labelMedium)
                                Text(health.householdName, style = type.labelMedium)
                            }
                        }
                    }
                    Field(
                        "Household password",
                        password,
                        "Your shared password",
                        !busy,
                        KeyboardType.Password,
                        change = onPassword,
                    )
                    Feedback(error)
                    Continue(
                        if (busy && health != null) "Opening…" else "Meet your family",
                        !busy && address.isNotBlank() && password.isNotEmpty(),
                        next,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Avatar(color: AvatarColor, badge: Badge, size: Int = 56) {
    val p = palette
    Box(
        Modifier.size(size.dp)
            .background(p.tints[color.ordinal], CircleShape)
            .border(p.borderWidth, p.edge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        BadgeArt(badge, Modifier.fillMaxSize(.72f))
    }
}

@Composable
internal fun ParentPicker(
    family: Verified,
    busy: Boolean,
    error: String?,
    back: () -> Unit,
    create: () -> Unit,
    choose: (Parent) -> Unit,
) {
    val p = palette
    ScrollPage {
        Kinling(
            Portrait(Species.red_panda, mood = Mood.cozy, pose = Pose.cuddle),
            Modifier.size(178.dp),
        )
        Text(family.householdName, style = type.titleMedium, color = p.primary)
        Text("Who’s parenting?", style = type.headlineLarge, textAlign = TextAlign.Center)
        for (parent in family.parents) {
            Paper {
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = !busy, role = Role.Button) { choose(parent) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Avatar(parent.color, parent.badge, 64)
                    Column(Modifier.weight(1f)) {
                        Text(parent.displayName, style = type.titleLarge)
                        Text(
                            "Called “${parent.kidCallsMe}”",
                            color = p.quiet,
                            style = type.bodyMedium,
                        )
                    }
                    Text("›", style = type.headlineLarge, color = p.primary)
                }
            }
        }
        Feedback(error)
        Continue(if (busy) "Opening…" else "+  Join as a new parent", !busy, create)
        BackLink("Change household", back)
    }
}

@Composable
private fun Join(busy: Boolean, error: String?, back: () -> Unit, join: (ParentFields) -> Unit) {
    var name by remember { mutableStateOf("") }
    var calls by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(AvatarColor.sage) }
    var badge by remember { mutableStateOf(Badge.heart) }
    val p = palette
    ScrollPage {
        Avatar(color, badge, 84)
        Text("Meet the new parent", style = type.headlineMedium)
        Paper {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Field("Your name", name, "Display name", !busy) { name = it }
                Field("What should I call you?", calls, "Dada, Mama, or your own nickname", !busy) {
                    calls = it
                }
                Text("Color  ·  ${color.label()}", style = type.labelLarge)
                Choices(AvatarColor.entries, color, { color = it }) { choice ->
                    Box(Modifier.size(31.dp).background(p.tints[choice.ordinal], CircleShape))
                }
                Text("Badge  ·  ${badge.label()}", style = type.labelLarge)
                Choices(Badge.entries, badge, { badge = it }) { choice ->
                    BadgeArt(choice, Modifier.size(33.dp))
                }
                Feedback(error)
                Continue(
                    if (busy) "Joining…" else "Join the family",
                    name.isNotBlank() && calls.isNotBlank() && !busy,
                ) {
                    join(ParentFields(name.trim(), calls.trim(), color, badge))
                }
            }
        }
        BackLink("Go back", back)
    }
}

@Composable
internal fun <T : Enum<T>> Choices(
    items: List<T>,
    value: T,
    choose: (T) -> Unit,
    icon: @Composable (T) -> Unit,
) {
    val p = palette
    FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (item in items) Box(
            Modifier.size(44.dp)
                .clip(CircleShape)
                .border(
                    if (item == value) 2.5.dp else 1.dp,
                    if (item == value) p.primary else p.edge,
                    CircleShape,
                )
                .semantics {
                    selected = item == value
                    contentDescription = item.label()
                }
                .clickable(role = Role.RadioButton) { choose(item) },
            contentAlignment = Alignment.Center,
        ) {
            icon(item)
        }
    }
}
