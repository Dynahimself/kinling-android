package dev.dyna.kinling.ui.scrapbook

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.art.*
import dev.dyna.kinling.audio.Cue
import dev.dyna.kinling.data.Catalog
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.connect.Avatar
import dev.dyna.kinling.ui.nursery.KidPicker
import dev.dyna.kinling.ui.theme.*
import dev.dyna.nullblock.ui.components.shrunk
import kotlin.math.roundToInt
import kotlinx.coroutines.*

internal enum class Chapter(val title:String) {
    Memories("Memories"),Growth("Growing up"),Notes("Fridge notes"),Diary("Journal")
}

/** Something that can't be brought back, so we ask first. */
private class Goodbye(val title:String,val icon:String,val quote:String,val note:String,val confirm:String,
    val remove:suspend ()->Unit)

/** A 1.0 server sends only our own memories, and doesn't say so. */
private fun ParentMemory.labelled(me:Parent)=if(parentId.isNotBlank()) this else copy(parentId=me.id,parentName=me.displayName)
internal fun Memories.labelled(me:Parent)=copy(familyMemories=familyMemories.ifEmpty { myMemories }.map { it.labelled(me) })

@Composable
internal fun Scrapbook(home: Family,kid: KidSummary,wide: Boolean) {
    var page by remember { mutableStateOf(Chapter.Memories) }
    var book by remember { mutableStateOf<Memories?>(null) }
    var stats by remember { mutableStateOf<ActionStats?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var about by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var memory by remember { mutableStateOf<ParentMemory?>(null) }
    var leaving by remember { mutableStateOf<Goodbye?>(null) }
    var tapped by remember { mutableStateOf<Tapped?>(null) }
    var loading by remember { mutableStateOf(true) }
    // Nothing announces a corrected memory or a settled promise, so turning to a page asks again.
    // The other two chapters load, and report trouble, by themselves.
    LaunchedEffect(home.revision,version,page) {
        if(page==Chapter.Notes || page==Chapter.Diary) return@LaunchedEffect
        loading=true
        try {
            coroutineScope {
                // A 1.0 server has no such page. The rest of the scrapbook opens without it.
                val world=async { try { home.api.world(kid.id) } catch(e: ApiError) { null } }
                book=home.api.memories(kid.id).labelled(home.me)
                world.await()?.let { stats=it.actionStats }
            }
            if (!editing && leaving == null) home.error=null
        } catch(e: ApiError) {
            tapped=null
            home.fail(e)
        }
        // Skipped on cancellation, when a newer request already owns this flag.
        loading=false
    }
    fun edit(item: ParentMemory?) {
        home.error=null
        memory=item
        editing=true
    }
    fun ask(goodbye:Goodbye) {
        home.error=null
        tapped=null
        leaving=goodbye
    }
    fun close() {
        if(home.busy) return
        editing=false
        leaving=null
        home.error=null
    }
    fun change(item: ParentMemory?, fields: MemoryFields) = home.action {
        val updated=(if(item==null) home.api.addMemory(kid.id,fields) else home.api.updateMemory(kid.id,item.id,fields)).labelled(home.me)
        book=book?.run {
            copy(familyMemories=if(item==null) listOf(updated)+familyMemories
                else familyMemories.map { if(it.id==updated.id) updated else it })
        }
        // A new memory is always about us. Don't hide it behind the co-parent's filter.
        if(item==null && about!=home.me.id) about=null
        editing=false
        tapped=null
        home.sound(Cue.Chime)
        version++
    }
    fun settle(item:KidPromise,status:PromiseStatus) {
        if(home.busy) return
        tapped=Tapped(item.id,tapped?.undo.takeIf { status==PromiseStatus.open },tapped?.status)
        home.action {
            val updated=home.api.updatePromise(kid.id,item.id,status)
            book=book?.run { copy(promises=promises.map { if(it.id==updated.id) updated else it }) }
            tapped=if(status==PromiseStatus.open) null else Tapped(item.id,item,status)
            home.sound(if(status==PromiseStatus.kept) Cue.Giggle else Cue.Drop)
            version++
        }
    }
    fun remove(goodbye:Goodbye) = home.action {
        try {
            goodbye.remove()
        } catch(e:ApiError) {
            // Our co-parent got there first.
            if(e.code !in listOf("memory_not_found","keepsake_not_found")) throw e
        }
        leaving=null
        home.sound(Cue.Drop)
        version++
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        val modal=editing || leaving!=null
        Column(Modifier.widthIn(max=695.dp).fillMaxSize()
            .then(if(modal) Modifier.clearAndSetSemantics {} else Modifier).padding(horizontal=14.dp)) {
            ScrapHeader(home,kid,page) {
                page=it
                tapped=null
                home.error=null
                home.sound(Cue.Drop)
            }
            key(page) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=9.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    // A failed tap explains itself on its own card, which may be far down the page.
                    if(!modal && page!=Chapter.Notes && tapped==null) {
                        Feedback(home.error)
                        if(home.error!=null) BackLink("Refresh scrapbook") {
                            home.error=null
                            version++
                            home.refresh()
                        }
                    }
                    when(page) {
                        Chapter.Notes -> Notes(home,kid)
                        Chapter.Diary -> Diary(home,kid)
                        else -> {
                            val data=book
                            if(data==null) {
                                if(loading) Text("Opening the scrapbook…")
                            } else if(page==Chapter.Memories) MemoriesPage(kid,data,home.family,about,home.busy,tapped,home.error,{
                                about=it
                                tapped=null
                                home.error=null
                                home.sound(Cue.Drop)
                            },::edit,{
                                tapped=Tapped(it.id)
                                change(it,MemoryFields(pinned=!it.pinned))
                            },{
                                ask(Goodbye("Forget this memory?","heart",it.fact,
                                    "${kid.name} will stop remembering this about ${it.name(home.me)}.","Delete memory") {
                                    home.api.deleteMemory(kid.id,it.id)
                                    book=book?.run { copy(familyMemories=familyMemories-it) }
                                })
                            })
                            else GrowingUp(kid,home.detail?.personality,data,stats,home.family,home.catalog,home.busy,
                                tapped,home.error,::settle) {
                                ask(Goodbye("Take this out of the box?",it.kind,it.title,
                                    "It leaves the keepsake box for the whole family.","Remove keepsake") {
                                    home.api.deleteKeepsake(kid.id,it.id)
                                    book=book?.run { copy(keepsakes=keepsakes-it) }
                                })
                            }
                        }
                    }
                }
            }
        }
        if (editing) Sheet(if(memory==null) "Add memory" else "Edit memory","heart",wide,::close) {
            Editor(memory,home.me,home.busy,home.error) { change(memory,it) }
        }
        leaving?.let { goodbye ->
            Sheet(goodbye.title,goodbye.icon,wide,::close,true) {
                Text(goodbye.quote,style=type.bodyLarge)
                Text(goodbye.note,style=type.bodyMedium)
                Feedback(home.error)
                Continue(goodbye.confirm,!home.busy) { remove(goodbye) }
                BackLink("Keep it") { close() }
            }
        }
    }
}

@Composable
internal fun ScrapHeader(home:Family,kid: KidSummary,page: Chapter,choose: (Chapter)->Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Kinling(kid.portrait().copy(pose=Pose.draw),Modifier.size(60.dp),frozen)
        Column(Modifier.weight(1f)) {
            Text("${kid.name}’s scrapbook",style=type.headlineMedium)
            Text(home.session.householdName,style=type.labelMedium,color=palette.primary)
        }
    }
    KidPicker(home,kid)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns=if(maxWidth>=490.dp) 4 else 2
        Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
            for(items in Chapter.entries.chunked(columns)) Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                for(item in items) Pill(if(item==Chapter.Notes && kid.unreadNotesCount>0) "${item.title} · ${kid.unreadNotesCount}" else item.title,
                    page==item,Modifier.weight(1f),compact=true) { choose(item) }
            }
        }
    }
}

private fun ParentMemory.name(me:Parent)=if(parentId==me.id) "you" else parentName

/** [family] starts with us. [about] is the parent whose memories are open, or null for everyone's. */
@Composable
internal fun MemoriesPage(kid: KidSummary,data: Memories,family:List<Parent>,about:String?,busy:Boolean,tapped:Tapped?,error:String?,
    choose:(String?)->Unit,edit:(ParentMemory?)->Unit,pin:(ParentMemory)->Unit,delete:(ParentMemory)->Unit) {
    val p=palette
    val me=family.first()
    val people=data.familyMemories.distinctBy { it.parentId }.sortedWith(compareBy({ it.parentId!=me.id },{ it.parentName }))
    val open=about.takeIf { people.size>1 && people.any { person -> person.parentId==it } }
    if(people.size>1) Wrap {
        ParentChip("Everyone",null,open==null) { choose(null) }
        for(person in people) ParentChip("About ${person.parentName}",family.find { it.id==person.parentId },open==person.parentId) {
            choose(person.parentId)
        }
    }
    if(open==null || open==me.id) data.myBond?.let { bond ->
        Paper(color=p.sage) {
            Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Doodle("heart")
                    Text("Our bond",style=type.titleLarge,modifier=Modifier.weight(1f))
                    Tag("${bond.interactionCount} visits",p.card)
                }
                bond.dynamicNote?.takeIf { it.isNotBlank() }?.let { Text(it,style=type.bodyLarge) }
                Wrap {
                    Tag("Closeness  ${bond.closeness.roundToInt()}", p.rose,"heart")
                    Tag("Trust  ${bond.trust.roundToInt()}",p.butter,"star")
                }
            }
        }
    }
    val whose=if(people.size>1 && open==null) "us" else (people.find { it.parentId==open } ?: people.firstOrNull())?.name(me) ?: "you"
    Text("What ${kid.name} remembers about $whose",style=type.titleMedium)
    Continue("+ Add memory",!busy) { edit(null) }
    if (people.isEmpty()) Text("Tell ${kid.name} about a favorite ritual, a silly name or a promise you made.")
    for(item in data.familyMemories.filter { open==null || it.parentId==open }.sortedByDescending { it.pinned }) key(item.id) {
        Paper {
            if(item.pinned) Box(Modifier.align(Alignment.CenterHorizontally).width(88.dp).height(10.dp).background(p.butter))
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Wrap {
                    if(open==null) ParentTag("About ${item.parentName}",family.find { it.id==item.parentId })
                    Tag(item.category.words(),if(item.pinned) p.butter else p.paper)
                    Hearts(item.emotionalWeight)
                }
                Text(item.fact,style=type.bodyLarge)
                Wrap {
                    Pill(if(item.pinned) "Unpin" else "Pin",item.pinned,compact=true,enabled=!busy) { pin(item) }
                    Pill("Edit",false,enabled=!busy,ground=p.chosen) { edit(item) }
                    Pill("Delete",false,enabled=!busy,ground=p.rose) { delete(item) }
                }
                if(tapped?.id==item.id) Feedback(error)
            }
        }
    }
}

@Composable
private fun ParentTag(text:String,parent:Parent?) {
    val color=palette.tints[(parent?.color ?: AvatarColor.peach).ordinal]
    Row(Modifier.background(color,CircleShape).padding(horizontal=9.dp,vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        BadgeArt(parent?.badge ?: Badge.heart,Modifier.size(17.dp).clearAndSetSemantics {})
        Text(text,style=type.labelSmall,color=palette.legible(palette.ink,color))
    }
}

@Composable
private fun ParentChip(text:String,parent:Parent?,chosen:Boolean,choose:()->Unit) {
    val p=palette
    val color=if(chosen) p.primary else p.card
    Row(Modifier.heightIn(min=46.dp).clip(CircleShape).background(color)
        .border(if(chosen) 2.dp else p.borderWidth,if(chosen) p.primary else p.edge,CircleShape)
        .semantics { selected=chosen }.clickable(role=Role.RadioButton,onClick=choose)
        .padding(start=if(parent==null) 13.dp else 7.dp,end=if(parent==null) 13.dp else 11.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        if(parent!=null) Box(Modifier.clearAndSetSemantics {}) { Avatar(parent.color,parent.badge,28) }
        Text(text,style=type.labelMedium,color=p.legible(p.ink,color))
    }
}

@Composable
private fun Hearts(value:Int,set: ((Int)->Unit)?=null) {
    Row(Modifier.semantics { stateDescription="$value out of 5 hearts" }) {
        for(i in 1..5) {
            val target=if(set==null) Modifier.size(22.dp) else Modifier.size(45.dp)
                .clip(CircleShape).clickable(role=Role.RadioButton) { set(i) }
                .semantics { selected=value==i; contentDescription="$i hearts" }.padding(5.dp)
            BadgeArt(Badge.heart,target,if(i<=value) null else palette.paper)
        }
    }
}

@Composable
private fun Editor(item: ParentMemory?,me:Parent,busy:Boolean,error:String?,save:(MemoryFields)->Unit) {
    var fact by remember { mutableStateOf(item?.fact.orEmpty()) }
    var category by remember { mutableStateOf(Category.entries.find { it.name==item?.category } ?: Category.moment) }
    var weight by remember { mutableIntStateOf(item?.emotionalWeight ?: 3) }
    var pinned by remember { mutableStateOf(item?.pinned ?: false) }
    Text("About ${item?.name(me) ?: "you"} · the whole family can read it",style=type.labelMedium,color=palette.primary)
    Field("Memory",fact,"A little thing to remember…",!busy,multiline=true) { if(it.length<=280) fact=it }
    Text("${fact.length} / 280",style=type.labelSmall)
    Wrap {
        for(c in Category.entries) Pill(c.label(),category==c,compact=true) { category=c }
    }
    Text("How close to your heart?",style=type.titleMedium)
    Hearts(weight) { weight=it }
    Pill("Keep pinned",pinned) { pinned=!pinned }
    Feedback(error)
    Continue("Save memory",!busy && fact.isNotBlank()) { save(MemoryFields(category,fact.trim(),weight,pinned)) }
}

@Composable
internal fun GrowingUp(kid: KidSummary,traits: Personality?,data: Memories,stats:ActionStats?,family:List<Parent>,catalog:Catalog,
    busy:Boolean,tapped:Tapped?,error:String?,settle:(KidPromise,PromiseStatus)->Unit,remove:(Keepsake)->Unit) {
    val p=palette
    // With a 1.0 server there is nothing to say here, not even that it's empty.
    val current=stats!=null || data.keepsakes.isNotEmpty() || data.promises.isNotEmpty() || data.coParentHighlights.isNotEmpty()
    Paper {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Growing into myself",style=type.titleLarge)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val words=Stage.entries.flatMap { it.label().split(' ') }
                val small=shrunk(words,type.labelSmall,maxWidth/Stage.entries.size-4.dp)
                Row(Modifier.fillMaxWidth()) {
                    for(stage in Stage.entries) {
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                            Kinling(kid.portrait().copy(stage=stage,pose=Pose.wave,accessory=Accessory.none),
                                Modifier.fillMaxWidth().aspectRatio(1f).alpha(if(stage<=kid.stage) 1f else .47f),frozen)
                            Box(Modifier.fillMaxWidth().height(6.dp).background(if(stage<=kid.stage) p.primary else p.edge))
                            Text(stage.label(),style=small,textAlign=TextAlign.Center)
                        }
                    }
                }
            }
            Text(if(kid.stage==Stage.big_kid) "Big kid · ${kid.growthXp} XP" else "${kid.growthXp} of ${kid.nextStageXp ?: 1000} XP to the next chapter",style=type.labelMedium,color=p.primary)
        }
    }
    if(current) {
        Promises(kid,data.promises,family.first(),busy,tapped,error,settle)
        KeepsakeBox(kid,data.keepsakes,busy,remove)
    }
    if(traits!=null) Paper {
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("A little personality",style=type.titleLarge)
            val values=listOf(traits.warmth,traits.curiosity,traits.playfulness,traits.bravery,traits.gentleness,traits.expressiveness)
            val names=listOf("Warmth","Curiosity","Playfulness","Bravery","Gentleness","Expressiveness")
            for(i in values.indices) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(names[i],style=type.labelMedium,modifier=Modifier.widthIn(min=106.dp))
                val level=values[i].roundToInt().coerceIn(0,100)
                Box(Modifier.weight(1f).height(19.dp).clip(CircleShape).background(p.paper)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(level/100f).background(p.tints[i],CircleShape),contentAlignment=Alignment.CenterEnd) {
                        Doodle("star",Modifier.size(16.dp))
                    }
                }
                Text("$level",style=type.labelMedium,modifier=Modifier.width(29.dp),textAlign=TextAlign.End)
            }
        }
    }
    if(stats!=null || data.coParentHighlights.isNotEmpty()) Highlights(kid,data.coParentHighlights,stats,family,catalog)
    Heading("Favorites & quirks","heart")
    if(data.favorites.isEmpty()) Text("Try a snack or a new adventure to discover the first one.")
    for(f in data.favorites) Paper(color=when(f.sentiment) {
        "loves" -> p.rose
        "dislikes" -> p.lavender
        "curious" -> p.sky
        else -> p.sage
    }) {
        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Tag(f.sentiment.words(),p.card,if(f.sentiment=="loves") "heart" else "think")
            Text(f.item,style=type.titleMedium)
            f.note?.let { Text(it,style=type.bodyMedium) }
        }
    }
    Heading("Family milestones","milestone_added")
    if(data.sharedMilestones.isEmpty()) Text("Your first shared stories will grow here.")
    for(m in data.sharedMilestones) Row(horizontalArrangement=Arrangement.spacedBy(9.dp),modifier=Modifier.height(IntrinsicSize.Min)) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Doodle("star")
            Box(Modifier.width(3.dp).weight(1f).background(p.edge))
        }
        Column(Modifier.weight(1f)) {
            Text(timestamp(m.createdAt),style=type.labelSmall,color=p.primary)
            Text(m.title,style=type.titleMedium)
            Text(m.detail,style=type.bodyMedium)
            Text(m.involvedParents.joinToString(" & "),style=type.labelMedium)
        }
    }
}

@Composable
internal fun Notes(home:Family,kid:KidSummary) {
    var notes by remember { mutableStateOf<List<FridgeNote>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    // News first. It stays up there once it's read, or it would be pulled away from under a finger.
    var news by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(home.revision,reload) {
        loading=true
        try {
            notes=home.api.notes(kid.id).filter { it.targetParentId==home.me.id && it.kidId==kid.id }
            news=news+notes.orEmpty().filter { !it.isRead }.map { it.id }
            home.error=null
        } catch(e:ApiError) { home.fail(e) }
        // Skipped on cancellation, when a newer request already owns this flag.
        loading=false
    }
    Feedback(home.error)
    if(home.error!=null) BackLink("Check the fridge") { home.error=null; reload++ }
    val items=notes
    fun read(note:FridgeNote) {
        home.action {
            home.api.readNote(kid.id,note.id)
            notes=notes?.map { if(it.id==note.id) it.copy(isRead=true) else it }
            val updated=home.selected
            if(home.active && updated?.id==kid.id) {
                home.store.update(updated.copy(unreadNotesCount=notes.orEmpty().count { !it.isRead }))
                home.sound(Cue.Drop)
                home.loadDetail()
            }
        }
    }
    val (fresh,old)=items.orEmpty().partition { it.id in news }
    if(items==null && loading) Text("Checking the fridge…")
    if(fresh.isNotEmpty()) NoteCards(fresh,home.me.kidCallsMe,home.busy,::read)
    QuickNotes(home,kid)
    if(items!=null && (old.isNotEmpty() || fresh.isEmpty())) NoteCards(old,home.me.kidCallsMe,home.busy,::read)
}

@Composable
internal fun NoteCards(items:List<FridgeNote>,nickname:String,busy:Boolean,read:(FridgeNote)->Unit) {
    val p=palette
    if(items.isEmpty()) {
        Doodle("note",Modifier.size(64.dp))
        Text("Nothing on the fridge yet. Little letters for $nickname will appear here.")
    }
    for((i,n) in items.withIndex()) key(n.id) {
        val shape=RoundedCornerShape(5.dp,5.dp,29.dp,5.dp)
        Box(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=9.dp).rotate(if(i%2==0) -1.25f else 1.2f)) {
            Column(Modifier.scrap(listOf(p.butter,p.rose,p.sky,p.sage)[i%4],shape)
                .clickable(enabled=!busy && !n.isRead,role=Role.Button) { read(n) }
                .padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Doodle(n.doodleMotif,Modifier.size(48.dp))
                    Column(Modifier.weight(1f)) {
                        Text("For $nickname",style=type.titleLarge)
                        Text("With ${n.fromParentName} · ${timestamp(n.createdAt)}",style=type.labelSmall)
                    }
                }
                Text(n.message,style=type.titleMedium)
                Tag(if(n.isRead) "Read" else "New · tap to mark read",p.card,if(n.isRead) null else "heart")
            }
            Box(Modifier.align(Alignment.TopCenter).offset(y=(-13).dp).size(33.dp)
                .background(p.card,CircleShape).border(p.borderWidth,p.edge,CircleShape),contentAlignment=Alignment.Center) {
                Doodle(if(i%2==0) "star" else "heart",Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun Diary(home: Family,kid: KidSummary) {
    var entries by remember { mutableStateOf(listOf<JournalEntry>()) }
    var more by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var turning by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    // Live changes only refresh the newest page. Its hasMore says nothing about how far back we've read.
    LaunchedEffect(home.revision) {
        loading=true
        try {
            val result=home.api.journal(kid.id)
            if(entries.isEmpty()) more=result.hasMore
            entries=(result.entries+entries).distinctBy { it.id }
            home.error=null
        } catch(e: ApiError) { home.fail(e) }
        loading=false
    }
    fun older() {
        val last=entries.lastOrNull()?.id
        if(turning || last==null) return
        turning=true
        home.error=null
        scope.launch {
            try {
                val result=home.api.journal(kid.id,beforeId=last)
                entries=(entries+result.entries).distinctBy { it.id }
                more=result.hasMore
            } catch(e: ApiError) { home.fail(e) }
            finally { turning=false }
        }
    }
    if(entries.isEmpty()) Text(if(loading) "Turning the pages…" else "Your first visit will start this diary.")
    for(e in entries) key(e.id) {
        Paper {
            Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(timestamp(e.createdAt),style=type.labelSmall,color=palette.primary)
                val action=home.catalog.option(e.optionId)?.label ?: e.actionType.words()
                Text("${e.parentName ?: "Family"} · $action",style=type.titleMedium)
                e.parentMessage?.let { Text(it,style=type.bodyMedium) }
                Tag("${kid.name} · ${e.emote.words()}",palette.sky,e.emote)
                Text(e.kidReply,style=type.bodyLarge)
                Effects(e.toolEffects)
            }
        }
    }
    if(more) Continue(if(turning) "Turning the page…" else "Older visits",!turning) { older() }
}
