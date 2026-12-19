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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val localDocuments=setOf(
 "com.android.externalstorage.documents",
 "com.android.providers.media.documents",
 "com.android.providers.downloads.documents"
)
private data class Target(val clip:Clip,val uri:Uri,val media:Uri?)

private fun resolveTarget(app:Application,c:Clip):Target?{
 val resolver=app.contentResolver
 val uri=Uri.parse(c.id)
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
  Build.VERSION.SDK_INT>=30->runCatching{MediaStore.getMediaUri(app,uri)}.getOrNull()
  else->null
 }
 return Target(c,uri,mapped)
}

private fun deleteOne(resolver:ContentResolver,target:Target):Boolean{
 val uri=target.uri
 return if(uri.authority==MediaStore.AUTHORITY)resolver.delete(uri,null,null)==1
 else DocumentsContract.deleteDocument(resolver,uri)
}

// Called only after the separate, destructive confirmation in All Videos.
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
   val sender=withContext(Dispatchers.IO){
    runCatching{MediaStore.createDeleteRequest(resolver,batch.mapNotNull{it.media}.distinct()).intentSender}.getOrNull()
   }
   if(sender==null)continue
   if(!approve(sender))return false
   removed.addAll(batch.map{it.clip.id})
  }
 }else if(Build.VERSION.SDK_INT<=28&&targets.any{it.media!=null}&&
          app.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=0){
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
