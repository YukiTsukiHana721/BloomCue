package app.yanbo

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.random.Random

// Keep the existing preference keys when changing the display names.
val effects=mapOf(
 "樱花飘落" to "落樱缤纷",
 "椿花" to "落椿拂袖",
 "薰衣草" to "紫穗随风",
 "桂花" to "金桂疏雨",
 "彼岸花" to "流朱逐水",
 "下雨" to "烟雨霏霏",
 "下雪" to "飞雪入梦",
 "枫叶飘落" to "丹枫辞秋",
 "萤火" to "萤火流光",
 "星河" to "星河微光",
 "蒲公英" to "蒲公英",
 "关闭" to "关闭"
)

private class Flake(r:Random){
 val start=r.nextFloat()
 val altitude=r.nextFloat()
 val phase=r.nextFloat()*6.28f
 val depth=.45f+r.nextFloat()*.55f
 val speed=.8f+r.nextFloat()*.45f
}

internal fun sakuraPetal()=Path().apply{
  moveTo(0f,1f)
  cubicTo(-.34f,.77f,-1.1f,-.48f,-.23f,-1f)
  lineTo(.02f,-.65f)
  lineTo(.23f,-1f)
  cubicTo(1.03f,-.56f,.64f,.65f,0f,1f)
  close()
 }

@Composable fun HomeWeather(d:Library,dark:Boolean){
 val style=d.homeEffect
 val moon=d.journal==Journal.Moon
 if(style=="关闭"||!ValueAnimator.areAnimatorsEnabled())return
 val bits=remember(style){
  val r=Random(873)
  List(when(style){"下雨"->60;"下雪"->48;"枫叶飘落"->14;"星河"->54;"蒲公英"->15;else->22}){Flake(r)}
 }
 val petal=remember{ sakuraPetal() }
 val camellia=remember{Path().apply{
  moveTo(0f,7f)
  cubicTo(-1f,3f,-10f,0f,-6f,-5f)
  cubicTo(-2f,-10f,11f,-7f,0f,7f)
 }}
 val redRibbon=remember{Path().apply{
  moveTo(-10f,2f)
  cubicTo(-1f,-11f,1f,3f,10f,-1f)
  cubicTo(1f,7f,-2f,-5f,-10f,2f)
 }}
 val leaf=remember{Path().apply{
  moveTo(0f,-1.15f)
  lineTo(.18f,-.6f);lineTo(.37f,-.77f);lineTo(.26f,-.08f)
  lineTo(.8f,-.56f);lineTo(.77f,-.28f);lineTo(1.12f,-.31f)
  lineTo(.86f,.06f);lineTo(.99f,.17f);lineTo(.44f,.33f)
  lineTo(.62f,.69f);lineTo(0f,.51f);lineTo(-.62f,.69f)
  lineTo(-.44f,.33f);lineTo(-.99f,.17f);lineTo(-.86f,.06f)
  lineTo(-1.12f,-.31f);lineTo(-.77f,-.28f);lineTo(-.8f,-.56f)
  lineTo(-.26f,-.08f);lineTo(-.37f,-.77f);lineTo(-.18f,-.6f)
  close()
 }}
 var clock by remember{mutableFloatStateOf(0f)}
 LaunchedEffect(Unit){
  val start=withFrameNanos{it}
  while(true){
   clock=withFrameNanos{(it-start)/1_000_000_000f}
   delay(24)
  }
 }
 Canvas(Modifier.fillMaxSize()){
  val t=clock
  val w=size.width
  val h=size.height+48*density
  val falling=when(style){"下雨"->410;"下雪"->37;"枫叶飘落"->53;"蒲公英"->21;"萤火"->12;"星河"->3;else->46}*density
  bits.forEachIndexed{i,b->
   val angle=b.phase+t*b.speed
   val drift=(h*b.altitude+t*falling*b.depth*b.speed)%h
   val y=when(style){
    "萤火"->h-drift+sin(angle*1.2f)*density*11f
    "星河"->h-drift
    else->drift
   }-24*density
   val x=when(style){
    "下雨"->(w*b.start+w-y*.13f)%w
    "萤火"->w*b.start+density*(sin(angle*.95f)*18f+cos(angle*.38f)*24f)
    "星河"->w*b.start+density*6f*sin(angle*.4f)
    "蒲公英"->(w*b.start+t*density*14f*b.depth+sin(angle*.64f)*density*19f+w)%w
    else->w*b.start+sin(angle*.77f)*density*23f
   }
   val alpha=b.depth*(if(dark).62f else .48f)
   val center=Offset(x,y)
   when(style){
    "萤火"->{
     val pulse=.58f+.42f*sin(angle*2.3f)
     val light=if(dark)Color(0xffeaff97) else Color(0xffb69918)
     val radius=density*b.depth*(1.9f+pulse*1.6f)
     for(k in 1..5)drawCircle(light.copy(.026f+pulse*.026f),radius*k,center)
     drawCircle(light.copy(.36f+.55f*pulse),radius,center)
     drawCircle(Color(0xfffffbd2).copy(.88f),radius*.6f,center)
    }
    "星河"->{
     val twinkle=.5f+.5f*sin(angle*1.8f)
     val tint=if(moon)Color.White else if(dark)Color(0xffd0dbff) else if(i%3==0)Color(0xff8b63bd) else Color(0xff618bd0)
     val light=tint.copy(alpha*(.5f+twinkle))
     val radius=density*b.depth*(1.1f+twinkle)
     drawCircle(light,radius,center)
     if(i%3==0){
      drawCircle(light.copy(alpha*.14f),radius*4f,center)
      val dx=Offset(radius*2.6f,0f)
      val dy=Offset(0f,radius*3.6f)
      drawLine(light,center-dx,center+dx,density,StrokeCap.Round)
      drawLine(light,center-dy,center+dy,density,StrokeCap.Round)
     }
    }
    "蒲公英"->{
     val silk=if(dark)Color(0xfff8efd9) else Color(0xff816956)
     val stem=silk.copy(alpha)
     val r=density*b.depth*11f
     withTransform({rotate(24f+sin(angle*.84f)*32f,center)}){
      drawLine(stem,center,center+Offset(0f,r),.95f*density,StrokeCap.Round)
      drawLine(stem,center+Offset(0f,r),center+Offset(0f,r*1.32f),2.4f*density*b.depth,StrokeCap.Round)
      for(j in -5..5){
       val tip=center+Offset(sin(j*.265f),-cos(j*.265f))*r
       drawLine(silk.copy(alpha*.74f),center,tip,.72f*density,StrokeCap.Round)
       drawCircle(silk.copy(alpha*.75f),density*b.depth,tip)
      }
     }
    }
    "桂花","薰衣草","椿花","彼岸花"->{
     val r=b.depth*density
     withTransform({translate(x,y);rotate(angle*40f,Offset.Zero);scale(r,r,Offset.Zero)}){
      when(style){
       "桂花"->{
        repeat(4){n->withTransform({rotate(n*90f,Offset.Zero)}){
         drawOval(Color(0xffefa11e).copy(alpha*1.3f),Offset(-2.1f,-5f),Size(4.2f,5.2f))
        }}
        drawCircle(Color(0xffb8581e).copy(alpha),1.1f,Offset.Zero)
       }
       "薰衣草"->{
        drawOval(Color(0xff9a73d4).copy(alpha),Offset(-2.8f,-6f),Size(5.6f,12f))
        drawLine(Color.White.copy(alpha),Offset(-1f,-4f),Offset(-1f,0f),1f)
       }
       "椿花"->drawPath(camellia,Color(0xffd53d39).copy(alpha))
       else->drawPath(redRibbon,Color(0xffe4341a).copy(alpha))
      }
     }
    }
    "下雨"->drawLine(Color(0xff6896bd).copy(alpha*.75f),center,
     center+Offset(-2.2f,17f)*density*b.depth,1.15f*density*b.depth,StrokeCap.Round)
    "下雪"->{
     val white=if(dark)Color.White else Color(0xff709bc6)
     val radius=density*b.depth*(if(i%5==0)5f else 2.7f)
     if(i%5==0){
      repeat(3){n->
       val a=angle*.32f+n*1.0472f
       val vec=Offset(cos(a),sin(a))*radius
       drawLine(white.copy(alpha),center-vec,center+vec,density,StrokeCap.Round)
      }
     }else drawCircle(white.copy(alpha*.82f),radius,center)
    }
    else->{
     val maple=style=="枫叶飘落"
     val radius=density*b.depth*if(maple)9.8f else 8.5f
     val shade=when{
      maple&&i%2==0->Color(0xffd65d27)
      maple->Color(0xffed902f)
      i%3==0->Color(0xffdf6895)
      else->Color(0xfff293ba)
     }.copy(alpha)
     withTransform({
      translate(x,y)
      rotate(angle*46f+sin(angle)*42f,Offset.Zero)
      scale(radius*(.45f+.55f*abs(cos(angle))),radius,Offset.Zero)
     }){
      drawPath(if(maple)leaf else petal,shade)
      if(maple)drawLine(shade,Offset(0f,.46f),Offset(0f,1.15f),.09f,StrokeCap.Round)
     }
    }
   }
  }
 }
}
