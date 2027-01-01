package dev.dyna.kinling.ui.scrapbook

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.*
import dev.dyna.kinling.ui.connect.Avatar
import dev.dyna.kinling.ui.nursery.OnlineBadge
import dev.dyna.kinling.ui.theme.*

/** What one parent wants another to know without having to find the words. */
internal enum class Closeness(val label:String,val icon:String,val words:String) {
    MISSING("Missing you","heart","I miss you!"),
    THINKING("Thinking of you","cloud","Thinking of you."),
    STUDYING("Studying","book","I’m studying right now."),
    GAMING("Gaming","gamepad","I’m gaming for a bit."),
    NAPPING("Napping","moon","I’m taking a nap."),
    FREE("Free to hang","sun","I’m free to hang out!"),
    CHECK("Check on the little one!","egg","Could you check on the little one when you can?"),
}

/** One tap, and the kid writes it on the fridge for whoever else looks after it. Nobody else, no fridge notes. */
@Composable
internal fun QuickNotes(home:Family,kid:KidSummary) {
    val others=home.family.drop(1)
    if(others.isEmpty()) return
    val p=palette
    var chosen by remember { mutableStateOf<String?>(null) }
    val target=others.find { it.id==chosen } ?: others.first()
    val egg=kid.stage==Stage.egg
    Paper(color=p.card) {
        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Avatar(target.color,target.badge,40)
                Column(Modifier.weight(1f)) {
                    Text("A quick note for ${target.displayName}",style=type.titleMedium,modifier=Modifier.semantics { heading() })
                    if(home.connection==Connection.Live && target.id in home.online) OnlineBadge()
                }
            }
            Text(if(egg) "${kid.name} can write them as soon as it hatches." else "Tap one, and ${kid.name} puts it on the fridge.",
                style=type.labelMedium,color=p.legible(p.quiet,p.card))
            if(others.size>1) Wrap {
                for(other in others) Pill(other.displayName,other.id==target.id,compact=true) { chosen=other.id }
            }
            if(!egg) Wrap {
                for((i,note) in Closeness.entries.withIndex()) {
                    val ground=p.tints[(i+5)%6]
                    val shape=RoundedCornerShape(23.dp)
                    Row(Modifier.defaultMinSize(minHeight=46.dp).clip(shape).background(ground).border(p.borderWidth,p.edge,shape)
                        .clickable(enabled=!home.busy,role=Role.Button,onClickLabel="Send") { home.leaveNote(target,note.words) }
                        .padding(start=9.dp,end=13.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        Doodle(note.icon,Modifier.size(25.dp))
                        Text(note.label,style=type.labelMedium,color=p.legible(p.ink,ground))
                    }
                }
            }
        }
    }
}
