package app.yanbo

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException

internal val reservedGroups=setOf("*","未分类","全部视频")

@Composable fun NewGroupDialog(d:Library,close:()->Unit,created:(String)->Unit){
 var input by rememberSaveable{mutableStateOf("")}
 val name=input.trim()
 val error=when(name){
  in reservedGroups->"请换一个名称"
  in d.groups->"此分类已存在"
  else->null
 }
 val valid=name.isNotEmpty()&&error==null
 val focus=remember{FocusRequester()}
 fun confirm(){
  if(valid){
   d.createGroup(name)
   created(name)
  }
 }
 AlertDialog(
  onDismissRequest=close,
  title={Text("新建分类")},
  text={
   OutlinedTextField(input,{input=it},Modifier.fillMaxWidth().focusRequester(focus),
    label={Text("分类名称")},singleLine=true,isError=error!=null,
    supportingText=error?.let{message->{Text(message)}},
    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
    keyboardActions=KeyboardActions(onDone={confirm()}))
   LaunchedEffect(Unit){focus.requestFocus()}
  },
  dismissButton={TextButton(close){Text("取消")}},
  confirmButton={Button(::confirm,enabled=valid){Text("确定")}}
 )
}

private const val PARTIAL_VIDEO="android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

@Composable fun VideoScanner(d:Library,close:()->Unit,added:(String)->Unit){
 val activity=LocalContext.current as MainActivity
 val colors=MaterialTheme.colorScheme
 val permissions=remember{
  if(Build.VERSION.SDK_INT>=34)arrayOf(videoPermission,PARTIAL_VIDEO) else arrayOf(videoPermission)
 }
 var asked by rememberSaveable{mutableStateOf(false)}
 var refresh by remember{mutableIntStateOf(0)}
 val request=rememberLauncherForActivityResult(RequestMultiplePermissions()){refresh++}
 var loaded by remember{mutableStateOf<Pair<Boolean,Int>?>(null)}
 var lastScan by remember{mutableLongStateOf(0L)}
 var videos by remember{mutableStateOf(emptyList<ScanItem>())}
 var loading by remember{mutableStateOf(true)}
 var error by remember{mutableStateOf("")}
 var partial by remember{mutableStateOf(false)}
 var query by rememberSaveable{mutableStateOf("")}
 var selected by remember{mutableStateOf(emptySet<String>())}
 var destination by remember{mutableStateOf(false)}
 var create by remember{mutableStateOf(false)}
 BackHandler(onBack=close)

 LaunchedEffect(activity.foreground,refresh){
  if(!activity.foreground)return@LaunchedEffect
  val full=activity.checkSelfPermission(videoPermission)==android.content.pm.PackageManager.PERMISSION_GRANTED
  partial=!full&&Build.VERSION.SDK_INT>=34&&activity.checkSelfPermission(PARTIAL_VIDEO)==android.content.pm.PackageManager.PERMISSION_GRANTED
  if(!full&&!partial){
   loaded=null
   if(!asked){
    asked=true
    request.launch(permissions)
   }else{
    loading=false
    videos=emptyList()
    selected=emptySet()
    error="请允许 ${activity.getString(R.string.app_name)} 访问视频，或在分类目录中点 ＋ 手动选择。"
   }
   return@LaunchedEffect
  }
  val access=full to refresh
  if(loaded==access&&android.os.SystemClock.elapsedRealtime()-lastScan<30000L)return@LaunchedEffect
  error=""
  loading=true
  try{
   videos=d.scanVideos()
   loaded=access
   lastScan=android.os.SystemClock.elapsedRealtime()
   selected=selected.intersect(videos.map{it.clip.id}.toSet())
  }catch(e:CancellationException){
   throw e
  }catch(e:Exception){
   loaded=null
   if(videos.isEmpty())error="读取本机视频失败，请检查权限后重试。" else d.notice="视频刷新失败"
  }finally{loading=false}
 }
 val library=remember(d.clips){d.clips.associateBy{videoKey(it.id)}}
 val visible=remember(query,videos){
  val q=query.trim()
  if(q.isEmpty())videos else videos.filter{it.folder.contains(q,true)||it.clip.title.contains(q,true)}
 }
 val ids=remember(visible){visible.map{it.clip.id}.toSet()}
 val allVisible=ids.isNotEmpty()&&selected.containsAll(ids)
 val chosen=remember(selected,videos){videos.filter{it.clip.id in selected}.map{it.clip}}
 fun apply(group:String){
  d.importSelected(chosen,group)
  added(group)
 }

 Scaffold(bottomBar={
  Surface(shadowElevation=3.dp){
   Row(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
    horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Text("已选 ${selected.size} 项")
    Button({destination=true},enabled=chosen.isNotEmpty()&&!loading){Text("加入分类")}
   }
  }
 }){padding->
  Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=16.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    IconButton(close){Icon(BloomIcons.Back,"返回")}
    Text("本机视频",Modifier.weight(1f),fontSize=21.sp)
    TextButton({selected=if(allVisible)selected-ids else selected+ids},enabled=!loading&&ids.isNotEmpty()){
     Text(if(allVisible)"取消全选" else if(query.isBlank())"全选" else "全选结果")
    }
   }
   if(partial)Line("仅显示已授权的视频","修改权限"){request.launch(permissions)}
   if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
   else if(error.isNotEmpty()){
    Text(error,Modifier.padding(vertical=18.dp))
    OutlinedButton({activity.startActivity(Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+activity.packageName)))}){Text("打开权限设置")}
   }else{
    OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
     placeholder={Text("搜索视频或文件夹")},leadingIcon={Icon(BloomIcons.Search,null)},
     trailingIcon={if(query!="")IconButton({query=""}){Icon(BloomIcons.Close,"清空")}})
    Text(if(videos.isEmpty())"没有找到已授权的视频" else "共 ${visible.size} 个视频",
     Modifier.padding(vertical=10.dp),fontSize=13.sp,color=colors.onSurfaceVariant)
    LazyColumn{
     items(visible,key={it.clip.id}){item->
      val c=item.clip
      val checked=c.id in selected
      val old=library[videoKey(c.id)]
      Row(Modifier.fillMaxWidth().toggleable(checked,role=Role.Checkbox){
       selected=if(it)selected+c.id else selected-c.id
      }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
       Icon(BloomIcons.Video,null,Modifier.size(23.dp),tint=colors.primary)
       Column(Modifier.weight(1f).padding(horizontal=12.dp)){
        Text(c.title,maxLines=2,overflow=TextOverflow.Ellipsis)
        Text(listOfNotNull(item.folder.takeIf{it.isNotBlank()},stamp(c.duration),
         old?.let{"已在「"+it.group.ifBlank{"未分类"}+"」"}).joinToString(" · "),
         fontSize=12.sp,color=colors.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
       }
       Checkbox(checked,null)
      }
     }
    }
   }
  }
 }
 if(create)NewGroupDialog(d,{create=false;destination=true}){apply(it)}
 else if(destination)PopupBox("加入分类 · ${chosen.size} 项",{destination=false}){
  if(chosen.any{!library[videoKey(it.id)]?.group.isNullOrEmpty()}){
   Text("已分类的视频将移到所选分类，观看进度保留。",fontSize=13.sp)
  }
  Line("新建分类","",BloomIcons.Add){destination=false;create=true}
  d.groups.forEach{g->Line(g,"",BloomIcons.Next){apply(g)}}
 }
}
