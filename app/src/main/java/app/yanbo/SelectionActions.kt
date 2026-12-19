package app.yanbo

import android.app.Activity
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.*

@Composable fun SelectionActions(
 d:Library,page:String,selection:List<Clip>,allSelected:Boolean,
 selectAll:()->Unit,cancel:()->Unit
){
 val colors=MaterialTheme.colorScheme
 val ids=remember(selection){selection.map{it.id}.toSet()}
 val grouped=selection.count{it.group.isNotEmpty()}
 val canDelete=localDeleteAllowed(page,selection)
 var dialog by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 var waiting by remember{mutableStateOf<CompletableDeferred<Boolean>?>(null)}
 val system=rememberLauncherForActivityResult(StartIntentSenderForResult()){
  waiting?.complete(it.resultCode==Activity.RESULT_OK)
 }
 val legacy=rememberLauncherForActivityResult(RequestPermission()){waiting?.complete(it)}
 suspend fun approve(sender:IntentSender?):Boolean{
  val answer=CompletableDeferred<Boolean>()
  waiting=answer
  try{
   if(sender!=null)system.launch(IntentSenderRequest.Builder(sender).build())
   else legacy.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
   return answer.await()
  }finally{waiting=null}
 }
 fun moveTo(group:String){
  d.move(ids,group)
  d.notice=if(group.isEmpty())"已从分类移除 $grouped 个视频，本地文件已保留" else "已转移到「$group」"
  cancel()
 }
 fun delete(){
  if(!canDelete)return
  dialog="busy"
  scope.launch{
   val removed=mutableSetOf<String>()
   var stopped=false
   try{
    stopped=!deleteLocal(d,selection,removed,::approve)
   }catch(e:CancellationException){throw e}
   catch(e:Exception){stopped=true}
   finally{
    d.deleted(removed)
    val failed=ids.size-removed.size
    d.notice=when{
     failed==0->"已从本地删除 ${removed.size} 个视频"
     stopped&&removed.isEmpty()->"删除已取消或未获授权"
     else->"已删除 ${removed.size} 个，$failed 个未删除，请检查文件权限"
    }
    dialog=""
    cancel()
   }
  }
 }
 Surface(shadowElevation=6.dp){
  Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=12.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    TextButton(selectAll,enabled=!allSelected){Text("全选")}
    Text("已选 ${ids.size} 项",Modifier.weight(1f),textAlign=TextAlign.Center,fontSize=14.sp)
    TextButton(cancel){Text("取消")}
   }
   HorizontalDivider(color=colors.outlineVariant)
   Row(Modifier.fillMaxWidth()){
    @Composable fun RowScope.action(icon:ImageVector,name:String,kind:String,enabled:Boolean=true){
     val color=when{!enabled->colors.onSurface.copy(alpha=.38f);kind=="delete"->colors.error;else->colors.onSurface}
     Column(Modifier.weight(1f).clickable(enabled=enabled){dialog=kind}.padding(vertical=12.dp),
      horizontalAlignment=Alignment.CenterHorizontally){
      Icon(icon,null,Modifier.size(22.dp),tint=color)
      Text(name,Modifier.padding(top=5.dp),fontSize=12.sp,color=color,textAlign=TextAlign.Center)
     }
    }
    if(page!="")action(Icons.Rounded.FolderOff,"从分类中删除","remove",grouped>0)
    action(Icons.Rounded.DriveFileMove,"转移到其他分类","move")
    if(canDelete)action(Icons.Rounded.DeleteOutline,"从本地删除","delete")
   }
  }
 }
 when(dialog){
  "move"->PopupBox("转移到其他分类",{dialog=""}){
   Line("新建分类","＋"){dialog="create"}
   d.groups.filterNot{g->selection.all{it.group==g}}.forEach{g->Line(g,"›"){moveTo(g)}}
  }
  "create"->NewGroupDialog(d,{dialog="move"}){moveTo(it)}
  "remove"->AlertDialog(
   onDismissRequest={dialog=""},
   title={Text("从分类中删除？")},
   text={Text("$grouped 个视频将移至「未分类」，本地文件、播放进度和笔记都会保留。")},
   dismissButton={TextButton({dialog=""}){Text("取消")}},
   confirmButton={Button({moveTo("")}){Text("移出分类")}}
  )
  "delete"->if(canDelete)AlertDialog(
   onDismissRequest={dialog=""},
   title={Text("从本地删除 ${ids.size} 个视频？")},
   text={Column{
    selection.take(3).forEach{Text(it.title,maxLines=2,overflow=TextOverflow.Ellipsis)}
    if(ids.size>3)Text("另有 ${ids.size-3} 个视频")
    Text("将删除手机上的原文件，可能无法恢复。已保存的笔记和截图会保留。",Modifier.padding(top=14.dp),color=colors.error)
   }},
   dismissButton={TextButton({dialog=""}){Text("取消")}},
   confirmButton={Button(::delete,colors=ButtonDefaults.buttonColors(containerColor=colors.error)){Text("删除原文件")}}
  )
  "busy"->AlertDialog(onDismissRequest={},title={Text("正在处理本地文件")},text={LinearProgressIndicator(Modifier.fillMaxWidth())},confirmButton={})
 }
}
