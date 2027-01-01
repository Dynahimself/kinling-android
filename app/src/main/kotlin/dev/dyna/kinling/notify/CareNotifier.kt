package dev.dyna.kinling.notify

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import dev.dyna.kinling.*
import dev.dyna.kinling.R
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import java.time.ZonedDateTime

/**
 * Small knocks on the door, for a parent who isn't in the nursery right now.
 *
 * It never asks the server anything. It only reads what a background widget check or the live socket
 * just brought, so an alert goes away as soon as any parent has taken care of it. Main thread only.
 */
internal object CareNotifier {
    const val CARE = "kinling_care"
    const val NOTES = "kinling_notes"
    private const val HOUR = 3_600_000L

    /** One need of one kid never asks twice within this time, even if it was met in between. */
    const val COOLDOWN = 3 * HOUR
    /** What a parent has just seen inside the app can wait this long before we bring it up. */
    const val SEEN = HOUR
    /** One sound at most in this time, whoever needs whatever. The others slip in quietly. */
    const val HUSH = HOUR / 2
    /** Two open wishes per kid are plenty. The rest wait in the nursery. */
    const val WISHES = 2
    private const val ID = 1
    private const val TEST = "test"

    /** What we've just heard about a kid. [whole] is false when the alerts may have been trimmed. */
    private class News(
        val kidId: String,
        val portrait: Portrait,
        val name: String,
        val alerts: List<CareAlert>,
        val unread: Int,
        val whole: Boolean,
    )

    fun channels(context: Context) {
        manager(context).createNotificationChannels(
            listOf(
                NotificationChannel(CARE, "Kinling Care Needs", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Bath time, hungry tummies, bedtime, cuddles and eggs about to hatch"
                },
                NotificationChannel(NOTES, "Fridge Notes & Family", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When a Kinling leaves you a note on the fridge"
                },
            )
        )
    }

    fun allowed(context: Context) =
        manager(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    /** From the live nursery. It knows every kid, so a kid who has left takes their alerts along. */
    fun family(context: Context, store: KinlingStore, now: ZonedDateTime = ZonedDateTime.now()) {
        if (store.session == null) return forget(context)
        val kids = store.nursery?.kids ?: return
        tell(context, store, now, kids.map {
            News(it.id, it.portrait(), it.name, it.careAlerts, it.unreadNotesCount, true)
        }, true)
    }

    /** From the reply that has just redrawn the widget. The server puts at most two alerts in it. */
    fun widget(context: Context, store: KinlingStore, now: ZonedDateTime = ZonedDateTime.now()) {
        if (store.session == null) return forget(context)
        val kid = store.widget ?: return
        tell(context, store, now, listOf(
            News(kid.kidId, kid.portrait(), kid.name, kid.careAlerts, kid.unreadNotesCount, kid.careAlerts.size < WISHES)
        ), false)
    }

    /** A signed-out phone keeps no family details, not even on the lock screen. */
    private fun forget(context: Context) {
        val notebook = notebook(context)
        if (notebook.all.isEmpty()) return
        manager(context).cancelAll()
        notebook.edit().clear().apply()
    }

    private fun tell(context: Context, store: KinlingStore, now: ZonedDateTime, news: List<News>, everyone: Boolean) {
        val manager = manager(context)
        val notebook = notebook(context)
        val edit = notebook.edit()
        val time = now.toInstant().toEpochMilli()
        // Told and not settled yet, whether or not the parent has swiped it away since.
        val open = notebook.getStringSet("open", null).orEmpty().toMutableSet()
        fun settle(tag: String) {
            manager.cancel(tag, ID)
            open -= tag
        }
        if (everyone) {
            val home = news.map { it.kidId }.toSet()
            open.filter { it.kid !in home }.forEach(::settle)
            notebook.all.keys.filter { '/' in it && it.substringAfter('/').kid !in home }.forEach(edit::remove)
        }

        val speaking = store.alerts && !store.looking && !store.quietHours.covers(now.hour) && allowed(context)
        val shade = if (speaking) manager.activeNotifications.mapNotNull { it.tag }.toSet() else emptySet()
        var sound = notebook.getLong("sound", 0)
        fun fresh(since: Long, span: Long) = time - since in 0 until span
        fun post(channel: String, tag: String, kid: News, alert: CareAlert, quiet: Boolean = false) {
            val hush = quiet || fresh(sound, HUSH)
            if (!hush) sound = time
            show(context, store, channel, tag, kid.portrait, alert, MainActivity.visit(context, kid.kidId), hush)
            open += tag
        }

        for (kid in news) {
            val wishes = kid.alerts.filter { it.knocks && store.hears(it.need) }.sortedBy { it.rank }
                .distinctBy { it.slot }.associateBy { "${kid.kidId}/${it.slot}" }
            for (tag in open.filter { it.kid == kid.kidId && it.slot != NOTE && it !in wishes }) {
                // Missing from a trimmed list doesn't mean settled. Listed but no longer pressing does.
                val need = CareNeed.entries.find { it.name == tag.slot } ?: CareNeed.Other
                if (kid.whole || !store.hears(need) || kid.alerts.any { it.slot == tag.slot }) settle(tag)
            }
            for ((tag, alert) in wishes) {
                val told = notebook.getLong("told/$tag", 0)
                if (store.looking) edit.putLong("told/$tag", maxOf(told, time - COOLDOWN + SEEN))
                if (!speaking || tag in shade || fresh(told, COOLDOWN)) continue
                if (tag !in open && open.count { it.kid == kid.kidId && it.slot != NOTE } >= WISHES) continue
                post(CARE, tag, kid, alert)
                edit.putLong("told/$tag", time)
            }

            val tag = "${kid.kidId}/$NOTE"
            val known = notebook.getInt("known/$tag", kid.unread)
            if (kid.unread == 0 || !store.hears(CareNeed.Note)) {
                if (tag in open) settle(tag)
            } else if (kid.unread > known && speaking) {
                val note = kid.alerts.find { it.need == CareNeed.Note } ?: CareAlert(
                    "notes",
                    "gentle",
                    "${kid.name} left you ${if (kid.unread == 1) "a note" else "${kid.unread} notes"}",
                    "Up on the fridge, under the good magnet.",
                )
                // Another note soon after the last one updates the count without another sound.
                val told = notebook.getLong("told/$tag", 0)
                val again = fresh(told, COOLDOWN)
                post(NOTES, tag, kid, note, again)
                if (!again) edit.putLong("told/$tag", time)
            }
            // During quiet hours the old count stays, so the note is still news afterwards.
            if (store.looking || speaking || !store.hears(CareNeed.Note) || kid.unread < known || "known/$tag" !in notebook)
                edit.putInt("known/$tag", kid.unread)
        }
        edit.putLong("sound", sound).putStringSet("open", open).apply()
    }

    /** A sample for Settings, sent whatever the hour, so a parent can see and hear what to expect. */
    fun test(context: Context, store: KinlingStore) {
        val kid = store.widget
        val name = kid?.name ?: "Your Kinling"
        show(context, store, CARE, TEST, kid?.portrait() ?: Portrait(),
            CareAlert(TEST, "gentle", "$name says hi!", "Just checking that this door knock works. It does."),
            MainActivity.visit(context, kid?.kidId), false)
    }

    private fun show(context: Context, store: KinlingStore, channel: String, tag: String, portrait: Portrait,
        alert: CareAlert, visit: Intent, hush: Boolean) {
        val p = store.theme.palette()
        // An action of its own keeps one alert's kid from replacing another's.
        val open = PendingIntent.getActivity(context, 0, visit.setAction("dev.dyna.kinling.VISIT/$tag"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager(context).notify(tag, ID,
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.knock)
                .setLargeIcon(face(context, portrait, p))
                .setColor(p.primary.toArgb())
                .setContentTitle(alert.title)
                .setContentText(alert.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                .setCategory(if (channel == NOTES) NotificationCompat.CATEGORY_SOCIAL else NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setSilent(hush)
                .build())
    }

    /** A round photo of just the face, because the shade shows it no bigger than a thumb. */
    private fun face(context: Context, portrait: Portrait, p: Palette): Bitmap {
        val size = context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)
        val side = size.toFloat()
        val photo = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(photo).apply {
            drawColor(p.butter.toArgb())
            scale(1.34f, 1.34f, side / 2, side * if (portrait.stage < Stage.little_kid) .72f else .4f)
            KinlingArt(portrait, p).signature(this, side, side)
        }
        val round = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        Canvas(round).drawCircle(side / 2, side / 2, side / 2, paint)
        photo.recycle()
        return round
    }

    private const val NOTE = "Note"

    // A tag is "kid/need", and the need never holds a slash.
    private val String.kid get() = substringBeforeLast('/')
    private val String.slot get() = substringAfterLast('/')

    /** Two words for one need share a slot. A kind we've never heard of gets its own. */
    private val CareAlert.slot get() = if (need == CareNeed.Other) kind.replace('/', '_') else need.name

    /** Gentle mentions stay in the nursery. Bedtime and hatching are worth a knock however softly they're said. */
    private val CareAlert.knocks
        get() = need != CareNeed.Note && (rank < 2 || need == CareNeed.Sleep || need == CareNeed.Hatch)

    private fun KinlingStore.hears(need: CareNeed) = alerts && when (need) {
        CareNeed.Bath -> AlertTopic.BATH
        CareNeed.Tummy -> AlertTopic.TUMMY
        CareNeed.Sleep -> AlertTopic.SLEEP
        CareNeed.Note -> AlertTopic.NOTES
        else -> null
    } !in muted

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
    private fun notebook(context: Context) = context.getSharedPreferences("kinling_alerts", Context.MODE_PRIVATE)
}
