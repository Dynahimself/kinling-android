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
import androidx.compose.ui.unit.*
import dev.dyna.kinling.data.Catalog
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.connect.Avatar
import dev.dyna.kinling.ui.theme.*

/** The last tap on a promise or memory: which card it was, and how to take it back. */
internal data class Tapped(val id:String,val undo:KidPromise?=null,val status:PromiseStatus?=null)

@Composable
internal fun Heading(title:String,icon:String,count:String?=null) {
    Row(Modifier.fillMaxWidth().padding(top=7.dp).semantics(mergeDescendants=true) { heading() },
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Doodle(icon,Modifier.size(32.dp))
        Text(title,style=type.titleLarge,modifier=Modifier.weight(1f))
        if(count!=null) Tag(count,palette.butter)
    }
}

/** Paper scraps of different heights, side by side when there's room. */
@Composable
private fun <T> Shelves(items:List<T>,minimum:Dp,most:Int,id:(T)->String,card:@Composable (Int,T)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val room=(maxWidth/minimum).toInt().coerceIn(1,most).coerceAtMost(items.size)
        // One column fewer if that leaves a fuller last row.
        val columns=listOf(room,room-1).filter { it==room || it>1 }.minBy { (it-items.size%it)%it }
        Row(Modifier.padding(bottom=3.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            for(column in 0 until columns) Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                for((i,item) in items.withIndex()) if(i%columns==column) key(id(item)) { card(i,item) }
            }
        }
    }
}

/** The server keeps up to 200 of each. Nobody wants to scroll past all of them to reach the milestones. */
@Composable
private fun More(total:Int,most:Int,noun:String,all:Boolean,toggle:()->Unit) {
    if(total>most) Pill(if(all) "Show fewer $noun" else "Show all $total $noun",false,compact=true,onClick=toggle)
}

private fun KidPromise.icon()=if(kind in listOf("promise","plan","wish","question")) kind else "promise"
private fun KidPromise.done()=when(kind) {
    "question" -> "Answered"
    "wish" -> "Came true"
    else -> "Kept"
}
private fun KidPromise.people(me:Parent)=withParentName?.let { name ->
    (if(kind=="question") "For " else "With ")+if(name==me.displayName) "you" else name
}

@Composable
internal fun Promises(kid:KidSummary,promises:List<KidPromise>,me:Parent,busy:Boolean,tapped:Tapped?,error:String?,
    settle:(KidPromise,PromiseStatus)->Unit) {
    val p=palette
    val open=promises.filter { it.status==PromiseStatus.open.name }
    val kept=promises.filter { it.status==PromiseStatus.kept.name }
    Heading("Promises & plans","promise",if(open.isEmpty()) null else "${open.size} open")
    tapped?.undo?.takeIf { before -> promises.any { it.id==before.id } }?.let { before ->
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(p.sage).padding(start=15.dp)
            .semantics { liveRegion=LiveRegionMode.Polite },verticalAlignment=Alignment.CenterVertically) {
            Text(if(tapped.status==PromiseStatus.passed) "Let go of “${before.title}”" else "${before.done()}: “${before.title}”",
                style=type.labelMedium,modifier=Modifier.weight(1f).padding(vertical=9.dp))
            Text("Undo",style=type.labelLarge,color=p.legible(p.primary,p.sage),
                modifier=Modifier.clip(CircleShape).clickable(enabled=!busy,role=Role.Button) { settle(before,PromiseStatus.open) }
                    .padding(horizontal=17.dp,vertical=13.dp))
        }
        if(tapped.id==before.id) Feedback(error)
    }
    if(open.isEmpty()) Text(if(kept.isEmpty()) "Make a plan or a promise in the nursery and ${kid.name} will keep it safe here."
        else "Nothing waiting. ${kid.name} remembers every one you kept.")
    var all by remember { mutableStateOf(false) }
    val shown=if(all) open else open.take(4)
    // Kept ones take the empty spot next to an odd last card in a wide window.
    val tucked=kept.isNotEmpty() && shown.size%2==1
    if(shown.isNotEmpty()) Shelves(shown+if(tucked) listOf(null) else emptyList(),290.dp,2,{ it?.id ?: "kept" }) { _,item ->
        if(item==null) Kept(kept,me) else {
            val tint=when(item.kind) {
                "plan" -> p.sky
                "wish" -> p.lavender
                "question" -> p.butter
                else -> p.rose
            }
            Paper {
                Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Row(horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                        Box(Modifier.size(54.dp).background(tint,CircleShape),contentAlignment=Alignment.Center) {
                            Doodle(item.icon(),Modifier.size(40.dp))
                        }
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Wrap {
                                Tag(item.kind.words(),tint)
                                item.people(me)?.let { Text(it,style=type.labelSmall,color=p.primary,modifier=Modifier.padding(vertical=4.dp)) }
                            }
                            Text(item.title,style=type.titleMedium)
                            if(item.detail.isNotBlank()) Text(item.detail,style=type.bodyMedium)
                            if(item.note.isNotBlank()) Text("“${item.note}”",style=type.bodyMedium,color=p.quiet)
                        }
                    }
                    Wrap {
                        Pill(when(item.kind) {
                            "question" -> "Mark answered"
                            "wish" -> "It came true"
                            else -> "Mark kept"
                        },false,enabled=!busy,ground=p.sage) { settle(item,PromiseStatus.kept) }
                        Pill("Dismiss",false,enabled=!busy) { settle(item,PromiseStatus.passed) }
                    }
                    if(tapped?.id==item.id) Feedback(error)
                }
            }
        }
    }
    More(open.size,4,"promises",all) { all=!all }
    if(kept.isNotEmpty() && !tucked) Kept(kept,me)
}

@Composable
private fun Kept(kept:List<KidPromise>,me:Parent) {
    Paper(color=palette.sage) {
        Column(Modifier.padding(horizontal=13.dp,vertical=11.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            for(item in kept.take(3)) key(item.id) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Doodle("kept",Modifier.size(36.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title,style=type.labelLarge)
                        Text(listOfNotNull(item.done(),item.people(me),day(item.updatedAt)).joinToString(" · "),style=type.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun KeepsakeBox(kid:KidSummary,keepsakes:List<Keepsake>,busy:Boolean,remove:(Keepsake)->Unit) {
    val p=palette
    Heading("Keepsake box","keepsake",if(keepsakes.isEmpty()) null else if(keepsakes.size==1) "1 treasure" else "${keepsakes.size} treasures")
    if(keepsakes.isEmpty()) Text("Paint, build or hunt for pebbles together. What ${kid.name} wants to keep lands in here.")
    var all by remember { mutableStateOf(false) }
    if(keepsakes.isNotEmpty()) Shelves(if(all) keepsakes else keepsakes.take(6),135.dp,4,Keepsake::id) { i,item ->
        val shape=RoundedCornerShape(9.dp)
        Box(Modifier.padding(top=9.dp).rotate(if(i%2==0) -.9f else 1f)) {
            Column(Modifier.scrap(p.card,shape).border(p.borderWidth,p.edge,shape).padding(start=9.dp,top=9.dp,end=9.dp)) {
                Box(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(5.dp)).background(when(item.kind) {
                    "drawing" -> p.butter
                    "craft" -> p.lavender
                    "treasure" -> p.peach
                    "story" -> p.sage
                    "song" -> p.sky
                    else -> p.rose
                }),contentAlignment=Alignment.Center) { Doodle(item.kind,Modifier.size(70.dp)) }
                Column(Modifier.fillMaxWidth().padding(start=3.dp,end=3.dp,top=8.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(item.kind.words(),style=type.labelSmall,color=p.primary)
                    Text(item.title,style=type.titleMedium)
                    if(item.detail.isNotBlank()) Text(item.detail,style=type.bodyMedium)
                    Text(listOfNotNull(item.madeWith.takeIf { it.isNotEmpty() }?.let { "With ${it.joinToString(" & ")}" },
                        day(item.createdAt)).joinToString(" · "),style=type.labelSmall,color=p.quiet)
                    Text("Remove",style=type.labelMedium,color=p.quiet,modifier=Modifier.align(Alignment.End).offset(x=6.dp)
                        .clip(CircleShape).clickable(enabled=!busy,role=Role.Button) { remove(item) }
                        .semantics { contentDescription="Remove ${item.title}" }.padding(horizontal=9.dp,vertical=13.dp))
                }
            }
            Box(Modifier.align(Alignment.TopCenter).offset(y=(-8).dp).rotate(if(i%2==0) -4f else 3f)
                .size(58.dp,17.dp).background(p.tints[(i*5+3)%6].copy(.86f)))
        }
    }
    More(keepsakes.size,6,"keepsakes",all) { all=!all }
}

@Composable
internal fun Highlights(kid:KidSummary,highlights:List<CoParentHighlight>,stats:ActionStats?,family:List<Parent>,catalog:Catalog) {
    Heading("Play & highlights","play",stats?.totalInteractions?.takeIf { it>0 }?.let { if(it==1) "1 visit" else "$it visits" })
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if(stats!=null && highlights.isNotEmpty() && maxWidth>=560.dp) Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Visits(kid,highlights,family,Modifier.weight(1f))
            Records(stats,catalog,Modifier.weight(1.2f))
        } else Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(highlights.isNotEmpty()) Visits(kid,highlights,family)
            if(stats!=null) Records(stats,catalog)
        }
    }
}

@Composable
private fun Visits(kid:KidSummary,highlights:List<CoParentHighlight>,family:List<Parent>,modifier:Modifier=Modifier) {
    val p=palette
    Paper(modifier) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            for(other in highlights) key(other.parentId) {
                Row(horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                    val face=family.find { it.id==other.parentId }
                    Avatar(face?.color ?: AvatarColor.peach,face?.badge ?: Badge.heart,46)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text("${other.displayName} & ${kid.name}",style=type.titleMedium)
                        if(other.recentActions.isEmpty()) Text("Hasn’t stopped by yet.",style=type.bodyMedium)
                        for(line in other.recentActions) Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                            BadgeArt(Badge.heart,Modifier.padding(top=3.dp).size(14.dp).clearAndSetSemantics {})
                            Text(line,style=type.bodyMedium)
                        }
                        ago(other.lastInteractionAt).takeIf { it.isNotEmpty() }?.let {
                            Text("Last visit $it",style=type.labelSmall,color=p.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Records(stats:ActionStats,catalog:Catalog,modifier:Modifier=Modifier) {
    val p=palette
    val records=stats.bestMinigames.entries.sortedBy { (name,_) -> Game.entries.indexOfFirst { it.name==name } }
    val rituals=stats.topOptions.sortedByDescending { it.count }.take(5)
    Paper(modifier,p.butter) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Text("Best scores",style=type.titleMedium)
            if(records.isEmpty()) Text("Play a little game together to set the first record.",style=type.bodyMedium)
            for(row in records.chunked(4)) Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                for((game,score) in row) Column(Modifier.weight(1f).fillMaxHeight()
                    .background(p.card,RoundedCornerShape(16.dp)).padding(horizontal=3.dp,vertical=9.dp)
                    .semantics(mergeDescendants=true) {},horizontalAlignment=Alignment.CenterHorizontally) {
                    Doodle(when(game) {
                        "peek_a_boo" -> "hands"
                        "block_tower" -> "blocks"
                        "music_jam" -> "song"
                        else -> "star"
                    },Modifier.size(38.dp))
                    Text("$score",style=type.headlineMedium)
                    // "Peek-a-Boo" may break after a hyphen, not inside the Boo.
                    Text((catalog.option(game)?.label ?: game.words()).replace("-","-\u200b"),style=type.labelSmall,textAlign=TextAlign.Center)
                }
            }
            if(rituals.isNotEmpty()) {
                Text("Favorite rituals",style=type.titleMedium,modifier=Modifier.padding(top=4.dp))
                Wrap {
                    for(item in rituals) Tag("${item.label} ×${item.count}",p.card,catalog.option(item.optionId)?.motif ?: "heart")
                }
            }
        }
    }
}

/** A piece of paper with a soft edge under it. */
@Composable
internal fun Modifier.scrap(color:Color,shape:RoundedCornerShape)=fillMaxWidth().offset(y=5.dp)
    .background(palette.edge.copy(.52f),shape).offset(y=(-5).dp).clip(shape).background(color)
