package dev.dyna.kinling.widget

import android.content.Context
import android.graphics.*
import android.text.*
import androidx.compose.ui.graphics.toArgb
import dev.dyna.kinling.R
import dev.dyna.kinling.art.*
import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.*
import dev.dyna.kinling.ui.theme.Pigment as P

/** Draw at the launcher's aspect ratio, using the same 160-unit stage in Settings. */
object WidgetRenderer {
    fun render(context: Context, kid: WidgetSnapshot?, theme: Theme, width: Int, height: Int,
        light: Daylight = Daylight.at(), weather: SpaceWeather = SpaceWeather.BREEZY): Bitmap {
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val p=theme.palette()
        val brush=Sketch(p)
        val scale=minOf(width/155f,height/160f)
        canvas.scale(scale,scale)
        val w=width/scale
        val h=height/scale
        val wide=w>=h*1.5f
        val r=p.cornerRadius.value*.88f
        canvas.clipPath(Path().apply { addRoundRect(0f,0f,w,h,r,r,Path.Direction.CW) })
        val text=TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface=context.resources.getFont(R.font.nunito_800)
            color=p.ink.toArgb()
        }
        fun line(value:String,x:Float,y:Float,limit:Float,fontSize:Float) {
            text.textSize=fontSize
            canvas.drawText(TextUtils.ellipsize(value,text,limit.coerceAtLeast(1f),TextUtils.TruncateAt.END).toString(),x,y,text)
        }
        val image=kid?.portrait() ?: Portrait(Species.bunny,stage=Stage.egg)
        RoomArt(kid?.room ?: Room.nursery,light,p,weather).drawOnce(canvas,w,h)
        val edge=p.edge.toArgb()
        // Words stand on the page's own colours. By day the pictures wear a dark outline there, at night the page's edge.
        val paper=p.card.toArgb()
        val label=p.butter.toArgb()
        val divider=if(wide) minOf(w*.49f,h*1.15f) else w
        val artHeight=if(wide) h-6 else h*.64f
        val air=if(wide) 0f else 9f
        canvas.save()
        canvas.translate(0f,air)
        KinlingArt(image,p).signature(canvas,divider,artHeight,air)
        canvas.restore()
        with(brush) {
            c=canvas
            val outline=if(p.isDark) edge else rim
            val bx=if(wide) divider-3 else 7f
            val by=if(wide) h*.24f else h*.66f
            val bw=w-bx-7f
            val bh=h-by-8f
            val titleX=if(wide) bx else 6f
            text.textSize=13f
            val name=kid?.name ?: "Kinling"
            val titleWidth=(text.measureText(name)+20f).coerceAtMost(w-titleX-42f)
            box(titleX,6f,titleWidth,23f,12f,label,outline,1.1f)
            line(name,titleX+9f,22f,titleWidth-17,13f)
            if(kid!=null && kid.unreadNotesCount>0) {
                oval(w-20,18f,13f,13f,paper,outline,1f)
                heart(w-20,19f,.79f,P.coral,-6f)
            }
            val bubble=if(wide) bubble(bx,by,bw,bh,"M0,-10 L-13,-3 Q-17,-1 -12,1 L0,7Z",bx+2,by+bh*.43f)
                else bubble(bx,by,bw,bh,"M-9,0 L1,-11 L9,0Z",w*.48f,by+2)
            at(0f,2f) { shape(bubble,if(p.isDark) fade(p.deep.toArgb(),170) else fade(rim,125)) }
            shape(bubble,paper,edge,1.4f)
            val needs=kid?.needs
            if(needs!=null) {
                val levels=doubleArrayOf(needs.hunger,needs.energy,needs.hygiene,needs.comfort)
                val dots=intArrayOf(P.marigold,P.dusk,P.lake,P.coral)
                val x=if(wide) bx+bw*.5f else w-18f
                val y=if(wide) by+bh-14f else by-15f
                if(!wide) box(x-8,y-49,16f,58f,8f,paper,edge,1f)
                for(i in levels.indices) {
                    val dx=if(wide) x+(i-1.5f)*18 else x
                    val dy=if(wide) y else y-(3-i)*14
                    oval(dx,dy,5.4f,5.4f,paper,rim,.85f)
                    val radius=4.5f*(levels[i]/100).coerceIn(0.0,1.0).toFloat()
                    oval(dx,dy,radius,radius,dots[i])
                }
            }
            val thought=kid?.thoughtBubble?.ifBlank { "Come sit with me?" } ?: "Open the nursery"
            val lines=if(wide) 4 else 2
            text.textSize=if(wide) 13.4f else 12f
            val layout=StaticLayout.Builder.obtain(thought,0,thought.length,text,(bw-14f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setLineSpacing(0f,1.16f)
                .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
            at(bx+7,by+(bh-layout.height-(if(wide && needs!=null) 19 else 0))*.5f) { layout.draw(c) }
        }
        return bitmap
    }

    /** One outline for the card and its tail, so a border runs around both without a seam. */
    private fun bubble(x:Float,y:Float,w:Float,h:Float,tail:String,tailX:Float,tailY:Float) = Path().apply {
        addRoundRect(x,y,x+w,y+h,14f,14f,Path.Direction.CW)
        op(Path().apply { addPath(outline(tail),tailX,tailY) },Path.Op.UNION)
    }
}
