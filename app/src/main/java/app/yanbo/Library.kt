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

data class Note(val id:Long,val clip:String,val title:String,val body:String="",val crop:CropArea=CropArea(),
 val course:String="",val lesson:String=title)
class Library(app:Application):AndroidViewModel(app){
 val prefs=app.getSharedPreferences("library",0)
 val updates=AppUpdates(app,prefs,viewModelScope)
 private val options=mutableMapOf<String,SavedOption>()
 fun setting(key:String,default:String)=options.getOrPut(key){
  SavedOption(prefs.getString(key,default)?:default){prefs.edit().putString(key,it).apply()}
 }
 var targetDate by setting("目标日期","")
 private val journalKey="手账主题"
 internal var journal by mutableStateOf(initialJournal(prefs.getString(journalKey,null)){style->
  prefs.edit().putString(journalKey,style.name).apply()
 })
  private set
 val palette get()=journal.palette
 internal var effectOverride by setting("手账特效","")
 internal val homeEffect get()=journal.effectFor(effectOverride)
 internal fun selectJournal(style:Journal){
  if(style==journal)return
  effectOverride=""
  prefs.edit().putString(journalKey,style.name).apply()
  journal=style
 }
 var saying by mutableStateOf(sayings.first())
  private set
 fun refreshSaying(){
  saying=nextSaying(prefs.getString("lastSaying","").orEmpty())
  prefs.edit().putString("lastSaying",saying.original).apply()
 }
 val resolver=app.contentResolver
 val dir=app.filesDir
 fun image(n:Note)=screenshotFile(dir,n)
 fun array(key:String)=JSONArray(prefs.getString(key,"[]")).let{a->List(a.length()){a.getJSONArray(it)}}
 var groups by mutableStateOf(array("groups").map{it.getString(0)})
 var clips by mutableStateOf(array("clips").map{Clip(it.getString(0),it.getString(1),it.getLong(2),it.getString(3),it.getLong(4),it.getBoolean(5))})
 var notes by mutableStateOf(array("notes").map{row->
  val crop=row.optJSONArray(4)?.let{v->runCatching{
   CropArea(v.getDouble(0).toFloat(),v.getDouble(1).toFloat(),v.getDouble(2).toFloat(),v.getDouble(3).toFloat())
  }.getOrNull()}?:CropArea()
  Note(row.getLong(0),row.getString(1),row.getString(2),row.getString(3),crop,row.optString(5,""),row.optString(6,row.getString(2)))
 })
 var last by mutableStateOf(prefs.getString("last",""))
 var busy by mutableStateOf(false)
 var today by mutableStateOf(LocalDate.now())
 var seconds by mutableLongStateOf(prefs.getLong(today.toString(),0))
 var total by mutableLongStateOf(prefs.getLong("total",0))
 var notice by mutableStateOf("")
 init {
  val existing=notes.filter{it.body.isEmpty()}
  viewModelScope.launch(Dispatchers.IO){existing.forEach{image(it)}}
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
  prefs.edit().putString("notes",JSONArray(notes.map{n->
   listOf(n.id,n.clip,n.title,n.body,with(n.crop){listOf(left,top,right,bottom)},n.course,n.lesson)
  }).toString()).apply()
 }
 fun update(c:Clip){clips=clips.map{if(it.id==c.id)c else it};last=c.id;save()}
 fun mark(ids:Set<String>,watched:Boolean){
  clips=clips.markWatched(ids,watched)
  save()
 }
 fun move(ids:Set<String>,g:String){clips=changeGroup(clips,ids,g);save()}
 fun deleted(ids:Set<String>){
  if(ids.isEmpty())return
  val remaining=removeDeleted(clips,ids)
  val deleted=(clips-remaining.toSet()).associateBy{it.id}
  val updated=notes.map{n->deleted[n.clip]?.let{n.copy(course=it.group)}?:n}
  if(updated!=notes){notes=updated;saveNotes()}
  clips=remaining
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
 fun add(n:Note,notify:Boolean=true){
  notes=listOf(n)+notes.filterNot{it.id==n.id}
  saveNotes()
  if(notify)notice="已保存到笔记"
 }
 fun crop(note:Note,area:CropArea){
  notes=notes.map{if(it.id==note.id)it.copy(crop=area) else it}
  saveNotes()
  notice=if(area==CropArea())"已恢复原图" else "已保存裁剪"
 }
 fun renameShot(note:Note,name:String){
  if(name.isBlank()||note.body.isNotEmpty())return
  notes=notes.map{if(it.id==note.id)it.copy(title=name.trim()) else it}
  saveNotes()
 }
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
