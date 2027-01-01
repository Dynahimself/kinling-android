package dev.dyna.kinling

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import kotlin.math.abs
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.widget.WidgetRenderer
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.games.LocalArcade
import dev.dyna.kinling.ui.scrapbook.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.ArcadeHost
import dev.dyna.nullblock.ui.breaksAWord
import dev.dyna.nullblock.ui.theme.LocalHouse
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

internal val parent = Parent("p1", "Alex", "Papa", AvatarColor.sage, Badge.star, null)
internal val session = Session("test_only", parent, "Our Nursery")
internal val mochi =
    KidSummary(
        "k1",
        "Mochi",
        Species.panda,
        Coat.classic,
        Spark.gentle,
        Stage.toddler,
        265,
        500,
        Mood.cozy,
        Pose.wave,
        Room.nursery,
        false,
        Accessory.leaf_crown,
        listOf(Accessory.none, Accessory.leaf_crown),
        Needs(82.0, 74.0, 91.0, 88.0, 65.0),
        "Papa! I saved you a spot on my rug.",
        1,
        null,
        "Sam",
        "2026-12-28T10:00:00Z",
    )

/** Lays out any screen of the app at any size, draws it, and complains about every label that does not fit. */
abstract class ScreenHarness : TidyLooper() {
    private val arcade by lazy { ArcadeHost(RuntimeEnvironment.getApplication()) }

    @After
    fun closeArcade() = runBlocking { arcade.close() }

    internal fun render(
        file: String?,
        width: Int = 390,
        height: Int = 844,
        theme: Theme = Theme.STORYBOOK,
        inspect: (List<SemanticsNode>) -> Unit = {},
        scale: Float = 1f,
        look: (Bitmap) -> Unit = {},
        screen: @Composable () -> Unit,
    ) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val view = ComposeView(activity)
        activity.setContentView(view)
        view.setContent {
            KinlingTheme(theme) {
                CompositionLocalProvider(LocalMotion provides Motion.STILL, LocalArcade provides arcade, LocalHouse provides theme,
                    LocalDensity provides Density(LocalDensity.current.density, scale)) {
                    val framed = file == "connect_portrait" || file?.startsWith("parent_picker") == true
                    Page(framed = framed) { screen() }
                }
            }
        }
        fun find(v: View): RootForTest? =
            v as? RootForTest
                ?: (v as? ViewGroup)?.let { g ->
                    (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) }
                }
        val root = find(view)!!
        val density = activity.resources.displayMetrics.density
        fun size(dp: Int) =
            View.MeasureSpec.makeMeasureSpec((dp * density).toInt(), View.MeasureSpec.EXACTLY)
        repeat(4) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64))
            view.measure(size(width), size(height))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            root.measureAndLayoutForTest()
        }
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        val seen = runCatching { look(image) }
        if (file != null) image.save(file) else image.recycle()
        seen.getOrThrow()
        val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
        inspect(nodes)
        val labels =
            nodes.flatMap { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
                results
            }
        check(labels.isNotEmpty())
        val cut =
            labels.filter { t ->
                t.multiParagraph.didExceedMaxLines ||
                    t.multiParagraph.height > t.size.height + 1 ||
                    (0 until t.lineCount).any {
                        t.getLineRight(it) - t.getLineLeft(it) > t.size.width + 1 || t.breaksAWord(it)
                    }
            }
        check(cut.isEmpty()) {
            "$file $width x $height clipped ${cut.map { it.layoutInput.text.text }}"
        }
        view.disposeComposition()
        controller.pause().stop().destroy()
    }

    @Composable
    internal fun sample(kid:KidSummary=mochi,coins:Int?=120):Family {
        val context=LocalContext.current
        val scope=rememberCoroutineScope()
        val p=palette
        return remember {
            val store=KinlingStore(context)
            store.signIn("http://127.0.0.1:1",session)
            store.cache(Nursery(listOf(kid),"Our Nursery",coins),kid.id)
            store.appearance(p.theme)
            Family(store,session,scope,Catalog.bundled(context)) {}.apply {
                connection=Connection.Live
                detail=KidDetail(kid,traits,book.favorites,book.myBond,listOf(
                    CoParent("p2","Sam","Mama",AvatarColor.rose,Badge.heart,
                        java.time.Instant.now().minusSeconds(1200).toString(),"Read a star story")
                ),emptyList(),emptyList())
                speech=if(kid.stage==Stage.egg) Speech("Tap, tap… A tiny heartbeat taps back!","wiggle")
                else Speech("Papa! Sunny circles! Can we save one for our star hunt with Mama?","nom",
                    listOf(ToolEffect("favorite_learned","Loves Honey Pancakes"),ToolEffect("promise_made","New plan: Star hunt")))
                parents=listOf(Parent("p2","Sam","Mama",AvatarColor.rose,Badge.heart,null))
                online=listOf("p2")
            }
        }
    }

    internal val date="2026-12-29T16:30:00Z"
    internal val traits=Personality(72.0,85.0,68.0,41.0,76.0,62.0)
    internal fun memory(id:String,who:Parent,category:String,fact:String,hearts:Int,pinned:Boolean=false)=
        ParentMemory(id,category,fact,hearts,pinned,"llm",date,date,who.id,who.displayName)
    internal val sam=Parent("p2","Sam","Mama",AvatarColor.rose,Badge.heart,null)
    internal val ours=listOf(
        memory("m1",parent,"inside_joke","Papa calls pancakes sunny circles. We always save the tiniest one for Mama.",5,true),
        memory("m2",parent,"habit","Papa checks under my bed for sleepy dragons. He says there are two.",4))
    internal val book=Memories(ours,
        listOf(Milestone("s","Our first blanket fort","We made a roof with two quilts and read until the stars came out.",Mood.proud,listOf("Alex","Sam"),date)),
        listOf(Favorite("f","food","Honey Pancakes","loves","Sunny circles with the sticky edges!",date),
        Favorite("q","quirk","Calls bath “spash”","loves","Says it with both paws in the air.",date)),
        Bond("p1",68.0,74.0,"Loves your silly monster voices at bath time.",19,date),
        ours+memory("m3",sam,"moment","Mama let me stir the star soup. I only spilled a little.",4)+
            memory("m4",sam,"preference","Mama hums the moon song when it rains.",3),
        listOf(
            Keepsake("k1","drawing","Bumpy Green Frog","He has one tooth and a very good hat.",listOf("Alex"),date),
            Keepsake("k2","treasure","The Moon Pebble","Found under the third puddle.",listOf("Sam"),date),
            Keepsake("k3","song","The Splashy Song","It goes splish, splish, BOO.",listOf("Alex","Sam"),date),
            Keepsake("k4","craft","Paper Crane","It can fly if you believe in it.",listOf("Sam"),date)),
        listOf(
            promise("pr1","promise","Pillow fort tonight","A giant blanket cave, right after dinner.","open","Alex"),
            promise("pr2","question","A question for Mama","Do fireflies ever get tired of glowing?","open","Sam"),
            promise("pr3","wish","See a real shooting star","","open",null),
            promise("pr4","plan","Plant sunflower seeds","","kept","Sam")),
        listOf(CoParentHighlight("p2","Sam","Mama",listOf("Played Star Catch (score 14)","Read a bedtime star story","Went shiny pebble hunting"),
            java.time.Instant.now().minusSeconds(1200).toString())))
    internal fun promise(id:String,kind:String,title:String,detail:String,status:String,who:String?)=
        KidPromise(id,kind,title,detail,status,"shared",who,"",date,date)
    internal val stats=ActionStats(42,mapOf("feed" to 12,"play" to 9),mapOf("star_catch" to 14,"block_tower" to 9,"peek_a_boo" to 6),
        listOf(TopOption("honey_pancakes","Honey Pancakes",5),TopOption("bedtime_story","Read Bedtime Story",4),TopOption("shiny_pebble_hunt","Shiny Pebble Hunt",3)))
    internal val notes=listOf(
        FridgeNote("n1","k1","Sam","p1","Mama and I stacked SEVEN blocks! I saved the blue one so you can do the top.","blocks",false,date),
        FridgeNote("n2","k1","Sam","p1","I saw a star that looked like your hat. Please wear it for our story tonight!","star",false,date),
        FridgeNote("n3","k1","Sam","p1","We made sunny circles. There’s one for you under the little red bowl.","pancake",true,date))

    @Composable
    internal fun preview(panel:Panel?=null,game:Game?=null,kid:KidSummary=mochi,tab:Tab=Tab.Nursery,coins:Int?=120,time:Daylight=Daylight.Morning,
        setup:Family.()->Unit={}) {
        val home=sample(kid,coins)
        remember(home) {
            home.setup()
            home.panel=panel
            home.game=game
            home.tab=tab
            Unit
        }
        Household(home,time=time)
    }

    internal fun raised(kid:KidSummary,vararg alerts:CareAlert)=
        kid.copy(speciesProfile=Catalog.bundled(RuntimeEnvironment.getApplication()).nature(kid.species),careAlerts=alerts.toList())
    internal val dusty get()=raised(mochi.copy(name="Pebble",species=Species.chinchilla,mood=Mood.messy,equippedAccessory=Accessory.none,
            needs=Needs(64.0,81.0,22.0,77.0,58.0)),
        CareAlert("bath","soon","Pebble needs a velvet dust bath!","Where did the poof go? Pour a bowl of dust and stand back."),
        CareAlert("notes","gentle","Pebble left you a note","It is up on the fridge, under the good magnet."))
    internal val noodle get()=raised(mochi.copy(name="Noodle",species=Species.snake,equippedAccessory=Accessory.rain_hat),
        CareAlert("sleep","soon","It's bedtime for Noodle","The warm part of the day is over. Got a blanket that remembers the sun?"))
    internal val fig get()=raised(mochi.copy(name="Fig",species=Species.bat),
        CareAlert("hunger","soon","Fig is really hungry","Sweet Fig Nectar would be a dream, and warm toast is always free."))

    internal fun chapter(chapter:Chapter,file:String?,width:Int=390,height:Int=1030,theme:Theme=Theme.STORYBOOK,about:String?=null,
        data:Memories=book,totals:ActionStats?=stats,tapped:Tapped?=null,error:String?=null,scale:Float=1f) =
        render(file,width,height,theme) {
            val home=sample()
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,scale)) { Shell(Tab.Scrapbook,{}) {
                Column(Modifier.widthIn(max=695.dp).fillMaxSize().padding(horizontal=14.dp)) {
                    ScrapHeader(home,mochi,chapter) {}
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=9.dp),
                        verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        when(chapter) {
                            Chapter.Memories -> MemoriesPage(mochi,data,home.family,about,false,tapped,error,{},{},{},{})
                            Chapter.Growth -> GrowingUp(mochi,traits,data,totals,home.family,home.catalog,false,tapped,error,{ _,_ -> },{})
                            else -> NoteCards(notes,"Papa",false) {}
                        }
                    }
                }
            } }
        }

    @Composable
    internal fun doodleSheet(shelf:ThemeShelf) {
        Column {
            for(theme in Theme.entries.filter { it.shelf==shelf }) CompositionLocalProvider(LocalPalette provides theme.palette(),
                androidx.compose.material3.LocalContentColor provides theme.palette().ink) {
                Column(Modifier.fillMaxWidth().background(palette.card).padding(10.dp)) {
                    androidx.compose.material3.Text(theme.title)
                    for(row in listOf("keepsake_saved","promise_made","promise_updated","question_queued","kid_word_coined","plan","wish",
                        "drawing","craft","treasure","story","song","inside_joke","hands","breezy","rainy","petals","snowy").chunked(7)) Row {
                        for(tag in row) Row(Modifier.padding(5.dp)) {
                            Doodle(tag,Modifier.size(50.dp))
                            Doodle(tag,Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    /** Walk out of the bubble through its tail. The card must run unbroken to a border on every line. */
    private fun checkTail(theme:Theme,wide:Bitmap,square:Bitmap) {
        val card=theme.palette().card.toArgb()
        val edge=theme.palette().edge.toArgb()
        fun near(a:Int,b:Int)=listOf(16,8,0).all { abs((a shr it and 255)-(b shr it and 255))<30 }
        fun walk(name:String,reach:IntRange,pixel:(Int)->Int) {
            val out=generateSequence(0) { it+1 }.first { pixel(it)!=card }
            check(out in reach) { "$theme $name tail ends after $out px" }
            check((out..out+4).any { near(pixel(it),edge) }) { "$theme $name tail has no border" }
        }
        // Starts 6 units inside the bubble. A seam at its edge would stop the walk short.
        for(y in 127..141) walk("wide $y",12..40) { wide.getPixel(255-it,y) }
        for(x in 128..142) walk("square $x",9..32) { square.getPixel(x,192-it) }
    }

    /** Three to a row, each checked for its tail, its shades and an empty nursery that looks different. */
    internal fun widgetSheet(shelf:ThemeShelf,name:String) {
        val worn=Theme.entries.filter { it.shelf==shelf }
        val context=RuntimeEnvironment.getApplication()
        val sheet=Bitmap.createBitmap(1590,570*((worn.size+2)/3),Bitmap.Config.ARGB_8888)
        val c=Canvas(sheet)
        val themes=mutableSetOf<Int>()
        for((index,theme) in worn.withIndex()) {
            val snapshot=mochi.snapshot(date)
            val wide=WidgetRenderer.render(context,snapshot,theme,510,250,Daylight.Morning)
            val square=WidgetRenderer.render(context,snapshot,theme,280,280,Daylight.Morning)
            val blank=WidgetRenderer.render(context,null,theme,255,260)
            val samples=mutableSetOf<Int>()
            var hash=1
            for(x in 0 until wide.width step 4) for(y in 0 until wide.height step 4) {
                val pixel=wide.getPixel(x,y)
                samples.add(pixel)
                hash=31*hash+pixel
            }
            check(samples.size>150)
            themes.add(hash)
            check(!blank.sameAs(square))
            checkTail(theme,wide,square)
            c.drawBitmap(wide,10f+index%3*530,10f+index/3*570,null)
            c.drawBitmap(square,125f+index%3*530,278f+index/3*570,null)
            wide.recycle()
            square.recycle()
            blank.recycle()
        }
        check(themes.size==worn.size)
        sheet.save(name)
    }
}
