package app.yanbo

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.*
import androidx.compose.runtime.*

private val localDocuments=setOf(
 "com.android.externalstorage.documents",
 "com.android.providers.media.documents",
 "com.android.providers.downloads.documents"
)
private data class Target(val clip:Clip,val uri:Uri,val media:Uri?)

private fun resolveTarget(app:Application,c:Clip):Target?{
 val resolver=app.contentResolver
 val uri=Uri.parse(c.source)
 if(uri.scheme!="content")return null
 val media=uri.authority==MediaStore.AUTHORITY
 if(!media&&(uri.authority !in localDocuments||!DocumentsContract.isDocumentUri(app,uri)))return null
 // Never apply a stale selection to a renamed item or a different file type.
 if(resolver.getType(uri)?.startsWith("video/")!=true)return null
 val title=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)
  ?.use{if(it.moveToFirst())it.getString(0) else null}
 if(title!=c.title)return null
 val mapped=when{
  media->uri
  Build.VERSION.SDK_INT>=29->runCatching{MediaStore.getMediaUri(app,uri)}.getOrNull()
  else->null
 }
 return Target(c,uri,mapped)
}

private fun deleteOne(resolver:ContentResolver,target:Target):Boolean{
 val uri=if(Build.VERSION.SDK_INT==29)target.media?:target.uri else target.uri
 return if(uri.authority==MediaStore.AUTHORITY)resolver.delete(uri,null,null)==1
 else DocumentsContract.deleteDocument(resolver,uri)
}

// Split only failing batches. A rejected system dialog never triggers another request.
internal fun <T,R:Any> validBatches(items:List<T>,create:(List<T>)->R?):List<Pair<List<T>,R>>{
 if(items.isEmpty())return emptyList()
 val request=create(items)
 if(request!=null)return listOf(items to request)
 if(items.size==1)return emptyList()
 val mid=items.size/2
 return validBatches(items.subList(0,mid),create)+validBatches(items.subList(mid,items.size),create)
}

private fun liveTarget(resolver:ContentResolver,target:Target):Boolean=runCatching{
 val uri=requireNotNull(target.media)
 uri.authority==MediaStore.AUTHORITY&&resolver.getType(uri)?.startsWith("video/")==true&&
  resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)
   ?.use{it.moveToFirst()&&it.getString(0)==target.clip.title}==true
}.getOrDefault(false)

internal class DeleteTransaction(private val d:Library,private val scope:CoroutineScope){
 class Approval(val sender:IntentSender?){
  val answer=CompletableDeferred<Boolean>()
  var launched=false
 }
 var approval by mutableStateOf<Approval?>(null)
  private set
 var running by mutableStateOf(false)
  private set
 fun start(selection:List<Clip>){
  if(running||selection.isEmpty())return
  running=true
  scope.launch{
   val removed=mutableSetOf<String>()
   var stopped=false
   try{
    stopped=!deleteLocal(d,selection,removed){sender->
     val request=Approval(sender)
     approval=request
     try{request.answer.await()}finally{approval=null}
    }
   }catch(e:CancellationException){throw e}
   catch(_:Exception){stopped=true}
   finally{
    d.deleted(removed)
    val failed=selection.size-removed.size
    d.notice=when{
     failed==0->"已从本地删除 ${removed.size} 个视频"
     stopped&&removed.isEmpty()->"删除已取消或未获授权"
     else->"已删除 ${removed.size} 个，$failed 个未删除，请检查文件权限"
    }
    running=false
   }
  }
 }
}

// Called only after explicit confirmation to delete the original files.
// Android 11+ performs the actual MediaStore delete before returning RESULT_OK.
suspend fun deleteLocal(
 d:Library,selection:List<Clip>,removed:MutableSet<String>,
 approve:suspend(IntentSender?)->Boolean
):Boolean{
 val app=d.getApplication<Application>()
 val targets=withContext(Dispatchers.IO){
  selection.mapNotNull{runCatching{resolveTarget(app,it)}.getOrNull()}
 }
 val resolver=d.resolver
 if(Build.VERSION.SDK_INT>=30){
  for(batch in targets.filter{it.media!=null}.chunked(500)){
   val requests=withContext(Dispatchers.IO){
    validBatches(batch.filter{liveTarget(resolver,it)}){part->
     runCatching{MediaStore.createDeleteRequest(resolver,part.mapNotNull{it.media}.distinct()).intentSender}.getOrNull()
    }
   }
   for((part,sender) in requests){
    if(!approve(sender))return false
    removed.addAll(part.map{it.clip.id})
   }
  }
 }else if(Build.VERSION.SDK_INT<=28&&targets.any{it.media!=null}&&
          app.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
  if(!approve(null))return false
 }
 for(target in targets){
  if(Build.VERSION.SDK_INT>=30&&target.media!=null)continue
  val result=withContext(Dispatchers.IO){runCatching{deleteOne(resolver,target)}}
  val error=result.exceptionOrNull()
  if(Build.VERSION.SDK_INT==29&&error is RecoverableSecurityException){
   if(!approve(error.userAction.actionIntent.intentSender))return false
   if(withContext(Dispatchers.IO){runCatching{deleteOne(resolver,target)}.getOrDefault(false)})removed+=target.clip.id
  }else if(result.getOrDefault(false))removed+=target.clip.id
 }
 return true
}
