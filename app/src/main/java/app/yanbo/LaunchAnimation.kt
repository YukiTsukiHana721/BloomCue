package app.yanbo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

private fun Float.phase(from:Float,to:Float):Float{
 val u=((this-from)/(to-from)).coerceIn(0f,1f)
 return u*u*(3f-2f*u)
}

@Composable internal fun LaunchAnimation(finish:()->Unit){
 val time=remember{Animatable(0f)}
 val colors=MaterialTheme.colorScheme
 val petal=remember{ sakuraPetal() }
 val badge=RoundedCornerShape(32.dp)
 LaunchedEffect(Unit){
  time.animateTo(1f,tween(2300,easing=LinearEasing))
  finish()
 }
 Box(Modifier.fillMaxSize()
  .graphicsLayer{alpha=1f-time.value.phase(.84f,1f)}
  .background(colors.background)
  .clickable(interactionSource=null,indication=null,onClickLabel="跳过启动动画",onClick=finish),
  contentAlignment=Alignment.Center){
  Canvas(Modifier.fillMaxSize().drawWithCache{
   val origin=size.center-Offset(0f,28.dp.toPx())
   val radius=min(size.width*.46f,185.dp.toPx())
   val glow=Brush.radialGradient(listOf(colors.primaryContainer.copy(alpha=.8f),
    colors.primaryContainer.copy(alpha=0f)),origin,radius.coerceAtLeast(1f))
   onDrawBehind{drawCircle(glow,radius,origin)}
  }){
   val t=time.value
   val origin=center-Offset(0f,28.dp.toPx())
   val radius=min(size.width*.46f,185.dp.toPx())
   repeat(12){i->
    val a=i*2.4f
    val progress=t.phase((i%4)*.04f,.56f+(i%3)*.07f)
    val distance=radius*(.28f+(.36f+(i%4)*.084f)*progress)
    val x=origin.x+cos(a)*distance+sin(a+t*4f)*10.dp.toPx()
    val y=origin.y+sin(a)*distance+((t*t)*44-12).dp.toPx()
    val r=(5+i%4).dp.toPx()
    val color=if(i%3==0)colors.primary else Color(0xfff47da6)
    withTransform({
     translate(x,y)
     rotate(i*47f+t*135f,Offset.Zero)
     scale(r*(.5f+.5f*abs(cos(a+t*5f))),r,Offset.Zero)
    }){
     drawPath(petal,color,alpha=(.34f+.09f*(i%4))*t.phase(.03f,.3f))
    }
   }
  }
  Column(horizontalAlignment=Alignment.CenterHorizontally){
   Image(painterResource(R.drawable.bloomcue),null,Modifier.size(108.dp).graphicsLayer{
    val t=time.value
    val enter=t.phase(0f,.24f)
    alpha=t.phase(0f,.13f)
    scaleX=.79f+.24f*enter-.03f*t.phase(.24f,.37f)
    scaleY=scaleX
    translationY=12.dp.toPx()*(1f-enter)
    shape=badge
    shadowElevation=8.dp.toPx()
    ambientShadowColor=colors.primary
    spotShadowColor=colors.primary
   }.clip(badge))
   Spacer(Modifier.height(16.dp))
   Text(stringResource(R.string.app_name),Modifier.graphicsLayer{
    val enter=time.value.phase(.12f,.36f)
    alpha=enter
    translationY=10.dp.toPx()*(1f-enter)
   },fontSize=28.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.6).sp,color=colors.primary)
  }
 }
}
