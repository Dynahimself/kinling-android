package dev.dyna.kinling

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import dev.dyna.kinling.data.*
import dev.dyna.kinling.ui.scrapbook.*
import dev.dyna.kinling.widget.WidgetRenderer
import org.robolectric.RuntimeEnvironment
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.adopt.AdoptScreen
import dev.dyna.kinling.ui.connect.*
import dev.dyna.kinling.ui.games.LocalArcade
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.ArcadeHost
import dev.dyna.nullblock.ui.theme.LocalHouse
import java.time.Duration
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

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

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    qualifiers = "w390dp-h844dp-xhdpi",
    application = android.app.Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensScreenshotTest : TidyLooper() {
    private val arcade by lazy { ArcadeHost(RuntimeEnvironment.getApplication()) }

    @After
    fun closeArcade() = runBlocking { arcade.close() }

    private fun render(
        file: String?,
        width: Int = 390,
        height: Int = 844,
        theme: Theme = Theme.STORYBOOK,
        inspect: (List<SemanticsNode>) -> Unit = {},
        screen: @Composable () -> Unit,
    ) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val view = ComposeView(activity)
        activity.setContentView(view)
        view.setContent {
            KinlingTheme(theme) {
                CompositionLocalProvider(LocalMotion provides Motion.STILL, LocalArcade provides arcade, LocalHouse provides theme) {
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
        if (file != null) image.save(file) else image.recycle()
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
                        t.getLineRight(it) - t.getLineLeft(it) > t.size.width + 1
                    }
            }
        check(cut.isEmpty()) {
            "$file $width x $height clipped ${cut.map { it.layoutInput.text.text }}"
        }
        view.disposeComposition()
        controller.pause().stop().destroy()
    }

    @Test
    fun connect() =
        render("connect_portrait") {
            Welcome(
                "100.64.0.1:8420",
                "test",
                Health(true, "kinling-server", "1", "Our Nursery", true, null, 2, 1),
                false,
                null,
                {},
                {},
                {},
                {},
            )
        }

    @Test
    fun profiles() {
        render("parent_picker_portrait") { profilesContent() }
        render("parent_picker_cottage", theme = Theme.COTTAGE) { profilesContent() }
    }

    @Composable
    private fun profilesContent() {
        ParentPicker(
            Verified(
                true,
                "Our Nursery",
                listOf(
                    parent,
                    Parent("p2", "Sam", "Mama", AvatarColor.rose, Badge.heart, null),
                ),
            ),
            false,
            null,
            {},
            {},
            {},
        )
    }

    private fun checkSpecies(nodes: List<SemanticsNode>) {
        val tiles = Species.entries.map { species ->
            val label = species.label()
            val tile = nodes.single {
                it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(label)
            }
            val text = nodes.single {
                it.config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text == label
            }
            val layouts = mutableListOf<TextLayoutResult>()
            text.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
            val layout = layouts.single()
            check(layout.lineCount <= label.split(' ').size) { "Split word in $label" }
            val inset = with(layout.layoutInput.density) { 4.dp.toPx() }
            val left = text.positionInRoot.x - tile.positionInRoot.x
            check(left >= inset && left + text.size.width <= tile.size.width - inset) {
                "Crowded label: $label"
            }
            tile
        }
        for (row in tiles.groupBy { it.positionInRoot.y }.values) {
            check(row.map { it.size.height }.distinct().size == 1) { "Uneven species row" }
        }
    }

    @Test
    fun adopt() = render("adopt_portrait", height = 980, inspect = ::checkSpecies) {
        AdoptScreen(false, null, {}, Catalog.bundled(LocalContext.current)::nature) {}
    }

    @Test
    fun scaledSpecies() {
        for (width in listOf(320, 390)) {
            render("adopt_${width}_large", width, 1400, inspect = ::checkSpecies) {
                val large = Density(LocalDensity.current.density, fontScale = 1.3f)
                CompositionLocalProvider(LocalDensity provides large) {
                    AdoptScreen(false, null, {}, Catalog.bundled(LocalContext.current)::nature) {}
                }
            }
        }
    }

    @Composable
    private fun sample(kid:KidSummary=mochi,coins:Int?=120):Family {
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

    private val date="2026-12-29T16:30:00Z"
    private val traits=Personality(72.0,85.0,68.0,41.0,76.0,62.0)
    private fun memory(id:String,who:Parent,category:String,fact:String,hearts:Int,pinned:Boolean=false)=
        ParentMemory(id,category,fact,hearts,pinned,"llm",date,date,who.id,who.displayName)
    private val sam=Parent("p2","Sam","Mama",AvatarColor.rose,Badge.heart,null)
    private val ours=listOf(
        memory("m1",parent,"inside_joke","Papa calls pancakes sunny circles. We always save the tiniest one for Mama.",5,true),
        memory("m2",parent,"habit","Papa checks under my bed for sleepy dragons. He says there are two.",4))
    private val book=Memories(ours,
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
    private fun promise(id:String,kind:String,title:String,detail:String,status:String,who:String?)=
        KidPromise(id,kind,title,detail,status,"shared",who,"",date,date)
    private val stats=ActionStats(42,mapOf("feed" to 12,"play" to 9),mapOf("star_catch" to 14,"block_tower" to 9,"peek_a_boo" to 6),
        listOf(TopOption("honey_pancakes","Honey Pancakes",5),TopOption("bedtime_story","Read Bedtime Story",4),TopOption("shiny_pebble_hunt","Shiny Pebble Hunt",3)))
    private val notes=listOf(
        FridgeNote("n1","k1","Sam","p1","Mama and I stacked SEVEN blocks! I saved the blue one so you can do the top.","blocks",false,date),
        FridgeNote("n2","k1","Sam","p1","I saw a star that looked like your hat. Please wear it for our story tonight!","star",false,date),
        FridgeNote("n3","k1","Sam","p1","We made sunny circles. There’s one for you under the little red bowl.","pancake",true,date))

    @Composable
    private fun preview(panel:Panel?=null,game:Game?=null,kid:KidSummary=mochi,tab:Tab=Tab.Nursery,coins:Int?=120,
        setup:Family.()->Unit={}) {
        val home=sample(kid,coins)
        remember(home) {
            home.setup()
            home.panel=panel
            home.game=game
            home.tab=tab
            Unit
        }
        Household(home,time=Daylight.Morning)
    }

    @Test fun phone() = render("nursery_live_portrait") { preview() }
    @Test fun waydroid() = render("nursery_live_landscape",1050,590,Theme.COTTAGE) { preview() }
    @Test fun egg() = render("nursery_egg_portrait",theme=Theme.COTTAGE) {
        preview(kid=mochi.copy(stage=Stage.egg,growthXp=24,nextStageXp=50,unreadNotesCount=0))
    }
    @Test fun cooking()=render("care_sheet_portrait") { preview(Panel.Food) }
    @Test fun game()=render("minigame_portrait",theme=Theme.STICKERBOOK) { preview(game=Game.star_catch) }
    @Test fun shortWindow() = render("game_short_landscape",720,360) { preview(game=Game.block_tower) }
    @Test fun narrow() = render("nursery_small_portrait",320,660,Theme.STICKERBOOK) {
        val home=sample()
        remember(home) {
            home.store.update(mochi.copy(name="Basil",id="k2",species=Species.otter))
            home.store.update(mochi.copy(name="Juniper",id="k3",species=Species.bunny))
            home.connection=Connection.Retrying
            Unit
        }
        Household(home,time=Daylight.Morning)
    }
    private fun raised(kid:KidSummary,vararg alerts:CareAlert)=
        kid.copy(speciesProfile=Catalog.bundled(RuntimeEnvironment.getApplication()).nature(kid.species),careAlerts=alerts.toList())
    private val dusty get()=raised(mochi.copy(name="Pebble",species=Species.chinchilla,mood=Mood.messy,equippedAccessory=Accessory.none,
            needs=Needs(64.0,81.0,22.0,77.0,58.0)),
        CareAlert("bath","soon","Pebble needs a velvet dust bath!","Where did the poof go? Pour a bowl of dust and stand back."),
        CareAlert("notes","gentle","Pebble left you a note","It is up on the fridge, under the good magnet."))
    private val noodle get()=raised(mochi.copy(name="Noodle",species=Species.snake,equippedAccessory=Accessory.rain_hat),
        CareAlert("sleep","soon","It's bedtime for Noodle","The warm part of the day is over. Got a blanket that remembers the sun?"))
    private val fig get()=raised(mochi.copy(name="Fig",species=Species.bat),
        CareAlert("hunger","soon","Fig is really hungry","Sweet Fig Nectar would be a dream, and warm toast is always free."))

    @Test fun coinsAndAlert() {
        render("nursery_coins_alert_portrait") { preview(kid=dusty) }
        render("nursery_coins_alert_small",320,700,Theme.STICKERBOOK) { preview(kid=noodle,coins=1480) }
        render("nursery_coins_alert_landscape",1050,590,Theme.COTTAGE) { preview(kid=fig,coins=7) }
        render(null,320,626,Theme.COTTAGE) { preview(kid=fig,coins=99999) }
    }
    @Test fun pricedCare() {
        render("care_sheet_coins_portrait") { preview(Panel.Food,kid=fig,coins=11) }
        render("care_sheet_bath_portrait",theme=Theme.STICKERBOOK) { preview(Panel.Bath,kid=dusty) }
        render("care_sheet_bedtime_portrait",theme=Theme.COTTAGE) { preview(Panel.Bedtime,kid=noodle) }
        render("care_sheet_small",320,640) { preview(Panel.Food,kid=dusty,coins=0) }
        render(null) { preview(Panel.Food,coins=null) }
    }
    @Test fun emptyJar() {
        render("nursery_shortage_portrait") { preview(kid=fig,coins=8) {
            fail(ApiError(409,"insufficient_coins","You need 14 coins (you have 8)",required=14,balance=8))
        } }
        render("coin_jar_offline") { preview(Panel.Coins) }
    }
    @Test fun preferences() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        render("settings_portrait",height=1850) { preview(tab=Tab.Settings) }
        render("settings_landscape",1024,1240) { preview(tab=Tab.Settings) }
    }
    @Test fun preferencesBeforePermission()=render("settings_permission_small",320,2160,Theme.COTTAGE) { preview(tab=Tab.Settings) }

    private fun chapter(chapter:Chapter,file:String?,width:Int=390,height:Int=1030,theme:Theme=Theme.STORYBOOK,about:String?=null,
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

    @Test fun scrapbook() {
        chapter(Chapter.Memories,"scrapbook_memories_portrait",height=1240)
        chapter(Chapter.Growth,"scrapbook_growth_portrait",height=2880,theme=Theme.COTTAGE)
        chapter(Chapter.Notes,"scrapbook_notes_portrait",theme=Theme.STICKERBOOK)
    }

    @Test fun scrapbookFitsEveryWindow() {
        chapter(Chapter.Memories,"scrapbook_memories_small",320,900,Theme.STICKERBOOK,"p2")
        chapter(Chapter.Memories,"scrapbook_memories_landscape",1050,590,Theme.COTTAGE)
        chapter(Chapter.Growth,"scrapbook_growth_small",320,3160,Theme.STICKERBOOK,
            tapped=Tapped("pr4",book.promises.last(),PromiseStatus.kept))
        chapter(Chapter.Growth,"scrapbook_growth_landscape",1050,1960,tapped=Tapped("pr1"),error="Couldn’t reach your household.")
        for(theme in Theme.entries) chapter(Chapter.Growth,null,412,3000,theme,
            data=book.copy(keepsakes=emptyList(),promises=emptyList(),coParentHighlights=emptyList()),
            totals=ActionStats(0,emptyMap(),emptyMap(),emptyList()))
        for(width in listOf(320,390)) {
            chapter(Chapter.Memories,null,width,1900,Theme.COTTAGE,scale=1.3f)
            chapter(Chapter.Growth,if(width==320) "scrapbook_growth_large" else null,width,3900,Theme.COTTAGE,scale=1.3f)
        }
        chapter(Chapter.Growth,null,720,360)
    }

    @Test fun doodles() = render("doodles_family",600,560) {
        Column {
            for(theme in Theme.entries) CompositionLocalProvider(LocalPalette provides theme.palette()) {
                Column(Modifier.fillMaxWidth().background(palette.card).padding(10.dp)) {
                    androidx.compose.material3.Text(theme.label())
                    for(row in listOf("keepsake_saved","promise_made","promise_updated","question_queued","kid_word_coined","plan","wish",
                        "drawing","craft","treasure","story","song","inside_joke","hands").chunked(7)) Row {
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

    @Test fun widgets() {
        val context=RuntimeEnvironment.getApplication()
        val sheet=Bitmap.createBitmap(1590,570,Bitmap.Config.ARGB_8888)
        val c=Canvas(sheet)
        val themes=mutableSetOf<Int>()
        for((index,theme) in Theme.entries.withIndex()) {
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
            c.drawBitmap(wide,10f+index*530,10f,null)
            c.drawBitmap(square,125f+index*530,278f,null)
            wide.recycle()
            square.recycle()
            blank.recycle()
        }
        check(themes.size==3)
        sheet.save("widget_preview_themes")
    }

    @Test fun compact() {
        render(null,320,626) { preview() }
        render(null,720,360) { preview() }
        render(null,320,540,inspect=::checkSpecies) { AdoptScreen(false,null,{},Catalog.bundled(LocalContext.current)::nature) {} }
        render(null,320,560,theme=Theme.STICKERBOOK) { preview(Panel.Clothes) }
        render(null,840,450) { preview(Panel.Play) }
    }
}
