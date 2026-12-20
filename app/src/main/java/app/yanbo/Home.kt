package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.*
import android.net.Uri
import kotlinx.coroutines.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalDensity

@Composable fun Home(d:Library,all:Boolean,toggle:()->Unit,group:(String)->Unit,open:(String)->Unit,files:()->Unit,settings:()->Unit){
 val colors=MaterialTheme.colorScheme
 val c=d.clips.find{it.id==d.last}?:d.clips.firstOrNull()
 val show by option(d,"倒计时","开")
 val quote by option(d,"每日一谚","开")
 BoxWithConstraints(Modifier.fillMaxSize()){
  val short=maxHeight<600.dp
  Column{
   if(!all){
    Text(LocalContext.current.getString(R.string.app_name),
     Modifier.padding(vertical=if(short)2.dp else 6.dp),
     fontSize=27.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.5).sp)
    StudyStats(study(d.seconds),if(show=="开")countdown(d.targetDate,d.today) else null,short,settings)
    if(quote=="开")DailyQuote(d.saying,short,d::refreshSaying)
    Text(if(c==null||d.last=="")"开始学习" else "继续播放",Modifier.padding(bottom=8.dp),fontWeight=FontWeight.Bold,fontSize=18.sp)
    val frame=Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight*(if(short&&quote=="开").21f else .27f)).coerceAtMost(232.dp))
    if(c==null)Box(frame.clip(RoundedCornerShape(18.dp)).background(colors.primaryContainer).clickable(onClick=files),contentAlignment=Alignment.Center){
     Column(horizontalAlignment=Alignment.CenterHorizontally){
      Icon(BloomIcons.Library,null,Modifier.size(40.dp),tint=colors.primary)
      Text("添加第一节课",Modifier.padding(top=8.dp),color=colors.primary)
     }
    }else{
     Thumbnail(c,frame.clickable{open(c.id)})
     Row(Modifier.padding(top=7.dp),verticalAlignment=Alignment.CenterVertically){
      Text(c.title,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Medium)
      Text("  "+stamp(c.pos)+" / "+stamp(c.duration),fontSize=12.sp)
     }
    }
   }
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("我的分类",Modifier.weight(1f),fontSize=18.sp,fontWeight=FontWeight.Bold)
    TextButton(toggle){
     Text(if(all)"返回" else "全部")
     if(!all)Icon(BloomIcons.Next,null,Modifier.size(17.dp))
    }
   }
   if(d.groups.isEmpty())Line("在文件管理中新建分类","",BloomIcons.Add,files)
   val light=colors.background.luminance()>.5f
   val edgeColor=if(light)colors.onSurfaceVariant.copy(alpha=.13f) else Color(0x66000000)
   val grid=Modifier.weight(1f)
   LazyVerticalGrid(GridCells.Fixed(2),if(d.groups.isEmpty())grid else grid.bottomShadow(edgeColor),
    contentPadding=PaddingValues(start=12.dp,end=12.dp,bottom=16.dp),
    horizontalArrangement=Arrangement.spacedBy(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    itemsIndexed(d.groups){i,g->
     val list=d.clips.filter{it.group==g}
     val n=list.count{it.done}
     val card=when{
      !light->colors.primary.copy(alpha=.11f)
      i%2==0->lerp(colors.surface,colors.primaryContainer,.77f)
      else->d.palette.alternate
     }
     Column(Modifier.aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(card).clickable{group(g)}.padding(14.dp),verticalArrangement=Arrangement.SpaceBetween){
      Icon(BloomIcons.Categories[i%BloomIcons.Categories.size],null,Modifier.size(30.dp),tint=colors.primary)
      Column{
       Text(g,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
       Text("$n / ${list.size}",Modifier.padding(vertical=5.dp),fontSize=13.sp,color=colors.primary)
       LinearProgressIndicator({n.toFloat()/list.size.coerceAtLeast(1)},Modifier.fillMaxWidth(),trackColor=colors.primary.copy(.13f))
      }
     }
    }
   }
  }
 }
}

private fun Modifier.bottomShadow(color:Color)=drawWithCache{
 val height=16.dp.toPx().coerceAtMost(size.height)
 val top=size.height-height
 val shadow=Brush.verticalGradient(
  0f to color.copy(alpha=0f),.55f to color.copy(alpha=color.alpha*.28f),1f to color,
  startY=top,endY=size.height)
 onDrawWithContent{
  drawContent()
  if(height>0f)drawRect(shadow,Offset(0f,top),Size(size.width,height))
 }
}

@Composable private fun StudyStats(elapsed:String,remaining:String?,short:Boolean,settings:()->Unit){
 val colors=MaterialTheme.colorScheme
 fun stat(label:String,value:String)=buildAnnotatedString{
  append("$label  ")
  withStyle(SpanStyle(color=colors.primary,fontWeight=FontWeight.SemiBold)){append(value)}
 }
 val stats=listOfNotNull(stat("今日学习",elapsed),remaining?.let{stat("距离考研",it)})
 val style=TextStyle(color=colors.onSurfaceVariant,letterSpacing=0.sp)
 val measurer=rememberTextMeasurer()
 val density=LocalDensity.current
 BoxWithConstraints(Modifier.fillMaxWidth().clickable(onClick=settings)
  .padding(end=if(remaining!=null)16.dp else 0.dp).heightIn(min=if(short)36.dp else 48.dp),
  contentAlignment=Alignment.CenterStart){
  val available=constraints.maxWidth-with(density){12.dp.roundToPx()}*(stats.size-1)
  val size=remember(stats,style,available,density,measurer){
   fitLineFont(15f,available){sp->
    stats.sumOf{measurer.measure(it,style.copy(fontSize=sp.sp),softWrap=false,maxLines=1).size.width}
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   stats.forEach{BasicText(it,style=style.copy(fontSize=size.sp),softWrap=false,maxLines=1)}
  }
 }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun DailyQuote(entry:Saying,short:Boolean,refresh:()->Unit){
 var reading by remember{mutableStateOf(false)}
 val colors=MaterialTheme.colorScheme
 val gray=if(colors.background.luminance()>.5f)Color(0xff686166) else Color(0xffc7bdc3)
 val slant=TextStyle(color=gray,letterSpacing=0.sp,
  textGeometricTransform=TextGeometricTransform(skewX=-.14f))
 Column(Modifier.fillMaxWidth().combinedClickable(
  onClickLabel="换一句",onClick=refresh,
  onLongClickLabel="放大阅读并查看出处",onLongClick={reading=true}
 ).padding(top=if(short)0.dp else 3.dp,bottom=if(short)5.dp else 10.dp)){
  val original="「${entry.original}」"
  // Keep the Chinese line and attribution anchored when there is no foreign text.
  QuoteLine(entry.translation?.let{original},slant,16f)
  QuoteLine(entry.translation?:original,slant,15f)
  QuoteLine("—— "+entry.source,TextStyle(color=gray,letterSpacing=0.sp),13f,Alignment.BottomEnd)
 }
 if(reading){
  Dialog(onDismissRequest={reading=false}){
   Surface(shape=RoundedCornerShape(22.dp)){
    Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp),
     verticalArrangement=Arrangement.spacedBy(12.dp)){
     Text("「${entry.original}」",fontSize=19.sp,lineHeight=29.sp)
     entry.translation?.let{Text(it,fontSize=17.sp,lineHeight=26.sp)}
     Text("—— "+entry.source,Modifier.align(Alignment.End),color=gray,fontSize=14.sp)
     TextButton({reading=false},Modifier.align(Alignment.End)){Text("关闭")}
    }
   }
  }
 }
}

@Composable private fun QuoteLine(value:String?,style:TextStyle,maximum:Float,alignment:Alignment=Alignment.Center){
 val measurer=rememberTextMeasurer()
 val density=LocalDensity.current
 val height=with(density){(maximum+6f).sp.toDp()}
 BoxWithConstraints(Modifier.fillMaxWidth().height(height).padding(horizontal=2.dp),contentAlignment=alignment){
  if(value==null)return@BoxWithConstraints
  val limit=constraints.maxWidth
  val size=remember(value,style,maximum,limit,density,measurer){
   fitLineFont(maximum,limit){sp->
    measurer.measure(value,style.copy(fontSize=sp.sp),softWrap=false,maxLines=1).size.width
   }
  }
  BasicText(value,style=style.copy(fontSize=size.sp),
   softWrap=false,maxLines=1)
 }
}
