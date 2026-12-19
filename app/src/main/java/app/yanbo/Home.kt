package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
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
    @Composable fun stat(k:String,v:String){
     Row(Modifier.fillMaxWidth().clickable(onClick=settings).padding(vertical=if(short)1.dp else 4.dp)){
      Text(k,Modifier.weight(1f),color=colors.onSurfaceVariant)
      Text(v,fontWeight=FontWeight.SemiBold,color=colors.primary)
     }
    }
    stat("今日学习",study(d.seconds))
    if(show=="开")stat("距离考研",countdown(d.targetDate,d.today))
    if(quote=="开")DailyQuote(d.saying,short,d::refreshSaying)
    Text(if(c==null||d.last=="")"开始学习" else "继续播放",Modifier.padding(bottom=8.dp),fontWeight=FontWeight.Bold,fontSize=18.sp)
    val frame=Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight*(if(short&&quote=="开").21f else .27f)).coerceAtMost(232.dp))
    if(c==null)Box(frame.clip(RoundedCornerShape(18.dp)).background(colors.primaryContainer).clickable(onClick=files),contentAlignment=Alignment.Center){
     Column(horizontalAlignment=Alignment.CenterHorizontally){
      Icon(Icons.Rounded.VideoLibrary,null,Modifier.size(40.dp),tint=colors.primary)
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
    TextButton(toggle){Text(if(all)"返回" else "全部  ›")}
   }
   if(d.groups.isEmpty())Line("在文件管理中新建分类","＋",files)
   LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    itemsIndexed(d.groups){i,g->
     val list=d.clips.filter{it.group==g}
     val n=list.count{it.done}
     Column(Modifier.aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(if(colors.background.luminance()>.5f)if(i%2==0)Color(0xfffceaf0) else Color(0xfff4edf8) else colors.primary.copy(alpha=.11f)).clickable{group(g)}.padding(16.dp),verticalArrangement=Arrangement.SpaceBetween){
      Icon(listOf(Icons.Rounded.Functions,Icons.Rounded.School,Icons.Rounded.MenuBook,Icons.Rounded.Science)[i%4],null,Modifier.size(30.dp),tint=colors.primary)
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

@Composable private fun DailyQuote(entry:Saying,short:Boolean,refresh:()->Unit){
 val colors=MaterialTheme.colorScheme
 val gray=if(colors.background.luminance()>.5f)Color(0xff686166) else Color(0xffc7bdc3)
 val slant=LocalTextStyle.current.copy(textGeometricTransform=TextGeometricTransform(skewX=-.14f))
 Row(Modifier.fillMaxWidth().clickable(onClickLabel="换一句",onClick=refresh)
  .padding(vertical=if(short)5.dp else 10.dp).height(IntrinsicSize.Min)){
  Box(Modifier.fillMaxHeight().width(3.dp).background(gray.copy(alpha=.26f),RoundedCornerShape(2.dp)))
  Column(Modifier.weight(1f).padding(start=10.dp,end=3.dp)){
   Row(verticalAlignment=Alignment.Top){
    Text("每日一言：",color=gray,fontSize=13.sp,lineHeight=19.sp)
    Text("「${entry.chinese}」",Modifier.weight(1f).padding(end=4.dp),
     style=slant,color=gray,fontSize=13.sp,lineHeight=19.sp)
    Icon(Icons.Rounded.Refresh,"刷新每日一言",Modifier.size(18.dp),tint=gray)
   }
   Text(entry.english,Modifier.fillMaxWidth().padding(top=2.dp,end=3.dp),
    color=gray,style=slant,fontSize=13.sp,letterSpacing=0.sp,lineHeight=17.sp,minLines=if(short)1 else 2)
   Text("—— "+entry.source,Modifier.align(Alignment.End),
    color=gray,fontSize=11.sp,lineHeight=16.sp)
  }
 }
}
