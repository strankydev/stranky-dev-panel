package dev.stranky.panel

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import kotlin.math.*

/** Low-opacity radial gradients, animated only while the activity is visible. */
class Aurora(private val base:Int, private val dark:Boolean):Drawable(){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase=0f
    private val animator=ValueAnimator.ofFloat(0f,1f).apply{
        duration=18000L; repeatCount=ValueAnimator.INFINITE; interpolator=LinearInterpolator()
        addUpdateListener{phase=it.animatedValue as Float;invalidateSelf()}
    }
    fun start(){if(!animator.isStarted)animator.start()}
    fun stop(){animator.cancel()}
    override fun draw(canvas:Canvas){
        val b=bounds; canvas.drawColor(base); if(b.isEmpty)return
        val w=b.width().toFloat();val h=b.height().toFloat();val t=phase*2*Math.PI
        fun glow(x:Float,y:Float,r:Float,c:Int){
            paint.shader=RadialGradient(b.left+x,b.top+y,r,intArrayOf(c,Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
            canvas.drawRect(b,paint)
        }
        val a=if(dark)0x48 else 0x20
        val r=max(w,h)*0.63f
        glow(w*(0.25f+0.35f*cos(t).toFloat()),h*(0.22f+0.20f*sin(t).toFloat()),r,(a shl 24) or 0x1976F3)
        glow(w*(0.65f+0.32f*sin(t).toFloat()),h*(0.66f+0.23f*cos(t).toFloat()),r,(a shl 24) or 0x713CE0)
        glow(w*(0.35f-0.30f*cos(t).toFloat()),h*(0.9f-0.25f*sin(t).toFloat()),r,(a shl 24) or 0x00AFAE)
        paint.shader=null
    }
    override fun setAlpha(alpha:Int){}
    override fun setColorFilter(filter:ColorFilter?){}
    @Deprecated("Drawable opacity") override fun getOpacity()=PixelFormat.OPAQUE
}
