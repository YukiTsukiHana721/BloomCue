package app.yanbo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

internal data class StudyDay(val date:LocalDate,val seconds:Long)

internal fun studyWeek(end:LocalDate,load:(LocalDate)->Long)=List(7){i->
 val date=end.minusDays(6L-i)
 StudyDay(date,load(date).coerceAtLeast(0))
}

private fun LocalDate.shortDate()="${monthValue}/${dayOfMonth}"

@Composable internal fun StudyStatsDialog(d:Library,close:()->Unit){
 var weeksAgo by remember(d.today){mutableIntStateOf(0)}
 val end=d.today.minusWeeks(weeksAgo.toLong())
 val days=remember(end,d.seconds){studyWeek(end){day->
  if(day==d.today)d.seconds else d.prefs.getLong(day.toString(),0)
 }}
 val sum=days.sumOf{it.seconds}
 val peak=days.maxOf{it.seconds}
 var selected by remember(end){mutableIntStateOf(if(weeksAgo==0)6 else days.indexOfLast{it.seconds==peak})}
 val choice=days[selected]
 val colors=MaterialTheme.colorScheme
 PopupBox("学习统计",close){
  Row(Modifier.fillMaxWidth().padding(vertical=7.dp)){
   for((title,seconds) in listOf("今日学习" to d.seconds,"累计学习" to d.total)){
    Column(Modifier.weight(1f)){
     Text(title,color=colors.onSurfaceVariant,fontSize=13.sp)
     Text(study(seconds),fontWeight=FontWeight.SemiBold,color=colors.primary,fontSize=17.sp)
    }
   }
  }
  HorizontalDivider()
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   IconButton({weeksAgo++}){Icon(BloomIcons.Back,"前七天",Modifier.size(18.dp))}
   Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
    Text(if(weeksAgo==0)"近 7 天" else "${days.first().date.shortDate()} – ${end.shortDate()}",fontWeight=FontWeight.SemiBold)
    Text("合计 "+study(sum),fontSize=12.sp,color=colors.onSurfaceVariant)
   }
   IconButton({weeksAgo--},enabled=weeksAgo>0){Icon(BloomIcons.Next,"后七天",Modifier.size(18.dp))}
  }
  val chartHeight=116.dp
  Box(Modifier.fillMaxWidth()){
   Column(Modifier.fillMaxWidth().height(chartHeight),verticalArrangement=Arrangement.SpaceBetween){
    repeat(3){HorizontalDivider(color=colors.outlineVariant.copy(.52f))}
   }
   Row(Modifier.fillMaxWidth().selectableGroup()){
    days.forEachIndexed{i,day->
     val active=i==selected
     val ratio=if(peak==0L)0f else day.seconds.toFloat()/peak
     val label=if(day.date==d.today)"今天" else day.date.shortDate()
     Column(Modifier.weight(1f).selectable(active,role=Role.RadioButton){selected=i}
      .semantics{contentDescription=day.date.toString()+" 学习 "+study(day.seconds)},
      horizontalAlignment=Alignment.CenterHorizontally){
      Box(Modifier.height(chartHeight),contentAlignment=Alignment.BottomCenter){
       if(ratio>0f)Box(Modifier.width(17.dp).height((chartHeight*ratio).coerceAtLeast(2.dp))
        .background(colors.primary.copy(if(active)1f else .45f),RoundedCornerShape(5.dp,5.dp,0.dp,0.dp)))
      }
      Text(label,Modifier.padding(top=5.dp),fontSize=11.sp,maxLines=1,
       color=if(active)colors.primary else colors.onSurfaceVariant,fontWeight=if(active)FontWeight.Bold else FontWeight.Normal)
     }
    }
   }
   if(peak==0L)Text("这 7 天还没有学习记录",Modifier.align(Alignment.TopCenter)
    .padding(top=43.dp).background(colors.surface).padding(horizontal=10.dp),color=colors.onSurfaceVariant,fontSize=13.sp)
  }
  Row(Modifier.fillMaxWidth().background(colors.primaryContainer.copy(.55f),RoundedCornerShape(12.dp))
   .padding(12.dp),verticalAlignment=Alignment.CenterVertically){
   Text("${choice.date.monthValue}月${choice.date.dayOfMonth}日",Modifier.weight(1f),fontSize=14.sp)
   Text(study(choice.seconds),color=colors.primary,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
  }
 }
}
