package app.yanbo

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
 "下雨" to "烟雨霏霏",
 "下雪" to "飞雪入梦",
 "枫叶飘落" to "丹枫辞秋",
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
 val style by option(d,"首页特效",effects.keys.first())
 if(style=="关闭"||!ValueAnimator.areAnimatorsEnabled())return
 val bits=remember(style){
  val r=Random(873)
  List(when(style){"下雨"->60;"下雪"->48;"枫叶飘落"->14;else->22}){Flake(r)}
 }
 val petal=remember{ sakuraPetal() }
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
  val falling=when(style){"下雨"->410;"下雪"->37;"枫叶飘落"->53;else->46}*density
  bits.forEachIndexed{i,b->
   val y=(h*b.altitude+t*falling*b.depth*b.speed)%h-24*density
   val angle=b.phase+t*b.speed
   val x=when(style){
    "下雨"->(w*b.start+w-y*.13f)%w
    else->w*b.start+sin(angle*.77f)*density*23f
   }
   val alpha=b.depth*(if(dark).62f else .48f)
   val center=Offset(x,y)
   when(style){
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
