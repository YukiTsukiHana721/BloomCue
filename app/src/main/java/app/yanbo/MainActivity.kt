package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.*
import android.net.Uri
import kotlinx.coroutines.*
import android.os.Bundle
import android.widget.Toast
import android.media.MediaMetadataRetriever
import androidx.activity.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.lazy.grid.*
import java.time.LocalDate
import android.content.pm.ActivityInfo

@Composable private fun TabLabel(label:String){
 val measurer=rememberTextMeasurer()
 val density=LocalDensity.current
 val style=LocalTextStyle.current.copy(letterSpacing=0.sp)
 BoxWithConstraints(contentAlignment=Alignment.Center){
  val width=constraints.maxWidth
  val size=remember(label,style,width,density,measurer){
   fitLineFont(12f,width-2){sp->
    measurer.measure(label,style.copy(fontSize=sp.sp),softWrap=false,maxLines=1).size.width
   }
  }
  Text(label,style=style,fontSize=size.sp,softWrap=false,maxLines=1)
 }
}

@OptIn(ExperimentalFoundationApi::class)
class MainActivity:ComponentActivity(){
 val db by viewModels<Library>()
 var foreground by mutableStateOf(false)
 override fun onStart(){super.onStart();db.refreshSaying();db.updates.checkIfDue()}
 override fun onResume(){super.onResume();foreground=true;db.date()}
 override fun onPause(){foreground=false;super.onPause()}
 override fun onCreate(state:Bundle?){
  super.onCreate(state);enableEdgeToEdge()
  setContent{
   val d=db
   var mode by option(d,"外观","浅色")
   val dark=mode=="深色"||mode=="跟随系统"&&isSystemInDarkTheme()
   val colors=if(dark) darkColorScheme(primary=Color(0xffffb4ca),background=Color(0xff1d181b),
    surface=Color(0xff292226),primaryContainer=Color(0xff553042),onPrimaryContainer=Color.White,
    secondaryContainer=Color(0xff553042),onSecondaryContainer=Color(0xffffd9e6))
    else lightColorScheme(primary=Color(0xff984060),background=Color(0xfffff9fb),surface=Color.White,
     onBackground=Color(0xff30242a),onSurface=Color(0xff30242a),onSurfaceVariant=Color(0xff65515a),
     primaryContainer=Color(0xffffe5ee),surfaceTint=Color.White,onPrimaryContainer=Color(0xff762745),
     secondaryContainer=Color(0xffffe5ee),onSecondaryContainer=Color(0xff762745),
     outlineVariant=Color(0xffeadde2),outline=Color(0xff846f77))
   MaterialTheme(colorScheme=colors){
    var playing by remember{mutableStateOf("")}
    var tab by remember{mutableIntStateOf(0)}
    var page by remember{mutableStateOf<String?>(null)}
    var selected by remember{mutableStateOf(emptySet<String>())}
    var edit by remember{mutableStateOf<String?>(null)}
    var target by rememberSaveable{mutableStateOf("")}
    var scanning by rememberSaveable{mutableStateOf(false)}
    var all by remember{mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(OpenMultipleDocuments()){if(it.isNotEmpty())d.importDocuments(it,target)}
    LaunchedEffect(Unit){while(true){delay(30000);d.date()}}
    LaunchedEffect(d.notice){if(d.notice!=""){Toast.makeText(this@MainActivity,d.notice,Toast.LENGTH_SHORT).show();d.notice=""}}
    val tabs=listOf("视频","笔记","今日吃什么","文件管理","设置")
    val icons=listOf(Icons.Rounded.PlayCircle,Icons.Rounded.AutoStories,Icons.Rounded.Restaurant,Icons.Rounded.Folder,Icons.Rounded.Tune)
    val open:(String)->Unit={playing=it}
    val back={selected=emptySet<String>();page=null;all=false}
    BackHandler(playing==""&&(page!=null||tab!=0||all)){if(selected.isNotEmpty())selected=emptySet() else if(page!=null||all)back() else tab=0}
    val clip=d.clips.find{it.id==playing}
    val pg=page
    if(clip==null){
     val onHome=tab==0&&pg==null&&!scanning
     DisposableEffect(onHome){
      requestedOrientation=if(onHome)ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      onDispose{}
     }
    }
    val list=remember(d.clips,pg){
     if(pg==null)emptyList() else d.clips.filter{pg=="*"||it.group==pg}.sortedBy{natural(it.title)}
    }
    val selection=remember(list,selected){list.filter{it.id in selected}}
    if(clip!=null){
     key(playing){Player(d,clip,foreground,open){playing=""}}
    }else if(scanning){
     VideoScanner(d,{scanning=false}){g->scanning=false;page=g}
    }else Scaffold(bottomBar={
     if(pg!=null&&selection.isNotEmpty()){
      SelectionActions(d,pg,selection,selection.size==list.size,
       selectAll={selected=list.map{it.id}.toSet()},cancel={selected=emptySet()})
     }else NavigationBar(tonalElevation=0.dp,containerColor=colors.surface,windowInsets=WindowInsets.navigationBars){
      tabs.forEachIndexed{i,t->NavigationBarItem(tab==i,{tab=i;back()},{Icon(icons[i],null)},label={TabLabel(t)},colors=NavigationBarItemDefaults.colors(indicatorColor=colors.primaryContainer))}
     }
    }){pad->
     Box(Modifier.fillMaxSize().padding(pad)){
     if(tab==0&&pg==null&&!all&&foreground)HomeWeather(d,dark)
     Column(Modifier.fillMaxSize().padding(horizontal=20.dp)){
      Spacer(Modifier.height(8.dp))
      if(pg!=null){
       Row(verticalAlignment=Alignment.CenterVertically){
        IconButton({if(selected.isNotEmpty())selected=emptySet() else back()}){Icon(Icons.Rounded.ArrowBack,"返回")}
        Text(if(pg=="*")"全部视频" else pg.ifEmpty{"未分类"},Modifier.weight(1f),fontSize=20.sp,maxLines=1)
        if(pg in d.groups&&selected.isEmpty())IconButton({
         target=pg
         picker.launch(arrayOf("video/*"))
        },enabled=!d.busy){
         Icon(Icons.Rounded.Add,"添加到当前分类",Modifier.size(22.dp))
        }
       }
       val remain=list.filterNot{it.done}.sumOf{(it.duration-it.pos).coerceAtLeast(0)}
       Text("完成 ${list.count{it.done}} / ${list.size}    ·    剩余 ${stamp(remain)}",color=colors.primary)
       if(selected.isEmpty()&&list.isNotEmpty())Text("长按选择视频，可批量管理",fontSize=12.sp,color=colors.outline)
       if(d.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
       if(list.isEmpty()&&!d.busy)Text(
        if(pg in d.groups)"点右上角的 ＋ 选择视频" else "暂无视频",
        Modifier.padding(vertical=28.dp),color=colors.onSurfaceVariant
       )
       LazyColumn{items(list,key={it.id}){c->
        val toggle={selected=if(c.id in selected)selected-c.id else selected+c.id}
        Row(Modifier.fillMaxWidth().combinedClickable(onClick={if(selected.isEmpty())open(c.id) else toggle()},onLongClick=toggle).padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
         Thumbnail(c,Modifier.width(98.dp).aspectRatio(1.65f))
         Column(Modifier.weight(1f).padding(start=12.dp)){
          Text(c.title,maxLines=2,overflow=TextOverflow.Ellipsis)
          Text(if(c.done)"已看完" else stamp(c.pos)+" / "+stamp(c.duration),color=colors.primary,fontSize=12.sp)
          if(pg=="*")Text(c.group.ifEmpty{"未分类"},fontSize=12.sp,color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
         }
         if(selected.isNotEmpty())Checkbox(c.id in selected,{toggle()})
        }
       }}
      }else when(tab){
       0->Home(d,all,{all=!all},{page=it},open,{tab=3},{tab=4})
       1->Notes(d)
       2->FoodPage(d)
       3->{
        Heading("文件管理")
        FilledTonalButton({scanning=true},Modifier.fillMaxWidth().height(48.dp),enabled=!d.busy){
         Icon(Icons.Rounded.VideoLibrary,null,Modifier.size(19.dp))
         Spacer(Modifier.width(8.dp))
         Text("扫描视频")
        }
        if(d.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        Row(verticalAlignment=Alignment.CenterVertically){Text("分类文件夹",Modifier.weight(1f));TextButton({edit=""}){Text("＋ 新建分类")}}
        LazyColumn{
         items(d.groups){g->Row(verticalAlignment=Alignment.CenterVertically){
          Text(g,Modifier.weight(1f).clickable{page=g}.padding(vertical=15.dp))
          Text(d.clips.count{it.group==g}.toString())
          IconButton({edit=g}){Icon(Icons.Rounded.MoreVert,"管理分类")}
         }}
         item{HorizontalDivider();Line("全部视频",d.clips.size.toString()){page="*"};Line("未分类视频",d.clips.count{it.group==""}.toString()){page=""}}
        }
       }
       4->Settings(d,mode){mode=it}
      }
     }
     }
    }
    if(clip==null)UpdateDialog(d.updates)
    edit?.let{old->
     if(old.isEmpty())NewGroupDialog(d,{edit=null}){edit=null;page=it}
     else PopupBox("管理分类",{edit=null}){
      var name by remember(old){mutableStateOf(old)}
      OutlinedTextField(name,{name=it},singleLine=true,label={Text("名称")})
      Button({d.group(old,name.trim());edit=null},enabled=name.trim() !in listOf("","*",old)){Text("保存")}
      if(old!=""){
       TextButton({d.groups=listOf(old)+(d.groups-old);d.save();edit=null}){Text("置顶")}
       TextButton({d.group(old,"");edit=null}){Text("删除分类，保留所有视频")}
      }
     }
    }
   }
  }
 }
}
@Composable fun option(d:Library,k:String,def:String)=remember(d,k){d.setting(k,def)}
@Composable fun Heading(s:String){Text(s,Modifier.padding(vertical=12.dp),fontSize=27.sp,fontWeight=FontWeight.Bold)}
@Composable fun Line(s:String,v:String,click:()->Unit){
 Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
  Text(s,Modifier.weight(1f));Text(v,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Medium)
 }
}
@Composable fun PopupBox(title:String,close:()->Unit,body:@Composable ColumnScope.()->Unit){
 Dialog(close){Surface(shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text(title,fontSize=20.sp,fontWeight=FontWeight.Bold);body()
  TextButton(close,Modifier.align(Alignment.End)){Text("关闭")}
 }}}
}
@Composable fun Thumbnail(c:Clip,m:Modifier){
 val ctx=LocalContext.current
 val bmp by produceState<android.graphics.Bitmap?>(null,c.id){
  value=withContext(Dispatchers.IO){runCatching{MediaMetadataRetriever().run{
   try{setDataSource(ctx,Uri.parse(c.id));getScaledFrameAtTime(1000000,2,720,405)}finally{release()}
  }}.getOrNull()}
 }
 Box(m.clip(RoundedCornerShape(18.dp)).background(Color(0xff46333c)),contentAlignment=Alignment.Center){
  bmp?.let{Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
  Icon(Icons.Rounded.PlayCircle,"播放",Modifier.fillMaxHeight(.35f).aspectRatio(1f),tint=Color.White)
  if(c.duration>0)LinearProgressIndicator({c.pos.toFloat()/c.duration},Modifier.align(Alignment.BottomCenter).fillMaxWidth())
 }
}
