package app.yanbo

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.saveable.rememberSaveable

// Register outside the conditional bottom bar so recreation cannot lose a system result.
@Composable internal fun DeleteApproval(transaction:DeleteTransaction,clear:()->Unit){
 val system=rememberLauncherForActivityResult(StartIntentSenderForResult()){
  transaction.approval?.answer?.complete(it.resultCode==Activity.RESULT_OK)
 }
 val legacy=rememberLauncherForActivityResult(RequestPermission()){transaction.approval?.answer?.complete(it)}
 val request=transaction.approval
 LaunchedEffect(request){
  if(request!=null&&!request.launched){
   request.launched=true
   try{
    if(request.sender!=null)system.launch(IntentSenderRequest.Builder(request.sender).build())
    else legacy.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
   }catch(_:Exception){request.answer.complete(false)}
  }
 }
 if(transaction.running){
  LaunchedEffect(Unit){clear()}
  AlertDialog(onDismissRequest={},title={Text("正在处理本地文件")},text={LinearProgressIndicator(Modifier.fillMaxWidth())},confirmButton={})
 }
}

@Composable fun SelectionActions(
 d:Library,selection:List<Clip>,allSelected:Boolean,
 selectAll:()->Unit,cancel:()->Unit
){
 val colors=MaterialTheme.colorScheme
 val ids=remember(selection){selection.map{it.id}.toSet()}
 val grouped=remember(selection){selection.folderMembers()}
 var dialog by rememberSaveable{mutableStateOf("")}
 fun moveTo(group:String){
  if(group.isEmpty()){
   d.move(grouped.map{it.id}.toSet(),"")
   d.notice="已从文件夹移除 ${grouped.size} 个视频，本地文件已保留"
  }else{
   d.move(ids,group)
   d.notice="已转移到「$group」"
  }
  cancel()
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
    action(BloomIcons.Check,"观看标记","mark")
    action(BloomIcons.RemoveFolder,"移出文件夹","remove",grouped.isNotEmpty())
    action(BloomIcons.MoveFolder,"转移分类","move")
    action(BloomIcons.Delete,"删除","chooseDelete")
   }
  }
 }
 when(dialog){
  "mark"->PopupBox("观看标记 · ${ids.size} 项",{dialog=""}){
   fun mark(watched:Boolean){
    d.mark(ids,watched)
    d.notice=if(watched)"已标为看完" else "已标为未看完"
    cancel()
   }
   Line("标为已看完","",BloomIcons.Check){mark(true)}
   Line("标为未看完","",BloomIcons.Play){mark(false)}
   if(selection.any{reachedCompletion(it.pos,it.duration)})
    Text("标为未看完后，已播放到 95% 的视频将从头播放。",style=MaterialTheme.typography.bodySmall)
  }
  "move"->PopupBox("转移到其他分类",{dialog=""}){
   Line("新建分类","",BloomIcons.Add){dialog="create"}
   d.groups.filterNot{g->selection.all{it.group==g}}.forEach{g->Line(g,"",BloomIcons.Next){moveTo(g)}}
  }
  "create"->NewGroupDialog(d,{dialog="move"}){moveTo(it)}
  "remove"->AlertDialog(
   onDismissRequest={dialog=""},
   title={Text("从文件夹移除 ${grouped.size} 个视频？")},
   text={Text("移除后可在「未分类」和「全部视频」中找到。本地文件、播放进度和笔记都会保留。")},
   dismissButton={TextButton({dialog=""}){Text("取消")}},
   confirmButton={Button({moveTo("")}){Text("确认移除")}}
  )
  "chooseDelete"->PopupBox("删除 · ${ids.size} 项",{dialog=""}){
   Line("仅从列表移除（保留本地文件）",""){dialog="forget"}
   Line("从本地删除",""){dialog="delete"}
  }
  "forget"->AlertDialog(
   onDismissRequest={dialog=""},
   title={Text("从列表移除 ${ids.size} 个视频？")},
   text={Text("将移除列表记录和播放进度。本地文件、笔记和截图会保留。")},
   dismissButton={TextButton({dialog=""}){Text("取消")}},
   confirmButton={Button({d.deleted(ids);cancel()}){Text("确认移除")}}
  )
  "delete"->AlertDialog(
   onDismissRequest={dialog=""},
   title={Text("从本地删除 ${ids.size} 个视频？")},
   text={Column{
    selection.take(3).forEach{Text(it.title,maxLines=2,overflow=TextOverflow.Ellipsis)}
    if(ids.size>3)Text("另有 ${ids.size-3} 个视频")
    Text("将删除手机上的原文件，可能无法恢复。已保存的笔记和截图会保留。",Modifier.padding(top=14.dp),color=colors.error)
   }},
   dismissButton={TextButton({dialog=""}){Text("取消")}},
   confirmButton={Button({dialog="";d.deletion.start(selection);cancel()},colors=ButtonDefaults.buttonColors(containerColor=colors.error)){Text("删除原文件")}}
  )
 }
}
