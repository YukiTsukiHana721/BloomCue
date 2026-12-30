package app.yanbo

import android.text.format.Formatter
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

fun openLink(context:Context,url:String){
 try{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
 catch(_:Exception){Toast.makeText(context,"无法打开链接，请检查浏览器",Toast.LENGTH_SHORT).show()}
}

@Composable fun UpdateControls(updates:AppUpdates){
 Row(Modifier.fillMaxWidth().toggleable(updates.automatic,role=Role.Switch,onValueChange=updates::enable)
  .padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
  Column(Modifier.weight(1f).padding(end=12.dp)){
   Text("自动更新")
   Text("每天打开时检查，非计费网络下自动下载，安装前确认",style=MaterialTheme.typography.bodySmall,
    color=MaterialTheme.colorScheme.onSurfaceVariant)
  }
  Switch(updates.automatic,onCheckedChange=null)
 }
 Line("检查更新",updates.status,if(updates.status.isEmpty())BloomIcons.Next else null){updates.checkNow()}
}

private fun install(context:Context,apk:File){
 try{
  if(!context.packageManager.canRequestPackageInstalls()){
   Toast.makeText(context,"允许安装后，请返回并再次点击安装",Toast.LENGTH_LONG).show()
   context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+context.packageName)))
   return
  }
  val uri=FileProvider.getUriForFile(context,context.packageName+".updates",apk)
  context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
 }catch(_:Exception){
  Toast.makeText(context,"无法打开安装程序，请前往发布页下载",Toast.LENGTH_LONG).show()
 }
}

@Composable fun UpdateDialog(updates:AppUpdates){
 val release=updates.available?:return
 val context=LocalContext.current
 val apk=updates.installer
 AlertDialog(onDismissRequest=updates::dismiss,
  title={Text("发现新版本 "+release.version)},
  text={
   Column{
    Text("BloomCue  ·  "+Formatter.formatShortFileSize(context,release.bytes))
    Text(updates.status)
    TextButton({openLink(context,"$REPO_URL/releases/tag/"+release.tag)}){Text("查看发布说明")}
   }
  },
  confirmButton={
   TextButton({if(apk==null)updates.download() else updates.installVerified{install(context,it)}},enabled=!updates.busy){
    Text(if(apk==null)"下载更新" else "安装更新")
   }
  },
  dismissButton={TextButton(updates::dismiss){Text(if(updates.busy)"取消" else "稍后")}}
 )
}
