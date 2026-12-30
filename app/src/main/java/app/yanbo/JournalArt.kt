package app.yanbo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.*

private fun DrawScope.branch(a:Offset,b:Offset,c:Offset,col:Color,w:Float){
 drawPath(Path().apply{moveTo(a.x,a.y);quadraticTo(b.x,b.y,c.x,c.y)},col,style=Stroke(w,cap=StrokeCap.Round))
}
private fun DrawScope.blade(x:Float,y:Float,ang:Float,h:Float,w:Float,col:Color){
 withTransform({translate(x,y);rotate(ang,Offset.Zero)}){
  val leaf=Path().apply{moveTo(0f,0f);quadraticTo(-w,-h*.5f,0f,-h);quadraticTo(w*1.22f,-h*.4f,0f,0f)}
  drawPath(leaf,col)
  drawPath(Path().apply{moveTo(0f,0f);quadraticTo(-w,-h*.5f,0f,-h);lineTo(0f,0f)},Color.White.copy(.22f))
  drawLine(Color(0x90f7f4c9),Offset.Zero,Offset(0f,-h*.91f),.42f)
  if(w>6)for(i in 1..3){
   val cy=-h*.2f*i
   for(j in listOf(-1,1))drawLine(Color(0x55fffbce),Offset(0f,cy),Offset(w*.35f*j,cy-h*.18f),.35f)
  }
 }
}
private fun DrawScope.ear(x:Float,y:Float,ang:Float,h:Float,shade:Int){
 val green=Color(0xff628078)
 val purples=listOf(Color(0xff9c82cc),Color(0xff78599d),Color(0xffb49cd6),Color(0xff7a6db8))
 withTransform({translate(x,y);rotate(ang,Offset.Zero)}){
  branch(Offset.Zero,Offset(2f,-h*.42f),Offset(0f,-h),green,.85f)
  blade(1f,-h*.21f,-27f,h*.34f,2.8f,green.copy(.81f))
  blade(1f,-h*.29f,27f,h*.27f,2.9f,Color(0xff9eafa1))
  repeat(6){i->
   val y0=h*(-.56f-.076f*i)
   val k=1.13f-i*.097f
   for(s in listOf(-1,1)){
    val color=purples[(i+shade+if(s<0)1 else 0)%4]
    val x0=.65f+s*k*.6f
    val yy=y0+s*1.3f
    rotate(s*(41-i*2).toFloat(),Offset(x0,yy)){
     drawOval(color,Offset(x0-k*1.74f,yy-k*7f),Size(k*3.48f,k*7f))
     drawOval(Color.White.copy(.33f),Offset(x0-k,yy-k*6.6f),Size(k*1.25f,k*4f))
    }
   }
  }
  drawOval(purples[shade%4],Offset(-1.35f,-h-4),Size(2.85f,5.2f))
 }
}
private fun DrawScope.lavender(){
 for((i,a) in listOf(-50f,46f,-28f,7f,27f,-10f).withIndex()){
  ear(57f+i%3,59f,a,listOf(42f,54f,49f,56f,51f,60f)[i],i)
 }
 val thread=Color(0xffb9905f)
 for(s in listOf(-1,1)){
  branch(Offset(57f,52f),Offset(57f+s*18,44f),Offset(57f+s*13,53f),thread,1f)
  branch(Offset(57f+s*13,53f),Offset(57f+s*12,56f),Offset(57f,52f),thread,1f)
  branch(Offset(57f,52f),Offset(57f+s*4,60f),Offset(57f+s*12,63f),thread,1f)
 }
 drawCircle(Color(0xffc6a572),1.9f,Offset(57f,52f))
}
private fun DrawScope.sakura(x:Float,y:Float,r:Float,a:Float){
 withTransform({translate(x,y);rotate(a,Offset.Zero);scale(r/10,r/10,Offset.Zero)}){
  repeat(5){i->rotate(i*72f,Offset.Zero){
   val p=Path().apply{
    moveTo(0f,.4f);cubicTo(-2.8f,-.6f,-7.3f,-7.4f,-3.4f,-10.1f)
    quadraticTo(-2f,-11f,0f,-8.1f);quadraticTo(.9f,-10.9f,2.3f,-10.5f)
    cubicTo(7.6f,-9.6f,5f,-2.1f,0f,.4f)
   }
   drawPath(p,Brush.verticalGradient(listOf(if(i%2==0)Color(0xfffff4fb)else Color(0xffffdeed),Color(0xffffa2cb),Color(0xfff265a4),Color(0xffc81b60)),-10f,0f))
   drawPath(p,Color(0x89e2548e),style=Stroke(.36f))
   for(s in -1..1)branch(Offset.Zero,Offset(s*1.1f,-5f),Offset(s*2.4f,-8.6f),Color(0x8fffffff),.24f)
  }}
  repeat(16){i->rotate(22.5f*i,Offset.Zero){
   val end=Offset(.2f,-2.5f-i%3*.85f)
   drawLine(Color(0xffffeadb),Offset.Zero,end,.26f)
   drawCircle(if(i%2==1)Color(0xffffbd45)else Color(0xfffff2bf),.42f,end)
  }}
 }
}
private fun DrawScope.cherries(){
 val bark=Color(0xff642c42)
 branch(Offset(139f,-22f),Offset(101f,10f),Offset(56f,12f),bark,4.5f)
 branch(Offset(62f,12f),Offset(21f,7f),Offset(-37f,28f),bark,1.9f)
 branch(Offset(79f,10f),Offset(54f,18f),Offset(22f,49f),bark,1.9f)
 branch(Offset(98f,2f),Offset(96f,29f),Offset(68f,58f),bark,1.4f)
 branch(Offset(106f,0f),Offset(121f,26f),Offset(114f,46f),bark,1.2f)
 branch(Offset(28f,12f),Offset(28f,24f),Offset(-4f,41f),bark,1f)
 branch(Offset(45f,12f),Offset(29f,-11f),Offset(-4f,-10f),bark,1.5f)
 for((x,y) in listOf(111f to 40f,12f to 22f,-24f to 24f,79f to 36f,34f to 36f,53f to 1f)){
  for(i in 0..2){
   val q=Offset(x-7+i*6,y+9f+i%2*8f)
   branch(Offset(x,y),Offset(x-4,y+5),q,Color(0xffa24564),.75f)
   rotate(23f-i*23,q){
    drawOval(Color(0xffe65389),q-Offset(2.7f,2.1f),Size(5.2f,8.1f))
    drawOval(Color(0xffff9dc2),q-Offset(1f,.2f),Size(3.2f,5.8f))
   }
  }
 }
 for((i,p) in listOf(-17f to 17f,-5f to 6f,20f to 4f,25f to 23f,43f to 5f,67f to 6f,89f to -4f,114f to 5f,106f to 29f,81f to 16f,56f to 31f,6f to 18f,88f to 39f,30f to 45f,71f to 56f,-8f to 40f,56f to 14f,94f to 18f).withIndex()){
  sakura(p.first,p.second,listOf(8f,11f,14f,9f,9f,12f,14f,15f,10f,14f,14f,12f,11f,13f,8f,8f,19f,18.5f)[i],i*27f)
 }
}
private fun DrawScope.star(x:Float,y:Float,r:Float){
 withTransform({translate(x,y);scale(r,r,Offset.Zero)}){
  drawPath(Path().apply{
   moveTo(0f,-1.4f);quadraticTo(.07f,-.07f,1f,0f)
   quadraticTo(.07f,.07f,0f,1.4f);quadraticTo(-.07f,.07f,-1f,0f);quadraticTo(-.07f,-.07f,0f,-1.4f)
  },Color.White)
 }
}
private fun DrawScope.eclipse(bw:Boolean){
 val c=Offset(66f,28f)
 drawCircle(Brush.radialGradient(listOf(if(bw)Color(0x6affffff)else Color(0xafff2600),Color.Transparent),c,57f),57f,c)
 drawCircle(Brush.linearGradient(if(bw)listOf(Color.White,Color(0xffb8b8b8))else listOf(Color(0xffffba81),Color(0xffff4931),Color(0xff811125)),Offset(56f,0f),Offset(80f,65f)),33f,c)
 drawCircle(Color(0x6affffff),37f,c,style=Stroke(.55f))
 val moon=Path().apply{addOval(Rect(c,33f))}
 clipPath(moon){
  val rng=kotlin.random.Random(11)
  repeat(240){
   drawCircle(Color.Black.copy(rng.nextFloat()*.07f),rng.nextFloat()*2.5f,Offset(32f+rng.nextFloat()*67f,rng.nextFloat()*66f))
  }
 }
 for(s in listOf(true,false)){
  clipPath(moon,if(s)ClipOp.Difference else ClipOp.Intersect){
   withTransform({translate(-2f,3f);scale(1.08f,1.08f,Offset.Zero)}){lilies(bw,false,s)}
  }
 }
 star(-9f,14f,4f);star(118f,8f,3f);star(99f,58f,2.8f)
}
private fun DrawScope.gold(x:Float,y:Float,r:Float){
 val z=Offset(x,y)
 repeat(4){i->rotate(i*90f+x*3f,z){
  drawOval(if(i%2==1)Color(0xffe99723) else Color(0xffffbc3e),Offset(x-r*.47f,y-r*1.1f),Size(.94f*r,1.22f*r))
 }}
 drawCircle(Color(0xffb8581e),.24f*r,z)
}
private fun DrawScope.osmanthus(){
 branch(Offset(19f,60f),Offset(47f,24f),Offset(106f,8f),Color(0xff785022),1.6f)
 blade(36f,43f,-43f,40f,14f,Color(0xff979d56))
 blade(55f,30f,-14f,32f,14f,Color(0xff6c853e))
 blade(74f,18f,98f,38f,15f,Color(0xff8a994f))
 blade(54f,31f,127f,38f,17f,Color(0xff708149))
 blade(81f,17f,50f,26f,10f,Color(0xff668356))
 blade(35f,44f,123f,27f,10f,Color(0xffb1aa58))
 val rnd=kotlin.random.Random(87)
 for((x,y) in listOf(31f to 39f,50f to 29f,69f to 14f,82f to 34f)){
  repeat(9){i->
   val a=i*2.4f
   val rad=sqrt(i.toFloat())*4.2f
   gold(x+cos(a)*rad,y+sin(a)*rad,2.8f+rnd.nextFloat()*1.7f)
  }
 }
}
private fun DrawScope.camellia(x:Float,y:Float,r:Float){
 withTransform({translate(x,y);scale(r/20,r/20,Offset.Zero)}){
  repeat(3){layer->
   val count=7-layer
   val k=1f-.234f*layer
   repeat(count){i->withTransform({rotate(360f*i/count+layer*25+12,Offset.Zero);scale(k,k,Offset.Zero)}){
    val petal=Path().apply{
     moveTo(-2f,2f);cubicTo(-7f,-4f,-14f,-14f,-6f,-18f)
     cubicTo(1f,-22f,11f,-19f,10f,-13f);cubicTo(11f,-8f,4f,-3f,-2f,2f)
    }
    drawPath(petal,Brush.linearGradient(listOf(Color(0xffff8c79),Color(0xffd6313b),Color(0xff961327),Color(0xff6e061c)),Offset(-7f,-19f),Offset(6f,-3f)))
    drawPath(petal,Color(0x91ffb09a),style=Stroke(.48f))
    branch(Offset(1f,-4f),Offset(-5f,-10f),Offset(-4f,-16f),Color(0x4bffbd98),.6f)
   }}
  }
  repeat(24){i->
   val z=Offset(cos(i*2.4f),sin(i*2.4f))*sqrt(i.toFloat())*1.08f
   drawLine(Color(0xfff5b654),Offset.Zero,z,.64f)
   drawCircle(Color(0xffffe598),.76f,z)
  }
 }
}
private fun DrawScope.camellias(){
 val leaf=Color(0xff1f5944)
 val light=Color(0xff527558)
 branch(Offset(5f,54f),Offset(56f,31f),Offset(109f,5f),Color(0xff705131),1.7f)
 blade(45f,35f,-63f,43f,15f,leaf)
 blade(31f,43f,-101f,32f,13f,light)
 blade(65f,28f,-28f,34f,15f,leaf)
 blade(68f,26f,51f,39f,15f,light)
 blade(75f,29f,94f,38f,16f,leaf)
 blade(63f,32f,148f,34f,15f,leaf)
 blade(47f,37f,-144f,33f,15f,light)
 camellia(77f,22f,15f)
 camellia(47f,34f,23f)
 rotate(-38f,Offset(28f,14f)){
  drawOval(Color(0xffc5293a),Offset(23f,7f),Size(10f,14f))
  blade(28f,22f,-23f,11f,4f,leaf)
 }
}
private fun DrawScope.jasmine(x:Float,y:Float,r:Float){
 withTransform({translate(x,y);scale(r/14,r/14,Offset.Zero)}){
  repeat(2){j->
   val count=8-2*j
   val k=1f-j*.4f
   repeat(count){i->withTransform({rotate(360f*i/count+23f*j+x,Offset.Zero);scale(k,k,Offset.Zero)}){
    val p=Path().apply{moveTo(0f,1f);cubicTo(-8f,-6f,-5f,-15f,1f,-14f);cubicTo(8f,-12f,4f,-3f,0f,1f)}
    drawPath(p,Brush.linearGradient(listOf(Color.White,Color(0xfffffff2),Color(0xffd3dcb5)),Offset(2f,-9f),Offset(-3f,0f)))
    drawPath(p,Color(0xffa1ad89),style=Stroke(.42f))
    branch(Offset.Zero,Offset(-2f,-4f),Offset(0f,-10f),Color(0x7ebdc599),.55f)
   }}
  }
  repeat(7){i->drawCircle(Color(0xffd4ad46),.82f,Offset(cos(i*.9f)*1.9f,sin(i*.9f)*1.9f))}
 }
}
private fun DrawScope.jasmines(){
 val green=Color(0xff487954)
 val sage=Color(0xff7da366)
 branch(Offset(14f,59f),Offset(42f,29f),Offset(103f,11f),green,1.3f)
 blade(41f,40f,-62f,42f,17f,green)
 blade(46f,38f,-22f,39f,20f,sage)
 blade(31f,46f,99f,47f,20f,green)
 blade(72f,27f,12f,28f,15f,green)
 blade(68f,29f,76f,44f,18f,sage)
 blade(71f,26f,128f,44f,18f,green)
 blade(59f,34f,155f,30f,12f,sage)
 for((x,y) in listOf(23f to 14f,58f to 7f,95f to 8f)){
  branch(Offset(x,y),Offset(x-4f,21f),Offset(49f,37f),green,1f)
  drawOval(Color(0xfffffff5),Offset(x-3.6f,y-6f),Size(7.2f,14f))
  drawOval(sage,Offset(x-3.6f,y-6f),Size(7.2f,14f),style=Stroke(.55f))
  blade(x,y+9f,21f,9f,3f,green)
 }
 jasmine(77f,23f,15f);jasmine(49f,32f,19f);jasmine(29f,45f,10f)
}
private fun DrawScope.lilies(bw:Boolean,small:Boolean=false,light:Boolean=false){
 val dark=if(light){if(bw)Color(0xffacacac)else Color(0xfff03728)}else if(bw)Color(0xff151515) else Color(0xffa51307)
 val ink=if(light){if(bw)Color.White else Color(0xffff6346)}else if(bw)Color(0xff303030) else Color(0xffe32810)
 val pale=if(light){if(bw)Color(0xffdadada)else Color(0xffffb491)}else if(bw)Color(0xff666666) else Color(0xfffa451e)
 fun lily(x:Float,y:Float,k:Float,angle:Float){
  withTransform({translate(x,y);rotate(angle,Offset.Zero);scale(k,k,Offset.Zero)}){
   for(i in 0..5){
    val a=(i-2.5f)*31f
    rotate(a,Offset.Zero){
     val h=if(i%2==1)12f else 10f
     branch(Offset.Zero,Offset(-1f,-6f),Offset(0f,-h),dark,1f)
     withTransform({translate(0f,-h)}){
      for(j in 0..4)rotate((j-2)*21f,Offset.Zero){
       val tip=Offset((j-2)*3f,-22f-(j%2)*3f)
       val filament=Path().apply{moveTo(0f,0f);cubicTo(-4f,-5f,tip.x-5f,-21f,tip.x,tip.y)}
       drawPath(filament,ink,style=Stroke(.52f))
       drawOval(dark,tip-Offset(.94f,.48f),Size(1.96f,.96f))
      }
      for(s in listOf(-1f,1f))for(j in 0..2){
       withTransform({scale(s,1f,Offset.Zero);rotate(j*32f-5f,Offset.Zero)}){
        val p=Path().apply{
         moveTo(0f,0f);cubicTo(3f,-14f,12f,-12f,14f,-5f)
         cubicTo(15f,-1f,12f,2f,17f,3f)
         cubicTo(10f,4f,15f,-7f,9f,-7f)
         cubicTo(4f,-8f,4f,-1f,0f,0f)
        }
        drawPath(p,if(j==0)pale else if(j==1)ink else dark)
        branch(Offset(.6f,-.6f),Offset(6f,-13f),Offset(12f,-7.2f),Color.White.copy(.42f),.35f)
       }
      }
     }
    }
   }
  }
 }
 if(!small){
  branch(Offset(41f,63f),Offset(66f,39f),Offset(79f,37f),dark,1.2f)
  lily(79f,37f,.82f,20f)
 }
 branch(Offset(49f,66f),Offset(40f,52f),Offset(38f,39f),dark,1.65f)
 lily(38f,39f,1.06f,-13f)
}

private fun DrawScope.ridges(x:Float,y:Float,w:Float,h:Float,opacity:Float){
 val r=kotlin.random.Random(51)
 repeat(3){j->
  val p=Path().apply{
   moveTo(x,y)
   var noise=0f
   for(i in 0..220){
    val u=i/220f
    noise=noise*.87f+(r.nextFloat()-.5f)*.075f
    val v=(.53f+.21f*sin(u*15+j*4)+.095f*cos(u*29+j*6)+.053f*cos(u*68)+noise)*(1f-.24f*j)
    lineTo(x+w*u,y-h*v)
   }
   lineTo(x+w,y);close()
  }
  drawPath(p,Brush.verticalGradient(listOf(Color(0xff493531).copy(opacity*(1f+.28f*j)),Color.Transparent),y-h*(.88f-j*.25f),y))
 }
}
private fun DrawScope.sunset(){
 val c=Offset(65f,24f)
 val r=kotlin.random.Random(2)
 drawCircle(Brush.verticalGradient(listOf(Color(0xffde3216),Color(0xffff8350),Color(0x00fff4e7)),0f,50f),24.5f,c)
 clipPath(Path().apply{addOval(Rect(c,24.5f))}){
  repeat(390){drawCircle(Color.White.copy(r.nextFloat()*.25f),r.nextFloat()*.75f,Offset(40f+r.nextFloat()*50,r.nextFloat()*50))}
  repeat(17){drawLine(Color(0x75fff4e7),Offset(37f+r.nextFloat()*42,20f+it*1.6f),Offset(92f,20f+it*1.6f),r.nextFloat()*1.3f)}
 }
 for(i in 0..2){
  val x=i*10f-18
  val y=12f+sin(i*4f)*7f
  for(s in listOf(-1,1))branch(Offset(x,y),Offset(x+2*s,y-3),Offset(x+5*s,y-2f+i*.5f),Color(0xff503832),.74f)
 }
 withTransform({translate(-1f,10f);scale(.83f,.83f,Offset.Zero)}){lilies(false,true)}
 withTransform({translate(70f,14f);scale(.71f,.71f,Offset.Zero)}){lilies(false,true)}
}
// Retain the display list, including strokes extending past the decoration's layout bounds.
@Composable private fun Decoration(modifier:Modifier,paint:DrawScope.()->Unit){
 Spacer(modifier.drawWithCache{
  val layer=obtainGraphicsLayer()
  layer.record{paint()}
  onDrawBehind{drawLayer(layer)}
 })
}

@Composable internal fun Botanical(m:Journal,modifier:Modifier=Modifier){
 Decoration(modifier.size(112.dp,65.dp)){
  scale(size.width/112,size.width/112,Offset.Zero){
   when(m){Journal.Lavender->lavender();Journal.Cherry->cherries();Journal.Osmanthus->osmanthus();Journal.Camellia->camellias();Journal.Jasmine->jasmines();Journal.Sunset->sunset();else->eclipse(true)}
  }
 }
}
private fun DrawScope.garden(m:Journal,w:Float,h:Float,top:Float){
 val rng=kotlin.random.Random(71+m.ordinal)
 val (sky,wash)=when(m){
  Journal.Camellia->Color(0xffffcabb) to Color(0xfff5a090)
  Journal.Lavender->Color(0xffdcc8fa) to Color(0xffb6a2e8)
  Journal.Jasmine->Color(0xffc6e6d5) to Color(0xff9ed1bb)
  Journal.Osmanthus->Color(0xffffd489) to Color(0xffffbe4d)
  else->return
 }
 val floor=h
 drawRect(Brush.verticalGradient(listOf(sky,sky.copy(.43f),Color.Transparent),-top,192f),Offset(0f,-top),Size(w,195f+top))
 drawRect(Brush.verticalGradient(listOf(Color.Transparent,wash.copy(.24f)),floor-94,floor),Offset(0f,floor-94),Size(w,94f))
 fun mist(x:Float,y:Float,r:Float,c:Color){
  val p=Offset(x,y)
  drawCircle(Brush.radialGradient(listOf(c,c.copy(0f)),p,r),r,p)
 }
 mist(36f,60f,112f,Color.White.copy(.48f))
 mist(w-76f,57f,99f,Color.White.copy(.37f))
 mist(0f,215f,87f,wash.copy(.16f))
 mist(w,245f,94f,wash.copy(.14f))
 repeat(80){
  drawCircle(Color.White.copy(.27f+.47f*rng.nextFloat()),.35f+rng.nextFloat()*1.25f,Offset(rng.nextFloat()*w,rng.nextFloat()*130))
 }
 when(m){
  Journal.Cherry,Journal.Sunset,Journal.Moon->return
  Journal.Camellia->{
   val gild=Color(0xffc69041)
   fun fan(x:Float,y:Float,n:Int){
    repeat(n){i->repeat(4){k->
     val r=3f+k*3.2f
     drawArc(gild.copy(.35f),180f,180f,false,Offset(x+i*26-r,y-r),Size(2*r,2*r),style=Stroke(.65f))
    }}
   }
   fan(-9f,200f,5)
   fan(w-61,17f,5);fan(w-48,30f,4)
   for(i in 0..2)fan(-10f+13*(i%2),floor-i*13f,16)
   for(i in 0..1)drawCircle(gild.copy(.62f),44f+i*4,Offset(w-54,47f),style=Stroke(if(i==0).93f else .35f))
   branch(Offset(87f,-3f),Offset(124f,1f),Offset(176f,18f),Color(0xff77513e),1.3f)
   blade(131f,6f,-100f,34f,11f,Color(0xff42725a))
   blade(154f,11f,79f,33f,12f,Color(0xff608362))
   camellia(145f,6f,14.5f)
   camellia(171f,16f,8.4f)
   fun petal(x:Float,y:Float,angle:Float,k:Float){
    withTransform({translate(x,y);rotate(angle,Offset.Zero);scale(k,k,Offset.Zero)}){
     val p=Path().apply{moveTo(0f,7f);cubicTo(-1f,3f,-10f,0f,-6f,-5f);cubicTo(-2f,-10f,11f,-7f,0f,7f)}
     drawPath(p,Brush.linearGradient(listOf(Color(0xfffca694),Color(0xffd1443e),Color(0xffa22a2c)),Offset(-3f,-7f),Offset(4f,7f)))
     branch(Offset(-4f,-5f),Offset(.4f,-7f),Offset(2f,-4f),Color.White.copy(.6f),.68f)
    }
   }
   petal(197f,53f,-45f,.92f);petal(178f,69f,61f,.53f)
   petal(33f,124f,-24f,.61f);petal(w-22,177f,63f,.8f)
   petal(49f,194f,-67f,.72f);petal(34f,190f,43f,.45f)
   petal(w-43f,245f,34f,.59f);petal(w*.56f,515f,-54f,.52f)
   repeat(40){
    val p=if(it%2==0)Offset(130f+rng.nextFloat()*107,7f+rng.nextFloat()*74) else Offset(rng.nextFloat()*99,194f+rng.nextFloat()*33)
    rotate(rng.nextFloat()*80,p){drawRect(gild.copy(.64f),p,Size(rng.nextFloat()*2.7f+.6f,rng.nextFloat()*2f+.6f))}
   }
  }
  Journal.Lavender->{
   fun flit(x:Float,y:Float,a:Float,k:Float){
    withTransform({translate(x,y);rotate(a,Offset.Zero);scale(k,k,Offset.Zero)}){
     for(s in listOf(-1f,1f))scale(s,1f,Offset.Zero){
      val p=Path().apply{moveTo(0f,0f);cubicTo(5f,-15f,16f,-14f,12f,-5f);quadraticTo(11f,-1f,6f,0f);cubicTo(14f,5f,4f,12f,0f,2f)}
      drawPath(p,Brush.verticalGradient(listOf(Color(0xff7a5ab7),Color(0xffb99be4),Color(0xff836cc3)),-11f,7f))
      drawPath(p,Color.White,style=Stroke(.52f))
      branch(Offset.Zero,Offset(3f,-5f),Offset(11f,-8f),Color.White.copy(.78f),.6f)
      branch(Offset.Zero,Offset(0f,-6f),Offset(3f,-9f),Color(0xff654b88),.7f)
      drawCircle(Color.White,.95f,Offset(7f,-5f))
     }
     drawOval(Color(0xff584375),Offset(-.8f,-3f),Size(1.6f,8f))
    }
   }
   fun field(x:Float,y:Float,n:Int,sz:Float){
    for(i in 0 until n){
     val k=(.32f+rng.nextFloat()*.48f)*sz
     withTransform({translate(x+i*6f,y);scale(k,k,Offset.Zero)}){
      ear(0f,0f,rng.nextFloat()*39-16f,47f+rng.nextFloat()*23,i)
     }
    }
   }
   field(-10f,floor+6f,65,.87f)
   field(w-11f,268f,3,.85f)
   for(i in 0..3)ear(w-3f,63f+i*9f,-9f-i*11f,63f+i*6f,i)
   flit(192f,37f,-23f,.86f);flit(170f,64f,27f,.47f)
   for((x,y) in listOf(28f to 124f, w-22f to 170f, 208f to 64f, w-72f to 228f, 126f to 207f, 149f to 522f)){
    rotate(x*2f,Offset(x,y)){drawOval(Color(0xffae8eda),Offset(x-2f,y-4.4f),Size(4.2f,8.8f));drawOval(Color.White.copy(.58f),Offset(x-1.7f,y-4f),Size(2f,5f))}
   }
   star(187f,73f,4f);star(211f,27f,5f);star(26f,24f,3.5f)
  }
  Journal.Jasmine->{
   val jade=Color(0xff46845f)
   fun vine(x:Float,y:Float,k:Float){
    withTransform({translate(x,y);scale(k,k,Offset.Zero)}){
     branch(Offset(0f,0f),Offset(23f,26f),Offset(79f,39f),jade,1.25f)
     blade(23f,21f,-132f,29f,11f,Color(0xff69985d))
     blade(41f,27f,56f,29f,14f,Color(0xff5d986e))
     blade(54f,34f,121f,25f,11f,Color(0xff81a567))
     blade(27f,24f,-175f,28f,11f,Color(0xff427e5e))
     jasmine(36f,23f,12.5f);jasmine(69f,37f,8f)
    }
   }
   vine(119f,-11f,.91f)
   withTransform({translate(w,0f);scale(-1f,1f,Offset.Zero)}){vine(-5f,-6f,.78f)}
   for(i in 1..49){
    val x=rng.nextFloat()*w
    val y=rng.nextFloat()*110
    drawLine(Color.White.copy(.59f),Offset(x,y),Offset(x-4,y+11f),.82f)
   }
   fun ripple(x:Float,y:Float,k:Float){
    repeat(3){j->
     val a=k*(12f+j*13f)
     drawOval(jade.copy(.44f-.12f*j),Offset(x-a,y-a*.21f),Size(a*2f,a*.42f),style=Stroke(.75f))
     drawOval(Color.White.copy(.8f),Offset(x-a,y+1-a*.21f),Size(a*2f,a*.42f),style=Stroke(.7f))
    }
   }
   ripple(42f,196f,1.1f);ripple(89f,191f,.52f);ripple(w-29f,232f,.79f)
   ripple(63f,floor-5f,1.4f);ripple(w-108f,floor-12f,2f)
   jasmine(42f,193f,8f);jasmine(w-30f,230f,6.8f)
   jasmine(182f,67f,6.6f);jasmine(26f,127f,5.8f)
   blade(31f,194f,-61f,21f,7f,jade);blade(188f,64f,37f,18f,7f,jade)
   for((x,y) in listOf(89f to 184f,191f to 38f,30f to 74f,w-24f to 164f,w-65f to 134f,175f to 522f)){
    val p=Path().apply{moveTo(x,y-6f);cubicTo(x-2f,y-2f,x-7f,y+4f,x,y+5f);cubicTo(x+7f,y+4f,x+2f,y-2f,x,y-6f)}
    drawPath(p,Brush.verticalGradient(listOf(Color(0x4698ccb4),Color(0xb4599f8f)),y-5,y+5))
    drawPath(p,Color(0xbbffffff),style=Stroke(.6f))
    drawCircle(Color.White,1f,Offset(x+1f,y+2f))
   }
  }
  Journal.Osmanthus->{
   drawCircle(Brush.verticalGradient(listOf(Color(0xfffff5c4),Color(0x9dfffbe6)),14f,97f),36f,Offset(w-56f,47f))
   repeat(55){
    val x=rng.nextFloat()*w
    val y=if(it%3==0)198f+rng.nextFloat()*39 else rng.nextFloat()*89
    val s=1.5f+rng.nextFloat()*8
    drawCircle(Color.White.copy(.19f+rng.nextFloat()*.33f),s,Offset(x,y))
    mist(x,y,s*2.2f,Color(0xffffefa3).copy(.68f))
   }
   fun twig(x:Float,y:Float,k:Float){
    withTransform({translate(x,y);scale(k,k,Offset.Zero)}){
     branch(Offset(-13f,-6f),Offset(28f,15f),Offset(92f,18f),Color(0xff8e5b2f),1.5f)
     blade(32f,10f,-127f,32f,13f,Color(0xff8e9c49))
     blade(48f,15f,66f,32f,12f,Color(0xff69884f))
     blade(55f,14f,126f,28f,12f,Color(0xff9aa248))
     for(i in 0..20){
      val xx=27f+(i%2)*43+rng.nextFloat()*21
      gold(xx,12f+rng.nextFloat()*14,2.5f+rng.nextFloat()*2.3f)
     }
    }
   }
   twig(107f,-6f,1f)
   twig(-16f,176f,.69f)
   for(i in 0..61){
    val x=rng.nextFloat()*w
    gold(x,floor-rng.nextFloat()*16,1.2f+rng.nextFloat()*3.3f)
   }
   for((x,y) in listOf(203f to 34f,25f to 128f,w-41f to 132f,102f to 218f, w-14f to 172f, w-61f to 236f, 175f to 514f)){
    gold(x,y,3.6f);gold(x+10f,y-5f,1.8f)
   }
  }
 }
}

@Composable internal fun PaperTexture(m:Journal,statusInset:Dp,modifier:Modifier){
 val texture=remember(m,statusInset){
  Modifier.drawWithCache{
   if(size.isEmpty())return@drawWithCache onDrawBehind{}
   val bitmap=ImageBitmap(size.width.roundToInt(),size.height.roundToInt())
   CanvasDrawScope().draw(this,layoutDirection,androidx.compose.ui.graphics.Canvas(bitmap),size){
    paintPaper(m,statusInset)
   }
   bitmap.prepareToDraw()
   onDrawBehind{drawImage(bitmap)}
  }
 }
 Spacer(modifier.then(texture))
}

private fun DrawScope.paintPaper(m:Journal,statusInset:Dp){
  val r=kotlin.random.Random(75)
  val px=minOf(1.dp.toPx(),size.width/358f)
  repeat(2400){drawCircle(m.ink.copy(.058f),r.nextFloat()*px*.45f,Offset(r.nextFloat()*size.width,r.nextFloat()*size.height))}
  val topPx=statusInset.toPx()
  val top=topPx/px
  val h=size.height/px-top
  if(h<=0f)return
  val w=size.width/px
  withTransform({translate(0f,topPx);scale(px,px,Offset.Zero)}){
   val faint=m.rule.copy(.16f)
   garden(m,w,h,top)
   when(m){
    Journal.Lavender->for(i in 0..(w/16).toInt())for(j in -ceil(top/16).toInt()..(h/16).toInt())drawCircle(m.rule.copy(.3f),.69f,Offset(i*16f+4,j*16f))
    Journal.Sunset->{
     ridges(0f,88f,w,38f,.19f)
     ridges(0f,240f,w,if(w>345)53f else 45f,.12f)
     ridges(0f,h+12f,w,70f,.24f)
     repeat(1250){
      val a=Offset(r.nextFloat()*w,r.nextFloat()*h)
      drawLine(Color(0x15865942),a,a+Offset(r.nextFloat()*4f,r.nextFloat()*3f),.45f)
     }
    }
    Journal.Moon->{
     val halo=Color(0xff4d4d4d)
     val light=Color.White
     drawCircle(Brush.radialGradient(listOf(halo.copy(.68f),Color.Transparent),Offset(w-51,56f),224f),224f,Offset(w-51,56f))
     repeat(330){drawCircle(light.copy(r.nextFloat()*.68f),r.nextFloat()*.85f,Offset(r.nextFloat()*w,r.nextFloat()*h))}
     star(184f,31f,3f);star(26f,156f,2f);star(97f,214f,2.4f);star(w-35f,171f,3f)
     for(i in 0..6){
      branch(Offset(-7f,206f+i*5),Offset(83f,251f+i*4),Offset(161f,213f+i*3),light.copy(.12f),.45f)
     }
    }
    Journal.Camellia->{
     drawLine(faint,Offset(10f,-top),Offset(10f,h),.7f)
     drawLine(faint,Offset(12f,-top),Offset(12f,h),.4f)
    }
    Journal.Jasmine->{
     for(i in 0..(w/18).toInt())drawLine(faint,Offset(i*18f,-top),Offset(i*18f,h),.48f)
     for(j in -ceil(top/18).toInt()..(h/18).toInt())drawLine(faint,Offset(0f,j*18f),Offset(w,j*18f),.48f)
    }
    else->for(i in -ceil(top/24).toInt()..(h/24).toInt())drawLine(faint,Offset(0f,i*24f),Offset(w,i*24f),.6f)
   }
   if(m==Journal.Cherry){
    drawRect(Brush.verticalGradient(listOf(Color(0xffffc4df),Color.Transparent),-top,160f),Offset(0f,-top),Size(w,160f+top))
    repeat(60){drawCircle(Color.White.copy(.6f),r.nextFloat()*1.6f,Offset(r.nextFloat()*w,r.nextFloat()*120))}
    for((x,y,a) in listOf(Triple(191f,66f,40f),Triple(173f,24f,-35f),Triple(20f,78f,-19f),Triple(128f,131f,60f),Triple(w-64f,129f,-66f),Triple(w-17f,247f,-11f),Triple(w-22f,179f,28f),Triple(30f,201f,-50f),Triple(w-65f,223f,19f))){
     rotate(a,Offset(x,y)){
      drawPath(Path().apply{moveTo(x,y+5f);quadraticTo(x-7.6f,y-4.6f,x-1.5f,y-5f);lineTo(x,y-3f);lineTo(x+1f,y-5.5f);quadraticTo(x+6f,y-3f,x,y+5f)},Color(0xfffa90b7))
     }
    }
   }
   // Fade decorative branches where they meet the status icons.
   if(top>0f){
    val veil=Brush.verticalGradient(listOf(m.paper.copy(.79f),m.paper.copy(.45f),Color.Transparent),-top,18f)
    drawRect(veil,Offset(0f,-top),Size(w,top+18f))
   }
   if(m==Journal.Osmanthus){gold(185f,62f,3f);gold(205f,47f,2.2f);gold(w-36f,218f,4f);gold(w-49f,224f,2.2f)}
  }
}
@Composable internal fun Tape(m:Journal,modifier:Modifier){
 Decoration(modifier.size(75.dp,16.dp)){
  val k=size.width/75
  scale(k,k,Offset.Zero){
   val cut=Path().apply{
    moveTo(0f,0f);lineTo(75f,0f)
    repeat(8){lineTo(74f,2f*it+1f);lineTo(75f,2f*it+2f)}
    lineTo(0f,16f)
    repeat(8){lineTo(1f,15f-2f*it);lineTo(0f,14f-2f*it)}
    close()
   }
   drawPath(cut,m.tape.copy(.79f))
   val clear=Color.White.copy(.38f)
   clipPath(cut){
    when(m){
     Journal.Lavender->{
      repeat(10){drawLine(Color.White.copy(.26f),Offset(8f*it,0f),Offset(8f*it,16f),4f)}
      repeat(2){drawLine(Color.White.copy(.27f),Offset(0f,4f+it*8f),Offset(75f,4f+it*8f),4f)}
     }
     Journal.Cherry->repeat(5){i->
      val z=Offset(i*16f+5,if(i%2==0)6f else 10f)
      repeat(5){rotate(it*72f,z){drawOval(Color(0x99fff5ed),z-Offset(1.6f,5.1f),Size(3.2f,5f))}}
      drawCircle(m.accent.copy(.5f),1f,z)
     }
     Journal.Camellia->repeat(7){i->repeat(3){j->drawCircle(clear,7f-j*2.3f,Offset(i*14f,14f),style=Stroke(.82f));drawCircle(clear,7f-j*2.3f,Offset(i*14f+7,6f),style=Stroke(.82f))}}
     Journal.Jasmine->repeat(5){i->jasmine(i*16f+5,if(i%2==0)6f else 10f,4.1f)}
     Journal.Sunset,Journal.Moon->repeat(12){i->branch(Offset(i*9f-18,16f),Offset(i*9f-6,14f),Offset(i*9f+3,0f),clear,.8f)}

     else->for(i in 0..9)for(j in 0..1)drawCircle(Color(0xa0ffedc9),1.25f,Offset(i*8f+4*j,4f+j*8))
    }
   }
  }
 }
}
@Composable internal fun Corner(m:Journal,index:Int,modifier:Modifier){
 Decoration(modifier.size(49.dp,49.dp)){
  val k=size.width/49
  scale(k,k,Offset.Zero){
   when(m){
    Journal.Lavender->{ear(18f,44f,28f,40f,index);ear(18f,44f,0f,32f,2+index)}
    Journal.Cherry->{
     branch(Offset(51f,-3f),Offset(24f,11f),Offset(17f,35f),Color(0xff924055),1.2f)
     sakura(9f,17f,8f,33f);sakura(31f,16f,16f,40f+index*35);sakura(15f,35f,10f,18f)
    }
    Journal.Camellia->{blade(24f,23f,if(index==0)52f else -56f,22f,11f,Color(0xff255d44));camellia(23f,24f,12f)}
    Journal.Jasmine->{blade(23f,24f,48f,22f,10f,Color(0xff598763));jasmine(22f,22f,11f);jasmine(34f,31f,5f)}
    Journal.Sunset,Journal.Moon->{
     withTransform({translate(-20f,6f);scale(.84f,.84f,Offset.Zero)}){
      branch(Offset(if(index==0)68f else 10f,125f),Offset(15f,74f),Offset(38f,39f),m.accent,.81f)
      lilies(m==Journal.Moon,true,m==Journal.Moon)
      if(m==Journal.Moon){star(72f,60f,3f);star(12f,70f,2.9f)}
     }
    }
    else->{
     blade(21f,32f,50f,25f,8f,Color(0xff92a05b))
     gold(15f,25f,6.2f);gold(20f,13f,4f);gold(30f,30f,3.5f)
    }
   }
  }
 }
}

@Composable internal fun QuoteSprig(modifier:Modifier){
 Canvas(modifier){
  val k=size.height/53f
  scale(k,k,Offset.Zero){
   for(i in 0..5){
    withTransform({translate(-9f,43f+i*2f);scale(.68f,.68f,Offset.Zero)}){
     ear(0f,0f,37f+i*8f,59f+i*8f,i)
    }
   }
  }
 }
}
