package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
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
import java.time.LocalDate

@Composable fun Settings(d:Library,mode:String,change:(String)->Unit){
 val context=LocalContext.current
 var show by option(d,"倒计时","开")
 var quote by option(d,"每日一谚","开")
 var dialog by remember{mutableStateOf("")}
 @Composable fun section(name:String,content:@Composable ColumnScope.()->Unit){
  Text(name,Modifier.padding(vertical=10.dp),fontSize=13.sp,color=MaterialTheme.colorScheme.primary)
  Surface(shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(horizontal=16.dp),content=content)}
 }
 Column(Modifier.verticalScroll(rememberScrollState())){
  Heading("设置")
  section("学习"){
   Line("考研目标日期",d.targetDate.ifEmpty{"选择日期"}){
    val day=d.targetDate.takeIf{it.isNotEmpty()}?.let(LocalDate::parse)?:d.today
    android.app.DatePickerDialog(context,{_,year,month,dayOfMonth->
     d.targetDate=pickerDate(year,month,dayOfMonth).toString()
    },day.year,day.monthValue-1,day.dayOfMonth).show()
   }
   Line("显示倒计时",show){show=flip(show)}
   Line("每日一言",quote){quote=flip(quote)}
   Line("学习统计","查看",BloomIcons.Next){dialog="学习统计"}
  }
  section("外观"){
   Line("更换主题",d.journal.title,BloomIcons.Next){dialog="更换主题"}
   if(d.journal!=Journal.Moon)Line("显示模式",mode){change(next(mode,listOf("跟随系统","深色","浅色")))}
   else Line("显示模式","霜月彼岸 · 深色"){dialog="更换主题"}
   Line("首页特效",effects.getValue(d.homeEffect)){dialog="首页特效"}
  }
  section("AI 伴学"){Line("API 配置",if(enabled(d))"已启用" else "未启用"){dialog="API 配置"}}
  Text("播放设置位于播放器右上角的 ⋮ 菜单",Modifier.padding(vertical=14.dp),fontSize=13.sp)
  section("关于"){
   Row(Modifier.fillMaxWidth().padding(vertical=13.dp)){
    Text(context.getString(R.string.app_name),Modifier.weight(1f))
    Text(BuildConfig.VERSION_NAME,color=MaterialTheme.colorScheme.onSurfaceVariant)
   }
   Line("GitHub 仓库",REPOSITORY){openLink(context,REPO_URL)}
   UpdateControls(d.updates)
  }
  Spacer(Modifier.height(16.dp))
 }
 val close={dialog=""}
 when(dialog){
  "更换主题"->JournalPicker(d.journal,close){style->
   d.selectJournal(style)
   close()
  }
  "首页特效"->PopupBox(dialog,close){
   Line("恢复主题默认",effects.getValue(d.journal.effectFor(""))){d.effectOverride="";close()}
   HorizontalDivider()
   effects.forEach{(key,name)->Line(name,"",if(key==d.homeEffect)BloomIcons.Check else null){d.effectOverride=key;close()}}
  }
  "学习统计"->StudyStatsDialog(d,close)
  "API 配置"->ApiSettings(d,close)

 }
}
@Composable private fun JournalPicker(current:Journal,close:()->Unit,choose:(Journal)->Unit){
 val colors=MaterialTheme.colorScheme
 Dialog(onDismissRequest=close,properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
  Surface(Modifier.fillMaxSize()){
   Column(Modifier.safeDrawingPadding().widthIn(max=560.dp).padding(horizontal=20.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     IconButton(close){Icon(BloomIcons.Back,"返回")}
     Text("更换主题",fontWeight=FontWeight.Bold,fontSize=19.sp)
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).selectableGroup()){
     for(style in Journal.entries){
      val active=style==current
      Row(Modifier.fillMaxWidth().selectable(active,role=Role.RadioButton){choose(style)}
       .heightIn(min=84.dp).padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
       val shape=RoundedCornerShape(7.dp)
       Box(Modifier.size(94.dp,58.dp).clip(shape).background(style.paper)
        .border(.7.dp,colors.outlineVariant,shape),contentAlignment=Alignment.Center){
        Botanical(style,Modifier.width(if(style==Journal.Cherry)65.dp else 77.dp).aspectRatio(112f/65))
       }
       Column(Modifier.weight(1f).padding(horizontal=14.dp)){
        Text(style.title,fontSize=16.sp,fontWeight=FontWeight.SemiBold,
         color=if(active)colors.primary else colors.onSurface)
        Text(style.flower+"  ·  "+effects.getValue(style.effectFor("")),fontSize=11.sp,color=colors.onSurfaceVariant)
        Row(Modifier.padding(top=5.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
         for(c in listOf(style.accent,style.tape,style.card,style.other)){
          Box(Modifier.size(16.dp,7.dp).background(c,RoundedCornerShape(2.dp)).border(.4.dp,Color.Gray.copy(.3f)))
         }
        }
       }
       if(active)Box(Modifier.size(22.dp).background(colors.primary,CircleShape),contentAlignment=Alignment.Center){
        Icon(BloomIcons.Check,null,Modifier.size(16.dp),tint=colors.onPrimary)
       }else Box(Modifier.size(20.dp).border(1.dp,colors.outline,CircleShape))
      }
      if(style!=Journal.entries.last())HorizontalDivider(color=colors.outlineVariant.copy(.65f))
     }
    }
   }
  }
 }
}
fun flip(s:String)=if(s=="开")"关" else "开"
fun next(v:String,l:List<String>)=l[(l.indexOf(v)+1)%l.size]
