package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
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
 var effect by option(d,"首页特效",effects.keys.first())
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
   Line("显示模式",mode){change(next(mode,listOf("跟随系统","深色","浅色")))}
   Row(Modifier.fillMaxWidth().clickable{dialog="主题颜色"}.padding(vertical=13.dp),
    verticalAlignment=Alignment.CenterVertically){
    Text("主题颜色",Modifier.weight(1f))
    Box(Modifier.size(16.dp).background(d.palette.accent,CircleShape))
    Text(d.palette.name,Modifier.padding(start=8.dp),color=MaterialTheme.colorScheme.primary)
   }
   Line("首页特效",effects[effect]?:effects.values.first()){dialog="首页特效"}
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
  "主题颜色"->PopupBox(dialog,close){
   themePalettes.forEach{palette->
    val selected=d.palette==palette
    Row(Modifier.fillMaxWidth().selectable(selected,role=Role.RadioButton){
     d.themeName=palette.name
     close()
    }.heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(24.dp).background(palette.accent,CircleShape))
     Text(palette.name,Modifier.weight(1f).padding(start=14.dp))
     if(selected)Icon(BloomIcons.Check,null,tint=MaterialTheme.colorScheme.primary)
    }
   }
  }
  "首页特效"->PopupBox(dialog,close){
   effects.forEach{(key,name)->Line(name,"",if(key==effect)BloomIcons.Check else null){effect=key;close()}}
  }
  "学习统计"->PopupBox(dialog,close){Text("今日  "+study(d.seconds));Text("累计  "+study(d.total))}
  "API 配置"->ApiSettings(d,close)

 }
}
fun flip(s:String)=if(s=="开")"关" else "开"
fun next(v:String,l:List<String>)=l[(l.indexOf(v)+1)%l.size]
