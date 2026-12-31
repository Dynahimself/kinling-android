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
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.nursery.KidPicker
import dev.dyna.kinling.ui.theme.*
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal enum class Chapter(val title:String) {
    Memories("My memories"),Growth("Growing up"),Notes("Fridge notes"),Diary("Journal")
}

@Composable
internal fun Scrapbook(home: Family,kid: KidSummary,wide: Boolean) {
    var page by remember { mutableStateOf(Chapter.Memories) }
    var book by remember { mutableStateOf<Memories?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var memory by remember { mutableStateOf<ParentMemory?>(null) }
    var deleting by remember { mutableStateOf<ParentMemory?>(null) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(home.revision,version) {
        loading=true
        try {
            book=home.api.memories(kid.id)
            if (!editing && deleting == null) home.error=null
        } catch(e: ApiError) {
            home.fail(e)
        } finally { loading=false }
    }
    fun edit(item: ParentMemory?) {
        home.error=null
        memory=item
        editing=true
    }
    fun close() {
        if(home.busy) return
        editing=false
        deleting=null
        home.error=null
    }
    fun change(item: ParentMemory?, fields: MemoryFields?) = home.action {
        val updated=when {
            fields==null && item!=null -> {
                home.api.deleteMemory(kid.id,item.id)
                null
            }
            fields==null -> return@action
            item==null -> home.api.addMemory(kid.id,fields)
            else -> home.api.updateMemory(kid.id,item.id,fields)
        }
        book=book?.copy(myMemories=listOfNotNull(updated)+book?.myMemories.orEmpty().filterNot { it.id==item?.id })
        editing=false
        deleting=null
        home.sound(Cue.Chime)
        version++
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        val modal=editing || deleting!=null
        Column(Modifier.widthIn(max=695.dp).fillMaxSize()
            .then(if(modal) Modifier.clearAndSetSemantics {} else Modifier).padding(horizontal=14.dp)) {
            ScrapHeader(home,kid,page) {
                page=it
                home.error=null
                home.sound(Cue.Drop)
            }
            key(page) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=9.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(!modal && page!=Chapter.Notes) {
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
                            } else if(page==Chapter.Memories) MemoriesPage(kid,data,home.busy,::edit,
                                { change(it,MemoryFields(pinned=!it.pinned)) },{
                                    home.error=null
                                    deleting=it
                                })
                            else GrowingUp(kid,home.detail?.personality,data)
                        }
                    }
                }
            }
        }
        if (editing) Sheet(if(memory==null) "Add memory" else "Edit memory","heart",wide,::close) {
            Editor(memory,home.busy,home.error) { change(memory,it) }
        }
        deleting?.let { target ->
            Sheet("Forget this memory?","heart",wide,::close,true) {
                Text(target.fact,style=type.bodyLarge)
                Text("This removes it from the memories ${kid.name} keeps about you.",style=type.bodyMedium)
                Feedback(home.error)
                Continue("Delete memory",!home.busy) { change(target,null) }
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
            Text(if(page==Chapter.Memories) "Just between you and ${kid.name}" else home.session.householdName,style=type.labelMedium,color=palette.primary)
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

@Composable
internal fun MemoriesPage(kid: KidSummary,data: Memories,busy:Boolean,edit:(ParentMemory?)->Unit,
    pin:(ParentMemory)->Unit,delete:(ParentMemory)->Unit) {
    val p=palette
    data.myBond?.let { bond ->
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
    Text("What ${kid.name} remembers about YOU",style=type.titleMedium)
    Continue("+ Add memory",!busy) { edit(null) }
    if (data.myMemories.isEmpty()) Text("Tell ${kid.name} about a favorite ritual, a silly name or a promise you made.")
    for(item in data.myMemories.sortedByDescending { it.pinned }) key(item.id) {
        Paper {
            if(item.pinned) Box(Modifier.align(Alignment.CenterHorizontally).width(88.dp).height(10.dp).background(p.butter))
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Wrap {
                    Tag(item.category.words(),if(item.pinned) p.butter else p.sky,if(item.pinned) "star" else null)
                    Hearts(item.emotionalWeight)
                }
                Text(item.fact,style=type.bodyLarge)
                Wrap {
                    Pill(if(item.pinned) "Unpin" else "Pin",item.pinned,compact=true,enabled=!busy) { pin(item) }
                    Pill("Edit",false,enabled=!busy,ground=p.sage) { edit(item) }
                    Pill("Delete",false,enabled=!busy,ground=p.rose) { delete(item) }
                }
            }
        }
    }
}

@Composable
private fun Hearts(value:Int,set: ((Int)->Unit)?=null) {
    Row(Modifier.semantics { stateDescription="$value out of 5 hearts" }) {
        for(i in 1..5) {
            val target=if(set==null) Modifier.size(24.dp) else Modifier.size(45.dp)
                .clip(CircleShape).clickable(role=Role.RadioButton) { set(i) }
                .semantics { selected=value==i; contentDescription="$i hearts" }.padding(5.dp)
            BadgeArt(Badge.heart,target,if(i<=value) null else palette.paper)
        }
    }
}

@Composable
private fun Editor(item: ParentMemory?,busy:Boolean,error:String?,save:(MemoryFields)->Unit) {
    var fact by remember { mutableStateOf(item?.fact.orEmpty()) }
    var category by remember { mutableStateOf(Category.entries.find { it.name==item?.category } ?: Category.moment) }
    var weight by remember { mutableIntStateOf(item?.emotionalWeight ?: 3) }
    var pinned by remember { mutableStateOf(item?.pinned ?: false) }
    Text("For your eyes only",style=type.labelMedium,color=palette.primary)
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
internal fun GrowingUp(kid: KidSummary,traits: Personality?,data: Memories) {
    val p=palette
    Paper {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Growing into myself",style=type.titleLarge)
            Row(Modifier.fillMaxWidth()) {
                for(stage in Stage.entries) {
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                        Kinling(kid.portrait().copy(stage=stage,pose=Pose.wave,accessory=Accessory.none),
                            Modifier.fillMaxWidth().aspectRatio(1f).alpha(if(stage<=kid.stage) 1f else .47f),frozen)
                        Box(Modifier.fillMaxWidth().height(6.dp).background(if(stage<=kid.stage) p.primary else p.edge))
                        Text(stage.label(),style=type.labelSmall,textAlign=TextAlign.Center)
                    }
                }
            }
            Text(if(kid.stage==Stage.big_kid) "Big kid · ${kid.growthXp} XP" else "${kid.growthXp} of ${kid.nextStageXp ?: 1000} XP to the next chapter",style=type.labelMedium,color=p.primary)
        }
    }
    if(traits!=null) Paper {
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("A little personality",style=type.titleLarge)
            val values=listOf(traits.warmth,traits.curiosity,traits.playfulness,traits.bravery,traits.gentleness,traits.expressiveness)
            val names=listOf("Warmth","Curiosity","Playfulness","Bravery","Gentleness","Expressiveness")
            for(i in values.indices) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(names[i],style=type.labelMedium,modifier=Modifier.weight(1f))
                val level=values[i].roundToInt().coerceIn(0,100)
                Box(Modifier.weight(1.3f).height(19.dp).clip(CircleShape).background(p.paper)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(level/100f).background(p.tints[i],CircleShape),contentAlignment=Alignment.CenterEnd) {
                        Doodle("star",Modifier.size(16.dp))
                    }
                }
                Text("$level",style=type.labelMedium,modifier=Modifier.width(29.dp),textAlign=TextAlign.End)
            }
        }
    }
    Text("Favorites & quirks",style=type.titleLarge)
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
    Text("Family milestones",style=type.titleLarge)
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
    LaunchedEffect(home.revision,reload) {
        loading=true
        try {
            notes=home.api.notes(kid.id).filter { it.targetParentId==home.me.id && it.kidId==kid.id }
            home.error=null
        } catch(e:ApiError) { home.fail(e) }
        // Skipped on cancellation, when a newer request already owns this flag.
        loading=false
    }
    Feedback(home.error)
    if(home.error!=null) BackLink("Check the fridge") { home.error=null; reload++ }
    val items=notes
    if(items==null) {
        if(loading) Text("Checking the fridge…")
    } else NoteCards(items,home.me.kidCallsMe,home.busy) { note ->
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
            Column(Modifier.fillMaxWidth().offset(y=5.dp).background(p.edge.copy(.52f),shape).offset(y=(-5).dp)
                .clip(shape).background(listOf(p.butter,p.rose,p.sky,p.sage)[i%4])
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
                Effects(e.toolEffects.filterNot { it.type.startsWith("parent_memory") || it.type=="bond_updated" })
            }
        }
    }
    if(more) Continue(if(turning) "Turning the page…" else "Older visits",!turning) { older() }
}
