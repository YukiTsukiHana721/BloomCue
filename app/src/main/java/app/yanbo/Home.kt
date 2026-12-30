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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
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
 val paper=LocalJournal.current
 val counts=remember(d.clips){
  d.clips.groupingBy{it.group}.fold(0 to 0){(total,done),clip->
   total+1 to if(clip.done)done+1 else done
  }
 }
 val c=d.clips.find{it.id==d.last}?:d.clips.firstOrNull()
 val show by option(d,"倒计时","开")
 val quote by option(d,"每日一谚","开")
 BoxWithConstraints(Modifier.fillMaxSize()){
  val short=maxHeight<600.dp||LocalDensity.current.fontScale>1.2f
  Column{
   if(!all){
    Row(Modifier.fillMaxWidth().height(if(short)46.dp else 66.dp),verticalAlignment=Alignment.CenterVertically){
     Text(LocalContext.current.getString(R.string.app_name),Modifier.weight(1f),
      fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,fontSize=if(short)23.sp else 30.sp,
      letterSpacing=(-.7).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
     Botanical(paper,Modifier.width(if(short)68.dp else 102.dp).aspectRatio(112f/65))
    }
    StudyStats(study(d.seconds),if(show=="开")countdown(d.targetDate,d.today) else null,short,settings)
    if(quote=="开")DailyQuote(d.saying,short,d::refreshSaying)
    SectionLabel(if(c==null||d.last=="")"开始学习" else "继续播放",Modifier.padding(bottom=14.dp))
    val frame=Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight*(if(short&&quote=="开").21f else .27f)).coerceAtMost(232.dp))
    Box(frame){
    val border=when(paper){
     Journal.Sunset,Journal.Moon->Modifier.rotate(-.8f).background(paper.rule).padding(1.dp)
     else->Modifier.rotate(-.8f).shadow(2.dp).background(Color.White).padding(5.dp)
    }
    val image=Modifier.fillMaxSize().then(border)
    if(c==null)Box(image.clip(RectangleShape).background(colors.primaryContainer).clickable(onClick=files),contentAlignment=Alignment.Center){
     Column(horizontalAlignment=Alignment.CenterHorizontally){
      Icon(BloomIcons.Library,null,Modifier.size(40.dp),tint=colors.primary)
      Text("添加第一节课",Modifier.padding(top=8.dp),color=colors.primary)
     }
    }else Thumbnail(c,image.clickable{open(c.id)},framed=true)
    Tape(paper,Modifier.align(Alignment.TopCenter).offset(y=(-7).dp).rotate(if(paper==Journal.Lavender)-3f else 3f))
    }
    if(c!=null){
     Row(Modifier.padding(top=7.dp),verticalAlignment=Alignment.CenterVertically){
      Text(c.title,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Medium)
      Text("  "+stamp(c.pos)+" / "+stamp(c.duration),fontSize=12.sp)
     }
    }
   }
   Row(verticalAlignment=Alignment.CenterVertically){
    SectionLabel("我的分类",Modifier.weight(1f))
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
    contentPadding=PaddingValues(start=3.dp,end=3.dp,top=4.dp,bottom=23.dp),
    horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    itemsIndexed(d.groups,key={_,g->g}){i,g->
     val (total,n)=counts[g]?:(0 to 0)
     val card=when{
      !light&&paper!=Journal.Moon->colors.primary.copy(alpha=.11f)
      i%2==0->paper.card
      else->paper.other
     }
     val shell=Modifier.rotate(if(i%2==0)-1.4f else 1.2f).shadow(1.dp,clip=true).background(card)
     val tint=if(i%2==1&&light)paper.second else colors.primary
     Box(Modifier.aspectRatio(1.06f).then(shell).clickable{group(g)}){
      Corner(paper,i%2,Modifier.align(Alignment.TopEnd).padding(end=6.dp,top=5.dp))
     Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.SpaceBetween){
      val symbol=when{
       "数学" in g||"高数" in g->"∫ dx"
       "英语" in g->"Aa"
       "线性" in g->"Aᵀ"
       "概率" in g->"P"
       else->null
      }
      if(symbol!=null)Text(symbol,fontSize=24.sp,color=tint,fontStyle=FontStyle.Italic,fontFamily=FontFamily.Serif)
      else Icon(BloomIcons.Categories[i%BloomIcons.Categories.size],null,Modifier.size(30.dp),tint=tint)
      Column{
       Text(g,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
       Text("$n / $total",Modifier.padding(vertical=5.dp),fontSize=13.sp,color=tint)
       LinearProgressIndicator({n.toFloat()/total.coerceAtLeast(1)},Modifier.fillMaxWidth().height(2.dp),color=tint,trackColor=tint.copy(.16f))
      }
      }
     }
    }
   }
  }
 }
}

@Composable private fun SectionLabel(label:String,modifier:Modifier){
 val journal=LocalJournal.current
 Box(modifier){
  Box(Modifier.align(Alignment.BottomStart).width(68.dp).height(8.dp).rotate(-2f).background(journal.tape.copy(.35f)))
  Text(label,fontSize=16.sp,fontWeight=FontWeight.Bold)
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
 val journal=LocalJournal.current
 val gray=colors.onSurfaceVariant
 val slant=TextStyle(color=colors.onBackground,letterSpacing=0.sp,
  fontFamily=FontFamily.Serif,
  textGeometricTransform=TextGeometricTransform(skewX=-.14f))
 Column(Modifier.fillMaxWidth().combinedClickable(
  onClickLabel="换一句",onClick=refresh,
  onLongClickLabel="放大阅读并查看出处",onLongClick={reading=true}
 ).padding(top=if(short)0.dp else 3.dp,bottom=if(short)5.dp else 20.dp)){
  val original="「${entry.original}」"
  // Keep the Chinese line and attribution anchored when there is no foreign text.
  QuoteLine(entry.translation?.let{original},slant,16f)
  QuoteLine(entry.translation?:original,slant,15f)
  Box(Modifier.fillMaxWidth()){
   if(journal==Journal.Lavender&&!short)QuoteSprig(Modifier.offset(x=(-20).dp).size(55.dp,26.dp))
   Box(Modifier.padding(start=if(!short)55.dp else 0.dp)){
    QuoteLine("—— "+entry.source,TextStyle(color=gray,letterSpacing=0.sp),13f,Alignment.BottomEnd)
   }
  }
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
