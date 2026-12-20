package app.yanbo

import android.app.Application
import android.content.*
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.*
import java.time.LocalDate
import java.io.File
import kotlin.reflect.KProperty

class SavedOption(initial:String,private val write:(String)->Unit){
 private var current by mutableStateOf(initial)
 operator fun getValue(owner:Any?,property:KProperty<*>)=current
 operator fun setValue(owner:Any?,property:KProperty<*>,value:String){
  if(current!=value){
   write(value)
   current=value
  }
 }
}

data class Note(val id:Long,val clip:String,val title:String,val body:String="")
class Library(app:Application):AndroidViewModel(app){
 val prefs=app.getSharedPreferences("library",0)
 val updates=AppUpdates(app,prefs,viewModelScope)
 private val options=mutableMapOf<String,SavedOption>()
 fun setting(key:String,default:String)=options.getOrPut(key){
  SavedOption(prefs.getString(key,default)?:default){prefs.edit().putString(key,it).apply()}
 }
 var targetDate by setting("目标日期","")
 var themeName by setting("主题颜色",themePalettes.first().name)
 val palette get()=paletteFor(themeName)
 var saying by mutableStateOf(sayings.first())
  private set
 fun refreshSaying(){
  saying=nextSaying(prefs.getString("lastSaying","").orEmpty())
  prefs.edit().putString("lastSaying",saying.original).apply()
 }
 val resolver=app.contentResolver
 val dir=app.filesDir
 fun image(n:Note)=File(dir,"${n.id}.png")
 fun array(key:String)=JSONArray(prefs.getString(key,"[]")).let{a->List(a.length()){a.getJSONArray(it)}}
 var groups by mutableStateOf(array("groups").map{it.getString(0)})
 var clips by mutableStateOf(array("clips").map{Clip(it.getString(0),it.getString(1),it.getLong(2),it.getString(3),it.getLong(4),it.getBoolean(5))})
 var notes by mutableStateOf(array("notes").map{Note(it.getLong(0),it.getString(1),it.getString(2),it.getString(3))})
 var last by mutableStateOf(prefs.getString("last",""))
 var busy by mutableStateOf(false)
 var today by mutableStateOf(LocalDate.now())
 var seconds by mutableLongStateOf(prefs.getLong(today.toString(),0))
 var total by mutableLongStateOf(prefs.getLong("total",0))
 var notice by mutableStateOf("")
 init {
  // A service can finish while the activity is gone. Drain once per batch or on the next launch.
  viewModelScope.launch {
   VideoDownloadService.state.map { it?.running == true }.distinctUntilChanged().collect { active ->
    if (!active) importDownloads(app.downloadInbox())
   }
  }
 }
 private fun importDownloads(inbox:SharedPreferences){
  val batch=inbox.all
  if(batch.isEmpty())return
  val found=batch.map { (uri,data) ->
   val row=JSONArray(data as String)
   Clip(uri,row.getString(0),row.getLong(1))
  }
  mergeClips(found,"")
  inbox.edit().apply { batch.keys.forEach { remove(it) } }.apply()
 }
 fun date(){
  if(today!=LocalDate.now()){today=LocalDate.now();seconds=prefs.getLong(today.toString(),0)}
 }
 fun tick(){
  date();seconds++;total++
  prefs.edit().putLong(today.toString(),seconds).putLong("total",total).apply()
 }
 private fun save(){
  prefs.edit().putString("groups",JSONArray(groups.map{listOf(it)}).toString())
   .putString("clips",JSONArray(clips.map{listOf(it.id,it.title,it.duration,it.group,it.pos,it.done)}).toString())
   .putString("last",last).apply()
 }
 fun saveNotes(){
  prefs.edit().putString("notes",JSONArray(notes.map{listOf(it.id,it.clip,it.title,it.body)}).toString()).apply()
 }
 fun update(c:Clip){clips=clips.map{if(it.id==c.id)c else it};last=c.id;save()}
 fun move(ids:Set<String>,g:String){clips=changeGroup(clips,ids,g);save()}
 fun deleted(ids:Set<String>){
  if(ids.isEmpty())return
  clips=removeDeleted(clips,ids)
  if(clips.none{it.id==last})last=""
  save()
 }
 fun createGroup(name:String){
  if(name in groups){notice="分类已存在";return}
  groups=groups+name
  save()
 }
 fun deleteGroup(name:String){
  if(name !in groups)return
  groups=groups-name
  clips=unassignGroup(clips,name)
  save()
 }
 fun add(n:Note){notes=listOf(n)+notes.filterNot{it.id==n.id};saveNotes();notice="已保存到笔记"}
 suspend fun scanVideos():List<ScanItem> = withContext(Dispatchers.IO){
  val base=MediaStore.Video.Media.EXTERNAL_CONTENT_URI
  val columns=arrayOf("_id","_display_name","duration","bucket_display_name")
  val out=mutableListOf<ScanItem>()
  requireNotNull(resolver.query(base,columns,null,null,"date_added DESC")).use{q->
   while(q.moveToNext()){
    ensureActive()
    val uri=ContentUris.withAppendedId(base,q.getLong(0)).toString()
    out+=ScanItem(Clip(uri,q.getString(1)?:"视频",q.getLong(2)),q.getString(3).orEmpty())
   }
  }
  out.sortedWith(compareBy({it.folder},{it.clip.order}))
 }
 private fun mergeClips(found:List<Clip>,g:String):Int{
  val original=clips
  clips=mergeVideos(original,found,g)
  if(original!=clips)save()
  return clips.size-original.size
 }
 fun importSelected(found:List<Clip>,g:String){
  if(g.isNotEmpty()&&g !in groups){notice="分类已不存在，请重新选择";return}
  val added=mergeClips(found,g)
  notice=if(g.isEmpty())"新增 $added 个视频" else "已加入「$g」，共 ${found.size} 个视频"
 }
 fun importDocuments(uris:List<Uri>,g:String){
  if(busy)return
  busy=true
  viewModelScope.launch{
   try{
    val found=withContext(Dispatchers.IO){
     val out=mutableListOf<Clip>()
     for(u in uris){
      runCatching{
       resolver.takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION)
       val ctx=getApplication<Application>()
       val id=if(android.os.Build.VERSION.SDK_INT>=29&&ctx.checkSelfPermission(videoPermission)==0)
        runCatching{MediaStore.getMediaUri(ctx,u)}.getOrNull()?:u else u
       val title=resolver.query(u,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"视频"
       val time=runCatching{MediaMetadataRetriever().run{try{setDataSource(getApplication<Application>(),u);extractMetadata(9)?.toLong()}finally{release()}}}.getOrNull()?:0
       out+=Clip(id.toString(),title,time,g)
      }
     }
     out
    }
    importSelected(found,g)
    if(uris.size>found.size)notice="成功读取 ${found.size} 个，${uris.size-found.size} 个无法授权"
   }catch(e:Exception){notice="读取失败，请检查视频权限"}finally{busy=false}
  }
 }
}
val videoPermission=if(android.os.Build.VERSION.SDK_INT>=33)"android.permission.READ_MEDIA_VIDEO" else "android.permission.READ_EXTERNAL_STORAGE"
