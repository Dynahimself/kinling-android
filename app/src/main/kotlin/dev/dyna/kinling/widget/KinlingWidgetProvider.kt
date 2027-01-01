package dev.dyna.kinling.widget

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.os.Bundle
import android.widget.RemoteViews
import androidx.work.*
import dev.dyna.kinling.*
import dev.dyna.kinling.R
import dev.dyna.kinling.art.Daylight
import dev.dyna.kinling.art.RoomDecor
import dev.dyna.kinling.art.SpaceWeather
import dev.dyna.kinling.data.KinlingStore
import dev.dyna.kinling.data.ParentVibe
import dev.dyna.kinling.net.*
import dev.dyna.kinling.notify.CareNotifier
import java.util.concurrent.TimeUnit
import dev.dyna.kinling.ui.theme.Theme
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import kotlin.math.*

class KinlingWidgetProvider : AppWidgetProvider() {
    override fun onEnabled(context:Context) {
        Widgets.schedule(context,(context.applicationContext as KinlingApp).store,true)
    }
    override fun onDisabled(context:Context) {
        Widgets.schedule(context,(context.applicationContext as KinlingApp).store,false)
    }
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray) {
        WorkManager.getInstance(context).enqueueUniqueWork("kinling-current",
            ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
                .setInputData(workDataOf(FORCE to true)).build())
    }
    override fun onAppWidgetOptionsChanged(context:Context,manager:AppWidgetManager,id:Int,options:Bundle) {
        onUpdate(context,manager,intArrayOf(id))
    }
}

class WidgetRefreshWorker(context:Context,params:WorkerParameters): CoroutineWorker(context,params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.Main.immediate) {
        val store=(applicationContext as KinlingApp).store
        val fresh=Widgets.refresh(applicationContext,store,inputData.getBoolean(FORCE,false))
        // The same reply carries the care alerts. Offline, an old one is no reason to knock.
        if(fresh || store.session==null) CareNotifier.widget(applicationContext,store)
        Result.success()
    }
}

/** Set when the launcher added or resized a widget, so it needs a picture even if ours hasn't changed. */
private const val FORCE="force"

internal object Widgets {
    private val turn=Mutex()

    private fun ids(context:Context)=AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context,KinlingWidgetProvider::class.java))

    /** One check every half hour serves the widget and the care alerts, while either is wanted. */
    fun schedule(context:Context,store:KinlingStore,pinned:Boolean=ids(context).isNotEmpty()) {
        val work=WorkManager.getInstance(context)
        if(!pinned && (store.session==null || !store.alerts)) {
            work.cancelUniqueWork("kinling-background")
            return
        }
        work.enqueueUniquePeriodicWork("kinling-background",
            ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30,TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(30,TimeUnit.MINUTES).build())
    }

    /** Fetch before drawing, so one refresh sends the launcher at most one picture per widget. */
    suspend fun refresh(context:Context,store:KinlingStore,force:Boolean=false): Boolean {
        val fresh=fetch(store)
        publish(context,store,force)
        return fresh
    }

    /** Compare both session and snapshot after IO. Never put old account data back on a launcher. */
    private suspend fun fetch(store:KinlingStore): Boolean {
        val session=store.session ?: return false
        val before=store.widget
        val api=KinlingApiClient(store.server,session.token)
        fun current()=session.token==store.session?.token && store.widget===before
        try {
            val result=try {
                api.widget(before?.kidId)
            } catch(e:ApiError) {
                if(e.code!="kid_not_found") throw e
                api.widget()
            }
            if(!current()) return false
            if(store.nursery?.kids?.none { it.id==result.kidId }==true) {
                val counted=store.coinVersion
                val kids=api.kids()
                if(!current()) return false
                // A run may have been paid while this was on its way. Then the jar here is the newer one.
                val newest=store.coinVersion==counted
                store.cache(if(newest) kids else kids.copy(householdCoins=store.nursery?.householdCoins),result.kidId)
                // And a payout still on its way has to notice that the jar was heard from.
                if(newest) store.coins(kids.householdCoins)
            }
            store.cacheWidget(result)
            return true
        } catch(e:ApiError) {
            if(session.token==store.session?.token) {
                if(e.status==401) store.signOut()
                // The jar belongs to the household, and is no emptier for it.
                else if(e.code=="no_kids" && store.widget===before)
                    store.cache(Nursery(emptyList(),session.householdName,store.nursery?.householdCoins))
            }
            return false
        }
    }

    /** Everything that changes the picture or its tap target. */
    private data class Face(val kid:WidgetSnapshot?,val theme:Theme,val light:Daylight,val weather:SpaceWeather,val decor:RoomDecor,
        val style:WidgetStyle,val vibe:ParentVibe) {
        // Only a digest outlives the process, so signing out leaves no family details behind.
        val digest get()="${theme.name} ${light.name} ${weather.name} ${decor.code} ${style.name} ${vibe.name} ${kid?.json()?.toString().hashCode()}"
    }

    private fun face(store:KinlingStore): Face {
        // The widget draws neither coins nor alerts, so a change in them isn't a new picture.
        val kid=store.widget?.takeIf { store.session!=null }
            ?.copy(updatedAt="",householdCoins=null,careAlerts=emptyList(),speciesProfile=null)
        // The empty nest has no time of day, so a signed-out launcher is drawn once and left alone.
        // The Living Room has no place for a parent's badge and an empty nest has no parent, so there it's no new picture either.
        return Face(kid,store.theme,if(kid==null) Daylight.Morning else Daylight.at(),store.weather,store.decor(kid?.room ?: Room.nursery),
            store.widgetStyle,if(kid==null || store.widgetStyle==WidgetStyle.LIVING_ROOM) ParentVibe.NONE else store.vibe)
    }

    /** Draw and send only when the picture differs from what the launcher already shows, or on [force]. */
    suspend fun publish(context:Context,store:KinlingStore,force:Boolean=false) {
        val manager=AppWidgetManager.getInstance(context)
        val shown=context.getSharedPreferences("kinling_widget",Context.MODE_PRIVATE)
        turn.withLock {
            while(true) {
                val ids=ids(context)
                val face=face(store)
                if(ids.isEmpty() || !force && shown.getString("face",null)==face.digest) return
                // Forget the old picture first, in case this is cancelled between two widgets.
                shown.edit().remove("face").apply()
                // The family can change while drawing. Start over instead of sending an old picture.
                if(ids.all { send(context,manager,it,store,face) }) {
                    shown.edit().putString("face",face.digest).apply()
                    return
                }
            }
        }
    }

    /** Stay below the RemoteViews binder budget even on very dense displays. Rounded down, or two halves of a pixel would go over it again. */
    internal fun pixels(width:Int,height:Int,density:Float):Pair<Int,Int> {
        val scale=min(density.coerceAtLeast(1.5f),sqrt(210000f/(width*height)))
        return (width*scale).toInt() to (height*scale).toInt()
    }

    private suspend fun send(context:Context,manager:AppWidgetManager,id:Int,store:KinlingStore,face:Face): Boolean {
        val kid=face.kid
        val options=manager.getAppWidgetOptions(id)
        val width=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,150).coerceIn(100,620)
        val height=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,150).coerceIn(100,420)
        val (across,down)=pixels(width,height,context.resources.displayMetrics.density)
        val bitmap=withContext(Dispatchers.Default) {
            WidgetRenderer.render(context,kid,face.theme,across,down,face.light,face.weather,face.decor,face.style,face.vibe)
        }
        if(face(store)!=face) return false
        val views=RemoteViews(context.packageName,R.layout.kinling_widget).apply {
            setImageViewBitmap(R.id.nest,bitmap)
            setContentDescription(R.id.nest,kid?.let { "${it.name}. ${it.thoughtBubble}. ${it.unreadNotesCount} unread notes." } ?: "Open Kinling")
            setOnClickPendingIntent(R.id.nest,PendingIntent.getActivity(context,id,MainActivity.visit(context,kid?.kidId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        manager.updateAppWidget(id,views)
        return true
    }
}
