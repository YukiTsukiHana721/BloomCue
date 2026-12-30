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
  SavedOption(prefs.text(key,default)){prefs.edit().putString(key,it).apply()}
 }
 var targetDate by setting("目标日期","")
 private val journalKey="手账主题"
 internal var journal by mutableStateOf(initialJournal(prefs.text(journalKey)){style->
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
  updateIcon(style)
 }
 private fun updateIcon(style:Journal){
  viewModelScope.launch{
   try{getApplication<Application>().syncLauncherIcon(style)}
   catch(e:CancellationException){throw e}
   catch(_:RuntimeException){notice="桌面图标切换失败，下次启动时将重试"}
  }
 }
 var saying by mutableStateOf(sayings.first())
  private set
 fun refreshSaying(){
  saying=nextSaying(prefs.text("lastSaying"))
  prefs.edit().putString("lastSaying",saying.original).apply()
 }
 val resolver=app.contentResolver
 val dir=app.filesDir
 fun image(n:Note)=screenshotFile(dir,n)
 var groups by mutableStateOf(decodeRows(prefs.text("groups")){it.requiredString(0)}.distinct())
 var clips by mutableStateOf(decodeClips(prefs.text("clips")))
 var notes by mutableStateOf(decodeNotes(prefs.text("notes")))
 private var noteId=notes.maxOfOrNull{it.id}?:0L
 fun nextNoteId():Long{
  noteId=maxOf(System.currentTimeMillis(),noteId+1)
  while(notes.any{it.id==noteId})noteId++
  return noteId
 }
 var last by mutableStateOf(prefs.text("last"))
 internal val stats=app.getSharedPreferences("study",0).apply{migrateStats(prefs)}
 private var pendingSeconds=0
 internal val deletion=DeleteTransaction(this,viewModelScope)
 var busy by mutableStateOf(false)
 var today by mutableStateOf(LocalDate.now())
 var seconds by mutableLongStateOf(stats.seconds(today.toString()))
 var total by mutableLongStateOf(stats.seconds("total"))
 var notice by mutableStateOf("")
 init {
  updateIcon(journal)
  val existing=notes.filter{it.body.isEmpty()}
  viewModelScope.launch(Dispatchers.IO){existing.forEach{image(it)}}
  // A service can finish while the activity is gone. Drain once per batch or on the next launch.
  viewModelScope.launch {
   VideoDownloadService.batches.collect {
    importDownloads(app.downloadInbox())
   }
  }
 }
 private fun importDownloads(inbox:SharedPreferences){
  val batch=inbox.all
  if(batch.isEmpty())return
  val found=batch.mapNotNull { (uri,data) -> runCatching {
   val row=JSONArray(data as String)
   Clip(uri,row.requiredString(0),row.getLong(1).coerceAtLeast(0))
  }.getOrNull() }
  mergeClips(found,"")
  inbox.edit().apply { batch.keys.forEach { remove(it) } }.apply()
 }
 fun date(){
  val day=LocalDate.now()
  if(today!=day){flushStats();today=day;seconds=stats.seconds(today.toString())}
 }
 fun tick(){
  date();seconds++;total++
  if(++pendingSeconds>=30)flushStats()
 }
 override fun onCleared(){flushStats();super.onCleared()}
 fun flushStats(){
  if(pendingSeconds==0)return
  pendingSeconds=0
  stats.edit().putLong(today.toString(),seconds).putLong("total",total).apply()
 }
 private fun save(){
  prefs.edit().putString("groups",JSONArray(groups.map{listOf(it)}).toString())
   .putString("clips",JSONArray(clips.map{listOf(it.id,it.title,it.duration,it.group,it.pos,it.done,it.document)}).toString())
   .putString("last",last).apply()
 }
 internal var pendingExport:List<Note> = emptyList()
 fun exportNotes(uri:Uri?,pdf:Boolean){
  val batch=pendingExport
  pendingExport=emptyList()
  if(uri==null)return
  if(batch.isEmpty()){notice="请重新选择笔记";return}
  viewModelScope.launch{
   val ok=withContext(Dispatchers.IO){runCatching{
    requireNotNull(resolver.openOutputStream(uri,"wt")).use{out->
     if(pdf)asPdf(this@Library,batch,out) else markdown(this@Library,batch,out)
    }
   }.isSuccess}
   notice=if(ok)"导出成功" else "导出失败，请检查空间和权限"
  }
 }
 fun deleteNotes(ids:Set<Long>){
  val shots=notes.filter{it.id in ids&&it.body.isEmpty()}
  notes=notes.filterNot{it.id in ids}
  saveNotes()
  viewModelScope.launch{
   val failed=withContext(Dispatchers.IO){shots.count{!runCatching{deleteShot(dir,it)}.getOrDefault(false)}}
   if(failed>0)notice="有 $failed 张截图未能从本地删除"
  }
 }
 fun saveNotes(){
  prefs.edit().putString("notes",JSONArray(notes.map{n->
   listOf(n.id,n.clip,n.title,n.body,with(n.crop){listOf(left,top,right,bottom)},n.course,n.lesson)
  }).toString()).apply()
 }
 fun update(c:Clip){
  if(last==c.id&&c in clips)return
  clips=clips.map{if(it.id==c.id)c else it};last=c.id;save()}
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
  if(name.isBlank()||name in reservedGroups){notice="请换一个名称";return}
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
  val filter=if(android.os.Build.VERSION.SDK_INT>=29)"${MediaStore.Video.Media.IS_PENDING} = 0" else null
  requireNotNull(resolver.query(base,columns,filter,null,"date_added DESC")).use{q->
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
       // Keep the media ID for matching and the persisted document grant for reading.
       val id=if(android.os.Build.VERSION.SDK_INT>=29)
        runCatching{MediaStore.getMediaUri(ctx,u)}.getOrNull()?:u else u
       val title=resolver.query(u,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:"视频"
       val time=runCatching{MediaMetadataRetriever().run{try{setDataSource(getApplication<Application>(),u);extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()}finally{release()}}}.getOrNull()?:0
       out+=Clip(id.toString(),title,time,g,document=u.toString())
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
