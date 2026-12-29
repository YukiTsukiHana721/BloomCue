package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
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
 private var launching by mutableStateOf(false)
 override fun onStart(){super.onStart();db.refreshSaying();db.updates.checkIfDue()}
 override fun onStop(){launching=false;super.onStop()}
 override fun onResume(){super.onResume();foreground=true;db.date()}
 override fun onPause(){foreground=false;super.onPause()}
 override fun onCreate(state:Bundle?){
  super.onCreate(state);enableEdgeToEdge()
  launching=state==null && android.animation.ValueAnimator.areAnimatorsEnabled()
  setContent{
   val d=db
   var mode by option(d,"外观","浅色")
   val journal=d.journal
   val dark=journal==Journal.Moon||mode=="深色"||mode=="跟随系统"&&isSystemInDarkTheme()
   val colors=remember(journal,dark){journal.scheme(dark)}
   CompositionLocalProvider(LocalJournal provides journal){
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
    val icons=listOf(BloomIcons.Video,BloomIcons.Notes,BloomIcons.Meal,BloomIcons.Folder,BloomIcons.Settings)
    val open:(String)->Unit={playing=it}
    val back={selected=emptySet<String>();page=null;all=false}
    BackHandler(playing==""&&(page!=null||tab!=0||all)){if(selected.isNotEmpty())selected=emptySet() else if(page!=null||all)back() else tab=0}
    val clip=d.clips.find{it.id==playing}
    LaunchedEffect(dark,clip!=null){
     val bars=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
     bars.isAppearanceLightStatusBars=!dark&&clip==null
     bars.isAppearanceLightNavigationBars=!dark&&clip==null
    }
    val pg=page
    if(clip==null){
     val onHome=tab==0&&pg==null&&!scanning
     DisposableEffect(onHome){
      requestedOrientation=if(onHome)ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      onDispose{}
     }
    }
    var folderQuery by remember(pg){mutableStateOf("")}
    val folderVideos=remember(d.clips,pg){
     if(pg==null)emptyList() else d.clips.filter{pg=="*"||it.group==pg}.sortedBy{it.order}
    }
    val list=remember(folderVideos,folderQuery){folderVideos.searchTitles(folderQuery)}
    val selection=remember(list,selected){list.filter{it.id in selected}}
    if(clip!=null){
     val playerLock=remember{mutableStateOf(false)}
     key(playing){Player(d,clip,foreground,playerLock,open){playing=""}}
    }else if(scanning){
     VideoScanner(d,{scanning=false}){g->scanning=false;page=g}
    }else Scaffold(containerColor=colors.background,contentColor=colors.onBackground,bottomBar={
     if(pg!=null&&selection.isNotEmpty()){
      SelectionActions(d,selection,selection.size==list.size,
       selectAll={selected=list.map{it.id}.toSet()},cancel={selected=emptySet()})
     }else NavigationBar(tonalElevation=0.dp,containerColor=colors.background,windowInsets=WindowInsets.navigationBars){
      val navColors=NavigationBarItemDefaults.colors(indicatorColor=Color.Transparent,selectedIconColor=colors.primary,selectedTextColor=colors.primary)
      tabs.forEachIndexed{i,t->NavigationBarItem(tab==i,{tab=i;back()},{Icon(icons[i],null,Modifier.size(23.dp))},label={TabLabel(t)},colors=navColors)}
     }
    }){pad->
     val home=tab==0&&pg==null&&!all
     // The paper extends underneath the system icons. Keep controls inside the safe area.
     val top=pad.calculateTopPadding()
     Box(Modifier.fillMaxSize().padding(bottom=pad.calculateBottomPadding())){
      if(home)PaperTexture(journal,top,Modifier.matchParentSize().clipToBounds()
       .alpha(if(dark&&journal!=Journal.Moon).28f else 1f))
      else Box(Modifier.fillMaxWidth().height(top+162.dp).background(Brush.verticalGradient(
       listOf(journal.tape.copy(if(dark).12f else .22f),Color.Transparent))))
      HorizontalDivider(Modifier.align(Alignment.BottomCenter),color=colors.onSurfaceVariant.copy(.16f))
     }
     Box(Modifier.fillMaxSize().padding(pad)){
     if(home&&foreground)HomeWeather(d,dark)
     Column(Modifier.fillMaxSize().padding(horizontal=20.dp)){
      Spacer(Modifier.height(8.dp))
      if(pg!=null){
       Row(verticalAlignment=Alignment.CenterVertically){
        IconButton({if(selected.isNotEmpty())selected=emptySet() else back()}){Icon(BloomIcons.Back,"返回")}
        Text(if(pg=="*")"全部视频" else pg.ifEmpty{"未分类"},Modifier.weight(1f),fontSize=20.sp,maxLines=1)
        if(pg in d.groups&&selected.isEmpty())IconButton({
         target=pg
         picker.launch(arrayOf("video/*"))
        },enabled=!d.busy){
         Icon(BloomIcons.Add,"添加到当前分类",Modifier.size(22.dp))
        }
       }
       if(selected.isEmpty()&&(folderVideos.isNotEmpty()||folderQuery.isNotEmpty())){
        VideoSearch(folderQuery,{folderQuery=it},Modifier.fillMaxWidth().padding(vertical=6.dp).heightIn(min=32.dp))
       }
       val remain=remember(folderVideos){folderVideos.sumOf{if(it.done)0L else (it.duration-it.pos).coerceAtLeast(0)}}
       if(folderQuery.isBlank())Text("完成 ${folderVideos.count{it.done}} / ${folderVideos.size}    ·    剩余 ${stamp(remain)}",color=colors.primary)
       else Text("找到 ${list.size} 个视频",color=colors.primary)
       if(selected.isEmpty()&&list.isNotEmpty())Text("长按选择视频，可批量管理",fontSize=12.sp,color=colors.outline)
       if(d.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
       if(list.isEmpty()&&!d.busy)Text(
        if(folderQuery.isNotBlank())"没有匹配的视频" else if(pg in d.groups)"点右上角的 ＋ 选择视频" else "暂无视频",
        Modifier.padding(vertical=28.dp),color=colors.onSurfaceVariant
       )
       key(folderQuery.trim()){LazyColumn{items(list,key={it.id}){c->
        val toggle={selected=if(c.id in selected)selected-c.id else selected+c.id}
        Row(Modifier.fillMaxWidth().padding(vertical=3.dp).watchedShade(c.done)
         .combinedClickable(onClick={if(selected.isEmpty())open(c.id) else toggle()},onLongClick=toggle)
         .padding(horizontal=8.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
         Thumbnail(c,Modifier.width(98.dp).aspectRatio(1.65f))
         Column(Modifier.weight(1f).padding(start=12.dp)){
          Text(c.title,maxLines=2,overflow=TextOverflow.Ellipsis)
          Text(if(c.done)"已看完" else stamp(c.pos)+" / "+stamp(c.duration),color=colors.primary,fontSize=12.sp)
          if(pg=="*")Text(c.group.ifEmpty{"未分类"},fontSize=12.sp,color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
         }
         if(selected.isNotEmpty())Checkbox(c.id in selected,{toggle()})
        }
       }}}
      }else when(tab){
       0->Home(d,all,{all=!all},{page=it},open,{tab=3},{tab=4})
       1->Notes(d)
       2->FoodPage(d)
       3->{
        Heading("文件管理")
        DownloadTools(d.busy,scan={scanning=true},all={page="*"})
        if(d.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        Row(verticalAlignment=Alignment.CenterVertically){
         Text("分类文件夹",Modifier.weight(1f))
         TextButton({edit=""}){Icon(BloomIcons.Add,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp));Text("新建分类")}
        }
        val groupCounts=remember(d.clips){d.clips.groupingBy{it.group}.eachCount()}
        LazyColumn{
         items(d.groups,key={it}){g->
          Row(Modifier.fillMaxWidth().combinedClickable(
           onClick={page=g},onLongClickLabel="管理分类",onLongClick={edit=g}
          ).padding(vertical=15.dp),verticalAlignment=Alignment.CenterVertically){
           Text(g,Modifier.weight(1f).padding(end=12.dp))
           Text((groupCounts[g]?:0).toString())
          }
         }
         item{HorizontalDivider();Line("全部视频",d.clips.size.toString()){page="*"};Line("未分类视频",(groupCounts[""]?:0).toString()){page=""}}
        }
       }
       4->Settings(d,mode){mode=it}
      }
     }
     }
    }
    if(launching)LaunchAnimation{launching=false}
    else if(clip==null)UpdateDialog(d.updates)
    edit?.let{old->
     if(old.isEmpty())NewGroupDialog(d,{edit=null}){edit=null;page=it}
     else CategoryDialog(old,close={edit=null}){
      d.deleteGroup(old)
      edit=null
     }
    }
   }
   }
  }
 }
}
@Composable private fun CategoryDialog(name:String,close:()->Unit,delete:()->Unit){
 var confirming by remember(name){mutableStateOf(false)}
 if(!confirming){
  AlertDialog(onDismissRequest=close,title={Text(name)},
   dismissButton={TextButton(close){Text("取消")}},
   confirmButton={TextButton({confirming=true}){Text("删除分类",color=MaterialTheme.colorScheme.error)}})
 }else{
  AlertDialog(onDismissRequest=close,title={Text("确认删除分类？")},
   text={Text("删除「$name」后，里面的视频会移到「未分类」。本地文件、播放进度和笔记都会保留。")},
   dismissButton={TextButton(close){Text("取消")}},
   confirmButton={
    Button(delete,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,
     contentColor=MaterialTheme.colorScheme.onError)){Text("确认删除")}
   })
 }
}

@Composable fun option(d:Library,k:String,def:String)=remember(d,k){d.setting(k,def)}
@Composable fun Heading(s:String){
 val journal=LocalJournal.current
 Row(Modifier.fillMaxWidth().heightIn(min=62.dp),verticalAlignment=Alignment.CenterVertically){
  Text(s,Modifier.weight(1f),fontSize=25.sp,fontWeight=FontWeight.SemiBold,fontFamily=FontFamily.Serif)
  Botanical(journal,Modifier.width(72.dp).aspectRatio(112f/65))
 }
}
@Composable fun Line(s:String,v:String,icon:ImageVector?=null,click:()->Unit){
 Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
  Text(s,Modifier.weight(1f))
  val accent=MaterialTheme.colorScheme.primary
  if(v.isNotEmpty())Text(v,color=accent,fontWeight=FontWeight.Medium)
  if(icon!=null)Icon(icon,null,Modifier.size(20.dp),tint=accent)
 }
}
@Composable fun PopupBox(title:String,close:()->Unit,body:@Composable ColumnScope.()->Unit){
 Dialog(close){Surface(shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text(title,fontSize=20.sp,fontWeight=FontWeight.Bold);body()
  TextButton(close,Modifier.align(Alignment.End)){Text("关闭")}
 }}}
}
fun Modifier.watchedShade(done:Boolean):Modifier=
 if(done)clip(RoundedCornerShape(16.dp)).background(Color(0x24888890)) else this

@Composable fun Thumbnail(c:Clip,m:Modifier,framed:Boolean=false){
 val ctx=LocalContext.current
 val bmp by produceState<android.graphics.Bitmap?>(null,c.id){
  value=withContext(Dispatchers.IO){runCatching{MediaMetadataRetriever().run{
   try{setDataSource(ctx,Uri.parse(c.id));getScaledFrameAtTime(1000000,2,720,405)}finally{release()}
  }}.getOrNull()}
 }
 Box(m.clip(if(framed)RectangleShape else RoundedCornerShape(18.dp)).background(Color(0xff46333c)),contentAlignment=Alignment.Center){
  bmp?.let{Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
  if(c.done)Box(Modifier.matchParentSize().background(Color(0x73535760)))
  Icon(BloomIcons.PlayCircle,"播放",Modifier.fillMaxHeight(.35f).aspectRatio(1f),tint=Color.White)
  if(c.duration>0)LinearProgressIndicator({c.pos.toFloat()/c.duration},Modifier.align(Alignment.BottomCenter).fillMaxWidth())
 }
}
