package dev.dyna.kinling.widget

import android.content.Context
import android.graphics.*
import android.text.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.R
import dev.dyna.kinling.art.*
import dev.dyna.kinling.data.ParentVibe
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.doodle
import dev.dyna.kinling.ui.label
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P
import kotlin.math.max
import kotlin.math.min

/** Draw at the launcher's aspect ratio, using the same 160-unit stage in Settings. */
object WidgetRenderer {
    /** How solid the name on a window is. Words on it have to be read whatever goes on behind them. */
    internal const val THROUGH=226

    fun render(context: Context, kid: WidgetSnapshot?, theme: Theme, width: Int, height: Int,
        light: Daylight = Daylight.at(), weather: SpaceWeather = SpaceWeather.BREEZY,
        decor: RoomDecor = RoomDecor.classic(kid?.room ?: Room.nursery),
        style: WidgetStyle = WidgetStyle.LIVING_ROOM, vibe: ParentVibe = ParentVibe.NONE): Bitmap {
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val scale=minOf(width/155f,height/160f)
        canvas.scale(scale,scale)
        WidgetPainter(context,canvas,width/scale,height/scale,kid,theme.palette(),light,weather,decor,vibe).run {
            when(style) {
                WidgetStyle.LIVING_ROOM -> livingRoom()
                WidgetStyle.STATUS_CARD -> statusCard()
                WidgetStyle.POCKET_WINDOW -> pocketWindow()
            }
        }
        return bitmap
    }
}

/** A colour that can be told from its ground without reading it: three to one, and still itself if it can be. */
internal fun Palette.shows(color:Color,ground:Color):Color {
    for(step in 0..9) lerp(color,ink,step/10f).let { if(contrast(it,ground)>=3f) return it }
    return ink
}

/** One picture of one kid, [w] by [h] units large. The shorter side is always about 160 of them. */
private class WidgetPainter(context:Context,private val canvas:Canvas,private val w:Float,private val h:Float,private val kid:WidgetSnapshot?,
    private val p:Palette,light:Daylight,private val weather:SpaceWeather,private val decor:RoomDecor,badge:ParentVibe) {
    /** Nobody wears a badge in front of an empty nest. */
    private val vibe=if(kid==null) ParentVibe.NONE else badge
    private val brush=Sketch(p).apply { c=canvas }
    private val art=RoomArt(kid?.room ?: Room.nursery,light,p,weather,decor)
    private val image=KinlingArt(kid?.portrait() ?: Portrait(Species.bunny,stage=Stage.egg),p)
    private val taken=decor.toy!=RoomToy.CLASSIC
    private val unread=kid!=null && kid.unreadNotesCount>0
    private val thought=kid?.thoughtBubble?.ifBlank { "Come sit with me?" } ?: "Open the nursery"
    private val name=kid?.name ?: "Kinling"
    private val edge=p.edge.toArgb()
    private val paper=p.card.toArgb()
    /** By day the pictures wear a dark outline, at night the page's edge. */
    private val outline=if(p.isDark) edge else brush.rim
    private val cast=if(p.isDark) fade(p.deep.toArgb(),170) else fade(brush.rim,125)
    private val round=context.resources.getFont(R.font.nunito_800)
    private val title=if(p.roomStyle==RoomStyle.Candy) round else context.resources.getFont(R.font.fraunces)
    private val text=TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface=round }

    private fun clip(x:Float,y:Float,b:Float,h:Float,r:Float) = canvas.clipPath(Path().apply { addRoundRect(x,y,x+b,y+h,r,r,Path.Direction.CW) })

    private fun line(value:String,x:Float,y:Float,limit:Float,size:Float,color:Color=p.ink,least:Float=size,face:Typeface=round) {
        text.typeface=face
        text.color=color.toArgb()
        text.textSize=size
        // A little smaller before anything is cut off.
        val long=text.measureText(value)
        if(long>limit) text.textSize=(size*limit/long).coerceAtLeast(least)
        canvas.drawText(TextUtils.ellipsize(value,text,limit.coerceAtLeast(1f),TextUtils.TruncateAt.END).toString(),x,y,text)
        text.typeface=round
    }

    /** The thought in the middle of its box. A long one gets smaller letters before it loses its end. */
    private fun saying(x:Float,y:Float,b:Float,h:Float,size:Float) {
        text.color=p.ink.toArgb()
        val room=h-6f
        var layout:StaticLayout
        var letters=size
        while(true) {
            text.textSize=letters
            val tall=text.fontMetrics.run { descent-ascent }
            // The last line brings no space below it.
            val lines=1+((room-tall)/(tall*SPACED)).toInt().coerceAtLeast(0)
            layout=StaticLayout.Builder.obtain(thought,0,thought.length,text,b.toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setLineSpacing(0f,SPACED)
                // Lines of about the same length, rather than one word left over.
                .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
            if(layout.getEllipsisCount(layout.lineCount-1)==0 && layout.height<=room || letters<size*.76f) break
            letters*=.94f
        }
        brush.at(x,y+(h-layout.height)*.5f) { layout.draw(canvas) }
    }

    /** One outline for the card and its tail, so a border runs around both without a seam. */
    private fun bubble(x:Float,y:Float,w:Float,h:Float,tail:String,tailX:Float,tailY:Float,r:Float=14f) {
        val path=Path().apply {
            addRoundRect(x,y,x+w,y+h,r,r,Path.Direction.CW)
            op(Path().apply { addPath(outline(tail),tailX,tailY) },Path.Op.UNION)
        }
        brush.at(0f,2f) { brush.shape(path,cast) }
        brush.shape(path,paper,edge,1.4f)
    }

    private fun mail(x:Float,y:Float,r:Float) {
        brush.oval(x,y,r,r,paper,outline,1f)
        brush.heart(x,y+1f,.79f*r/13f,P.coral,-6f)
    }

    /** A doodle [size] units across. */
    private fun doodle(tag:String,x:Float,y:Float,size:Float) = brush.at(x,y,size/52f,angle=-6f) { brush.doodle(tag) }

    // -- Living Room --------------------------------------------------------------------------

    fun livingRoom() {
        val wide=w>=h*1.5f
        clip(0f,0f,w,h,p.cornerRadius.value*.88f)
        // A high picture shows all of the floor there is, or the kid would stand in front of the wall instead of on it.
        if(wide) art.drawOnce(canvas,w,h) else art.drawOnce(canvas,w,h,scale=max(h/FLOOR,w/940f),ceiling=0f)
        // Words stand on the page's own colours.
        val label=p.butter.toArgb()
        val divider=if(wide) minOf(w*.49f,h*1.15f) else w
        // One row of icons high: whatever is written there has to be larger to be as large.
        val big=if(w>=h*2.4f) 1.25f else 1f
        // The bubble is as high as a few lines need. What a high picture has left belongs to the room.
        val by=if(wide) h*.24f else max(h*.66f,h-74f)
        val artHeight=if(wide) h-6 else min(w,h*.64f)
        // Both feet on the rug, just above the bubble.
        val air=if(wide) 0f else by-5f-artHeight*.9f-(by-h*.66f)*.28f
        canvas.save()
        canvas.translate(0f,air)
        image.signature(canvas,divider,artHeight,air)
        canvas.restore()
        val bx=if(wide) divider-3 else 7f
        val bw=w-bx-7f
        // Whatever stands in the corner gets a strip of floor under the bubble, or a place next to the kid.
        val bh=h-by-8f-if(wide && taken) 33f else 0f
        if(taken) {
            if(wide) art.drawCorner(canvas,w-36f,h-7f,.38f)
            else art.drawCorner(canvas,w-29f,by-4f,min(.42f,artHeight/300f))
        }
        with(brush) {
            val titleX=if(wide) bx else 6f
            text.textSize=13f*big
            val titleWidth=(text.measureText(name)+20f*big).coerceAtMost(w-titleX-42f)
            box(titleX,6f,titleWidth,23f*big,12f*big,label,outline,1.1f)
            line(name,titleX+9f*big,6f+16f*big,titleWidth-17*big,13f*big)
            if(unread) mail(w-20,18f,13f)
            if(wide) bubble(bx,by,bw,bh,"M0,-10 L-13,-3 Q-17,-1 -12,1 L0,7Z",bx+2,by+bh*.43f)
            else bubble(bx,by,bw,bh,"M-9,0 L1,-11 L9,0Z",w*.48f,by+2)
            val needs=kid?.needs
            if(needs!=null) {
                val levels=needs.four()
                val x=if(wide) bx+bw*.5f else if(taken) 18f else w-18f
                val y=if(wide) by+bh-14f*big else by-15f
                if(!wide) box(x-8,y-49,16f,58f,8f,paper,edge,1f)
                for(i in levels.indices) {
                    val dx=if(wide) x+(i-1.5f)*18*big else x
                    val dy=if(wide) y else y-(3-i)*14
                    oval(dx,dy,5.4f*big,5.4f*big,paper,rim,.85f)
                    val radius=4.5f*big*(levels[i]/100).coerceIn(0.0,1.0).toFloat()
                    oval(dx,dy,radius,radius,NEEDS[i])
                }
            }
            val foot=if(wide && needs!=null) 19f*big else 0f
            saying(bx+7,by,bw-14f,bh-foot,if(wide) 13.4f*big else if(h>=w*1.3f) 14f else 12f)
        }
    }

    // -- A room in a frame --------------------------------------------------------------------

    /**
     * The room with its kid in the middle, as seen through an opening of [b] by [h] units. It shows the whole floor if it
     * can, and its corner is never cut off. Whatever hangs from the ceiling hangs from the top of the opening.
     */
    private fun room(b:Float,h:Float) {
        // So far apart are both ends of what's worth seeing, and so far down is the floor painted.
        val zoom=maxOf(min(h/450f,b/430f),h/FLOOR,b/940f)
        // A low frame leaves out some of the ceiling rather than the floor.
        val ceiling=if(450*zoom>h) (h-450*zoom)*.72f else 0f
        art.drawOnce(canvas,b,h,scale=zoom,ceiling=ceiling)
        // Both feet on the rug, and no taller than the frame.
        val tall=min(405f*zoom,h*.98f)
        val top=ceiling+384f*zoom-tall*.9f
        canvas.save()
        canvas.translate(0f,top)
        image.signature(canvas,b,tall,max(0f,top))
        canvas.restore()
        if(taken) art.drawCorner(canvas,b/2+zoom*(CORNER_X-300f).coerceAtMost((b/2/zoom-64f).coerceAtLeast(112f)),min(h-3f,ceiling+CORNER_Y*zoom),zoom)
    }

    // -- Status Card --------------------------------------------------------------------------

    fun statusCard() {
        val r=p.cornerRadius.value*.88f
        val wide=w>=h*1.5f
        val tall=h>=w*1.3f
        clip(0f,0f,w,h,r)
        brush.box(0f,0f,w,h,0f,p.paper.toArgb())
        brush.box(.7f,.7f,w-1.4f,h-1.4f,r-.7f,0,edge,1.4f)
        val needs=kid?.needs
        if(w>=h*2.4f) {
            // One row of icons high. There the letters have to be larger, and the needs get a column of their own.
            val pw=min(w*.36f,(h-16f)*1.12f)
            val column=if(needs==null) 0f else min(w*.27f,132f)
            val x=8f+pw+12f
            val b=w-x-12f-if(needs==null) 0f else column+12f
            portrait(8f,8f,pw,h-16f)
            badge(14f,h-24f,pw-8f,1.14f)
            head(x,b,28f,46f,21f,13.5f)
            bubble(x,57f,b,h-67f,"M0,-7 L-9,-1 Q-11,0 -8,1.4 L0,6Z",x+2,h*.62f,12f)
            saying(x+7,57f,b-14f,h-67f,15f)
            if(needs!=null) bars(needs,w-12f-column,12f,column,h-24f,1,true,13.5f)
        } else if(wide) {
            val pw=min(w*.42f,(h-18f)*1.06f)
            val x=9f+pw+10f
            val b=w-x-10f
            portrait(9f,9f,pw,h-18f)
            badge(14f,h-22f,pw-6f)
            head(x,b,26f,41f,18f,11.5f)
            val foot=if(needs==null) 0f else 43f
            val high=h-9f-foot-49f-if(needs==null) 0f else 6f
            bubble(x,49f,b,high,"M0,-7 L-9,-1 Q-11,0 -8,1.4 L0,6Z",x+2,49f+high*.5f,11f)
            saying(x+6,49f,b-12f,high,12.6f)
            if(needs!=null) bars(needs,x,h-9f-foot,b,foot,2,false)
        } else if(tall) {
            val foot=if(needs==null) 0f else 62f
            val note=52f
            val ph=h-46f-11f-note-foot-if(needs==null) 9f else 16f
            head(12f,w-24f,26f,40f,19f,11.5f)
            portrait(9f,46f,w-18f,ph)
            badge(14f,46f+ph-13f,w-58f)
            val top=46f+ph+11f
            // Next to the badge, but the one who's speaking is still the one in the middle.
            bubble(9f,top,w-18f,note,"M-6,0 L-15,-10 L7,0Z",w-36f,top+2,11f)
            saying(16f,top,w-32f,note,12f)
            if(needs!=null) bars(needs,11f,h-9f-foot,w-22f,foot,1,true)
        } else {
            val side=w*.43f
            val ph=70f
            portrait(9f,9f,side,ph)
            val x=9f+side+8f
            val b=w-x-9f
            // Three short lines, and round badges where a chip would be wider than the card.
            line(name,x,24f,b,16f,p.ink,9.6f,title)
            line(kid?.stage?.label() ?: "Your little",x,38f,b,10.6f,p.legible(p.quiet,p.paper),9f)
            line(if(kid==null) "one" else feeling(),x,50.5f,b,10.6f,p.legible(p.primary,p.paper),9f)
            var at=x+10f
            if(vibe!=ParentVibe.NONE) {
                brush.oval(at,69f,10f,10f,p.lavender.toArgb(),outline,1f)
                doodle(vibe.icon,at,69f,15f)
                at+=24f
            }
            if(unread) mail(at,69f,10f)
            val foot=if(needs==null) 0f else 26f
            val high=h-9f-foot-87f-if(needs==null) 0f else 6f
            bubble(9f,87f,w-18f,high,"M-6,0 L0,-7 L6,0Z",9f+side*.5f,89f,10f)
            saying(15f,87f,w-30f,high,if(needs==null) 13f else 11f)
            if(needs!=null) bars(needs,10f,h-9f-foot,w-20f,foot,2,true)
        }
    }

    /** The window everybody looks through: a frame, and the room in it. */
    private fun portrait(x:Float,y:Float,b:Float,h:Float) {
        brush.at(0f,2f) { brush.box(x,y,b,h,17f,cast) }
        brush.box(x,y,b,h,17f,p.butter.toArgb(),outline,1.3f)
        canvas.save()
        clip(x+4f,y+4f,b-8f,h-8f,13f)
        canvas.translate(x+4f,y+4f)
        room(b-8f,h-8f)
        canvas.restore()
        brush.box(x+4f,y+4f,b-8f,h-8f,13f,0,outline,1.1f)
    }

    private fun feeling() = if(kid!!.stage==Stage.egg) "Snug" else if(kid.isSleeping) "Asleep" else kid.mood.label()

    /** Who it is, and how it is. */
    private fun head(x:Float,b:Float,first:Float,second:Float,size:Float,small:Float) {
        line(name,x,first,b-if(unread) 27f else 0f,size,p.ink,size*.64f,title)
        if(unread) mail(x+b-11f,first-7f,11f)
        line(if(kid==null) "Your little one" else "${kid.stage.label()} · ${feeling()}",x,second,b,small,p.legible(p.primary,p.paper),small*.84f)
    }

    /** What this parent is up to, on the lower edge of the frame. */
    private fun badge(x:Float,y:Float,most:Float,size:Float=1f) {
        if(vibe==ParentVibe.NONE) return
        text.textSize=10.6f*size
        val long=min(text.measureText(vibe.label),most-31f*size)
        brush.box(x,y,long+31f*size,18f*size,9f*size,p.lavender.toArgb(),outline,1.1f)
        doodle(vibe.icon,x+12f*size,y+9f*size,15f*size)
        line(vibe.label,x+22f*size,y+12.8f*size,long+1f,10.6f*size,p.legible(p.ink,p.lavender),9f)
    }

    /** Four needs, by name. Whoever is in want of something says so in red as well. */
    private fun bars(needs:Needs,x:Float,y:Float,b:Float,h:Float,across:Int,inline:Boolean,size:Float=10.4f) {
        val levels=needs.four()
        val cell=(b-(across-1)*9f)/across
        val step=h/(4/across)
        val thick=size*.7f
        text.textSize=size
        val label=NAMES.maxOf(text::measureText)
        for(i in levels.indices) {
            val left=x+i%across*(cell+9f)
            val top=y+i/across*step
            val level=(levels[i]/100).coerceIn(0.0,1.0).toFloat()
            line(NAMES[i],left,top+if(inline) step/2+size*.355f else 10f,cell,size,if(level<.3f) p.legible(p.danger,p.paper) else p.ink)
            val from=if(inline) left+label+size*.5f else left
            val long=left+cell-from
            val mid=if(inline) top+step/2 else top+16.6f
            brush.box(from,mid-thick/2,long,thick,thick/2,paper,p.shows(p.edge,p.paper).toArgb(),1f)
            // Never so short that it's only a speck.
            if(level>0) brush.box(from+1.2f,mid-thick/2+1.2f,max(thick-2.4f,(long-2.4f)*level),thick-2.4f,thick/2-1.2f,p.shows(Color(NEEDS[i]),p.card).toArgb())
        }
    }

    // -- Pocket Window ------------------------------------------------------------------------

    /** Nothing but a window on the home screen, with somebody in it. Around it is whatever was there before. */
    fun pocketWindow() {
        val tall=h>=w*1.45f
        val candy=p.roomStyle==RoomStyle.Candy
        val plain=if(candy) brush.rose else if(p.roomStyle==RoomStyle.Botanical) P.caramel else P.toast
        // At night nobody wants a lamp for a frame.
        val wood=if(p.isDark) tint(plain,p.deep.toArgb(),.42f) else plain
        val grain=tint(wood,brush.rim,.34f)
        val x=6f
        val b=w-12f
        val sign=if(tall) 50f else 0f
        // Where the sill is. Everything above it is window.
        val sill=h-15f-if(tall) sign+27f else 0f
        val top=if(weather==SpaceWeather.SNOWY) 7f else 4f
        val arch=arch(x,top,b,sill-top+4f,0f)
        val pane=arch(x,top,b,sill-top+4f,FRAME)
        with(brush) {
            at(0f,2.4f) { shape(arch,cast) }
            shape(arch,wood,outline,1.5f)
            canvas.save()
            canvas.clipPath(pane)
            canvas.translate(x+FRAME,top+FRAME)
            room(b-2*FRAME,sill-top-FRAME)
            canvas.restore()
            canvas.save()
            canvas.clipPath(pane)
            glass(x+FRAME,top+FRAME,b-2*FRAME,sill-top-FRAME)
            canvas.restore()
            shape(pane,0,outline,1.3f)
            // Where the two halves of the arch were joined.
            for(side in -1..1 step 2) dash(w/2+side*(b/2-FRAME+.6f),sill-34f,w/2+side*(b/2-.9f),sill-34f,fade(grain,170),1.2f)
            val ledge=if(tall) sill+20f else sill
            if(tall) {
                hanging(x+5f,ledge+4f,h-sign-3f,b-10f,sign,grain)
                flowers(x+1f,sill,b-2f,wood)
            }
            box(x-3f,ledge,b+6f,10f,5f,wood,outline,1.4f)
            dash(x+5f,ledge+3.4f,x+b-5f,ledge+3.4f,fade(P.icing,if(p.isDark) 60 else 110),1.5f)
            if(!tall) greens(ledge,b)
            if(tall) leftover(x,sill-1f,b,top) else leftover(x,ledge,b,top)
            // In a low one the feet are where the name would be, so it moves aside.
            if(tall) plate(w/2,sill+4.6f,b-16f) else if(w>=h*2.4f) plate(w*.25f,sill-12f,b*.4f,1.25f) else plate(w/2,sill-7f,b-26f)
        }
    }

    /** Round at the top, as far as that leaves something to look at, [inset] units further in on every side. */
    private fun arch(x:Float,y:Float,b:Float,h:Float,inset:Float):Path {
        val r=(min(b*.5f,h*.46f)-inset).coerceAtLeast(4f)
        val low=(7f-inset).coerceAtLeast(2f)
        return Path().apply { addRoundRect(RectF(x+inset,y+inset,x+b-inset,y+h-inset),floatArrayOf(r,r,r,r,low,low,low,low),Path.Direction.CW) }
    }

    /** Light on the pane, and the weather on this side of it. */
    private fun Sketch.glass(x:Float,y:Float,b:Float,h:Float) {
        at(x,y) {
            at(0f,0f,h/130f) {
                shape("M6,74 L52,6 H66 L6,96Z",fade(P.icing,30))
                shape("M6,108 L74,6 H80 L6,118Z",fade(P.icing,24))
            }
            if(weather==SpaceWeather.RAINY) for(i in 0..15) {
                val u=frac(i*.618034f+.11f)
                // Around the edges, where nobody's face is.
                val px=if(i%2==0) b*u*.28f else b*(1-u*.28f)
                val py=h*(.1f+.8f*frac(i*.7549f))
                oval(px,py,1.7f+i%3*.5f,2.4f+i%3*.7f,veil(tint(P.dew,P.icing,.3f),.8f),veil(P.slate,.5f),.7f)
                oval(px-.5f,py-.8f,.5f,.7f,P.icing)
            }
            if(weather==SpaceWeather.SNOWY) for(side in 0..1) at(if(side==0) 0f else b,h,if(side==0) 1f else -1f,1f) {
                oval(0f,0f,34f,20f,fade(P.icing,120))
                oval(0f,0f,22f,12f,fade(P.icing,150))
            }
        }
    }

    /** Something green at both ends of the sill. */
    private fun Sketch.greens(y:Float,b:Float) {
        for(side in -1..1 step 2) at(w/2+side*(b/2-7f),y+1f,side.toFloat(),1f) {
            leaf(1f,0f,.42f,24f,P.grass,rim)
            leaf(-3f,0f,.46f,-22f,tint(P.grass,P.moss,.25f),rim)
            leaf(-7f,1f,.36f,-58f,P.grass,rim)
            if(weather!=SpaceWeather.SNOWY) daisy(-4f,-6f,.36f,if(weather==SpaceWeather.PETALS) P.pink else P.icing)
        }
    }

    /** What the weather leaves on a ledge at [y], and on [top] of the arch. */
    private fun Sketch.leftover(x:Float,y:Float,b:Float,top:Float) {
        when(weather) {
            SpaceWeather.SNOWY -> {
                for(side in -1..1 step 2) at(w/2+side*(b/2-15f),y+1.5f) {
                    shape("M-17,1 Q-16,-6 -8,-6 Q-2,-11 5,-7 Q14,-8 17,1 Q8,5 0,3 Q-9,5 -17,1Z",P.icing,fade(P.denim,150),1f)
                }
                at(w/2,top) { shape("M-30,2.5 Q-25,-4 -13,-4.4 Q-4,-7.5 6,-5 Q20,-5 30,2.5 Q20,1.6 14,3.4 Q4,1.4 -6,3.6 Q-18,1.2 -30,2.5Z",P.icing,fade(P.denim,150),1f) }
            }
            SpaceWeather.PETALS -> for(i in 0..5) at(x+b*(.15f+.14f*i),y+1.5f+i%2*3f,.3f,.2f,i*61f) { shape(RoomPaint.PETAL,if(i%2==0) P.pink else tint(P.pink,P.icing,.5f),fade(P.berry,110),2f) }
            SpaceWeather.RAINY -> for(i in 0..4) at(x+b*(.1f+.2f*i),y+9.6f+i%2*.6f,.72f) { shape("M0,-1 Q3,4 0,5.6 Q-3,4 0,-1Z",tint(P.dew,P.icing,.2f),fade(P.slate,170),1f) }
            SpaceWeather.BREEZY -> leaf(x+b*.8f,y+4f,.24f,76f,P.lime,rim)
        }
    }

    /** A box of flowers on the sill, in bloom as far up as the floor is bare. */
    private fun Sketch.flowers(x:Float,y:Float,b:Float,wood:Int) {
        val snow=weather==SpaceWeather.SNOWY
        for(i in 0..10) leaf(x+13f+(b-26f)*i/10f,y+3f,.58f+i%3*.07f,i*53%64-32f,if(i%2==0) P.grass else tint(P.grass,P.moss,.3f),rim)
        for(i in 0..5) daisy(x+11f+(b-22f)*i/5f,y-7f-i%2*5f,.5f,if(snow) P.dew else if(i%2==0) P.icing else P.pink)
        shape(Path().apply { addRoundRect(x,y-1f,x+b,y+25f,6f,6f,Path.Direction.CW) },tint(if(p.isDark) tint(P.coral,p.deep.toArgb(),.34f) else P.coral,wood,.3f),outline,1.4f)
        dash(x+6f,y+2.8f,x+b-6f,y+2.8f,fade(P.icing,if(p.isDark) 60 else 120),1.6f)
        for(side in -1..1 step 2) heart(x+b/2+side*(b/2-12f),y+12f,.34f,veil(P.icing,if(p.isDark) .7f else 1f))
    }

    /** What's on its mind, on a little sign that hangs [from] the ledge. */
    private fun Sketch.hanging(x:Float,from:Float,y:Float,b:Float,h:Float,string:Int) {
        for(side in -1..1 step 2) dash(w/2+side*b*.33f,from,w/2+side*b*.33f,y+4f,string,1.8f)
        at(0f,2f) { box(x,y,b,h,11f,cast) }
        box(x,y,b,h,11f,paper,edge,1.4f)
        saying(x+7f,y,b-14f,h,11.8f)
    }

    /** The name, how it feels or what its parent is up to, and whether there is mail. What's behind it still shines through. */
    private fun Sketch.plate(x:Float,y:Float,most:Float,size:Float=1f) {
        text.textSize=13f*size
        val long=min(text.measureText(name),most-35f*size)
        val b=long+35f*size
        val left=x-b/2
        box(left,y-4.5f*size,b,24f*size,12f*size,fade(paper,WidgetRenderer.THROUGH),outline,1.2f)
        val own=vibe!=ParentVibe.NONE
        oval(left+12.5f*size,y+7.5f*size,8.6f*size,8.6f*size,(if(own) p.lavender else p.rose).toArgb(),outline,.9f)
        doodle(if(own) vibe.icon else if(kid==null || kid.stage==Stage.egg) "egg" else if(kid.isSleeping) "moon" else kid.mood.picture(),left+12.5f*size,y+7.5f*size,13f*size)
        line(name,left+25f*size,y+12f*size,long+1f,13f*size,p.ink,10f*size)
        if(unread) mail(left+b-1f,y-4f*size,8f*size)
    }

    private fun Mood.picture() = when(this) {
        Mood.hungry -> "pancake"
        Mood.messy -> "bath"
        Mood.sleepy -> "moon"
        Mood.curious -> "think"
        Mood.excited, Mood.proud -> "star"
        else -> "heart"
    }

    private fun Needs.four()=doubleArrayOf(hunger,energy,hygiene,comfort)

    private companion object {
        const val FRAME=6.5f
        /** How far down the floor is painted, a little less. */
        const val FLOOR=530f
        const val SPACED=1.1f
        val NAMES=listOf("Tummy","Rest","Clean","Cozy")
        val NEEDS=intArrayOf(P.marigold,P.dusk,P.lake,P.coral)
    }
}
