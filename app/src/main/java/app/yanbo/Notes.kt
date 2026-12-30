package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.*
import android.net.Uri
import kotlinx.coroutines.*
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.*
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import java.io.OutputStream
import java.util.zip.*
import androidx.compose.ui.window.DialogProperties

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Notes(d:Library){
 val exportName=LocalContext.current.getString(R.string.app_name)+" 笔记"
 var selected by remember{mutableStateOf(emptySet<Long>())}
 var current by remember{mutableStateOf<Note?>(null)}
 var cropping by remember{mutableStateOf<Note?>(null)}
 var renaming by remember{mutableStateOf<Note?>(null)}
 var courseVideo by remember{mutableStateOf<String?>(null)}
 var filter by remember{mutableStateOf("全部")}
 var confirm by remember{mutableStateOf(false)}
 val pdf=rememberLauncherForActivityResult(CreateDocument("application/pdf")){d.exportNotes(it,true)}
 val md=rememberLauncherForActivityResult(CreateDocument("application/zip")){d.exportNotes(it,false)}
 val clips=remember(d.clips){d.clips.associateBy{it.id}}
 val screenshots=remember(d.notes,clips){
  d.notes.filter{it.body.isEmpty()}.groupBy{(clips[it.clip]?.group?:it.course).ifEmpty{"未分类"}}
   .mapValues{(_,notes)->notes.groupBy{it.clip}.values.sortedBy{natural(clips[it.first().clip]?.title?:it.first().lesson)}}
 }
 fun openVideo(id:String?){courseVideo=id;selected=emptySet()}
 BackHandler(courseVideo!=null){openVideo(null)}
 Heading("笔记")
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
  listOf("全部","AI 笔记","截图").forEach{v->FilterChip(filter==v,{filter=v;openVideo(null)},{Text(v)})}
 }
 val overview=filter=="截图"&&courseVideo==null
 val list=when(filter){
  "截图"->d.notes.filter{it.body.isEmpty()&&(overview||it.clip==courseVideo)}
  "AI 笔记"->d.notes.filter{it.body.isNotEmpty()}
  else->d.notes
 }
 if(courseVideo!=null){
  Row(verticalAlignment=Alignment.CenterVertically){
   IconButton({openVideo(null)}){Icon(BloomIcons.Back,"返回课程")}
   Text(clips[courseVideo]?.title?:list.firstOrNull()?.lesson.orEmpty(),maxLines=1,overflow=TextOverflow.Ellipsis)
  }
 }
 if(list.isEmpty())Text("播放时点相机截图，或保存 AI 回答。",Modifier.padding(vertical=24.dp))
 if(list.isNotEmpty())Row{
  TextButton({selected=if(selected.size==list.size)emptySet() else list.map{it.id}.toSet()}){Text(if(selected.size==list.size)"取消" else "全选")}
  if(selected.isNotEmpty()){
   TextButton({d.pendingExport=list.filter{it.id in selected}.reversed();pdf.launch("$exportName.pdf")}){Text("PDF")}
   TextButton({d.pendingExport=list.filter{it.id in selected}.reversed();md.launch("$exportName.zip")}){Text("Markdown")}
   IconButton({confirm=true}){Icon(BloomIcons.Delete,"删除")}
  }
 }
 if(overview)LazyColumn{
  screenshots.forEach{(course,lessons)->
   item{Text(course,Modifier.padding(vertical=10.dp),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)}
   items(lessons,key={it.first().clip}){shots->
    val recent=shots.first()
    val ids=shots.map{it.id}.toSet()
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp).clip(RoundedCornerShape(16.dp))
     .background(MaterialTheme.colorScheme.surface).clickable{openVideo(recent.clip)}
     .padding(start=12.dp,end=4.dp,top=10.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(46.dp).background(MaterialTheme.colorScheme.primaryContainer,RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){
      Icon(BloomIcons.Folder,"截图文件夹",tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(26.dp))
     }
     Column(Modifier.weight(1f).padding(start=12.dp)){
      Text(clips[recent.clip]?.title?:recent.lesson,maxLines=2,overflow=TextOverflow.Ellipsis)
      Text("${shots.size} 张截图",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
     }
     Checkbox(selected.containsAll(ids),{selected=if(it)selected+ids else selected-ids})
    }
   }
  }
 }else LazyColumn{items(list,key={it.id}){n->
  Row(Modifier.fillMaxWidth().combinedClickable(onClick={current=n},
    onLongClickLabel="重命名截图",onLongClick=if(n.body.isEmpty()){{renaming=n}}else null)
    .padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    val label=if(courseVideo!=null)n.title else (clips[n.clip]?.group?:n.course).ifEmpty{"未分类"}+"  /  "+n.exportHeading()
    Text(label,maxLines=2,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Medium)
    if(n.body=="")Photo(d,n,Modifier.fillMaxWidth().height(130.dp),4) else Text(n.body,maxLines=3,overflow=TextOverflow.Ellipsis)
   }
   Checkbox(n.id in selected,{selected=if(it)selected+n.id else selected-n.id})
  }
 }}
 current?.let{n->
  if(n.body=="")Dialog({current=null},properties=DialogProperties(usePlatformDefaultWidth=false)){
   Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).safeDrawingPadding()){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     IconButton({current=null}){Icon(BloomIcons.Close,"关闭",tint=androidx.compose.ui.graphics.Color.White)}
     Text(n.title,Modifier.weight(1f),color=androidx.compose.ui.graphics.Color.White,maxLines=1,overflow=TextOverflow.Ellipsis)
     TextButton({current=null;renaming=n}){Text("重命名",color=androidx.compose.ui.graphics.Color.White)}
     TextButton({current=null;cropping=n}){Text("裁剪",color=androidx.compose.ui.graphics.Color.White)}
    }
    Photo(d,n,Modifier.weight(1f).fillMaxWidth().clickable{current=null},1)
   }
  }else PopupBox("编辑笔记",{current=null}){
   var title by remember{mutableStateOf(n.title)}
   var body by remember{mutableStateOf(n.body)}
   OutlinedTextField(title,{title=it})
   OutlinedTextField(body,{body=it})
   Button({d.add(n.copy(title=title,body=body));current=null},enabled=body.isNotBlank()){Text("保存")}
  }
 }
 cropping?.let{n->CropDialog(d,n){cropping=null}}
 renaming?.let{n->
  var name by remember(n){mutableStateOf(TextFieldValue(n.title,TextRange(0,n.title.length)))}
  val trimmed=name.text.trim()
  val duplicate=d.notes.any{it.clip==n.clip&&it.id!=n.id&&it.body.isEmpty()&&it.title==trimmed}
  AlertDialog(onDismissRequest={renaming=null},title={Text("重命名截图")},
   text={OutlinedTextField(value=name,onValueChange={if(it.text.length<=80)name=it},singleLine=true,
    label={Text("截图名称")},isError=duplicate,supportingText={if(duplicate)Text("本节课已有同名截图")})},
   dismissButton={TextButton({renaming=null}){Text("取消")}},
   confirmButton={Button({d.renameShot(n,trimmed);renaming=null},enabled=trimmed.isNotEmpty()&&!duplicate){Text("保存")}})
 }
 if(confirm)PopupBox("删除所选 ${selected.size} 条笔记？",{confirm=false}){
  Button({d.deleteNotes(selected);selected=emptySet();confirm=false}){Text("确认删除")}
 }
}
@Composable fun Photo(d:Library,n:Note,modifier:Modifier,sample:Int){
 var bmp by remember(n,sample){mutableStateOf<Bitmap?>(null)}
 LaunchedEffect(n,sample){bmp=withContext(Dispatchers.IO){d.screenshot(n,sample)}}
 bmp?.let{Image(it.asImageBitmap(),n.title,modifier,contentScale=ContentScale.Fit)}
}
internal fun uniquePath(path:String,used:MutableSet<String>):String{
 var candidate=path
 var suffix=1
 while(!used.add(candidate))candidate=path.removeSuffix(".png")+"-${++suffix}.png"
 return candidate
}

private fun ZipOutputStream.writeImage(d:Library,n:Note,path:String):Boolean{
 if(n.crop==CropArea()){
  val input=runCatching{d.image(n).inputStream()}.getOrNull()?:return false
  input.use{
   putNextEntry(ZipEntry(path))
   it.copyTo(this)
   closeEntry()
  }
 }else{
  val image=runCatching{d.screenshot(n)}.getOrNull()?:return false
  try{
   putNextEntry(ZipEntry(path))
   check(image.compress(Bitmap.CompressFormat.PNG,100,this))
   closeEntry()
  }finally{image.recycle()}
 }
 return true
}

fun markdown(d:Library,notes:List<Note>,out:OutputStream){
 ZipOutputStream(out,Charsets.UTF_8).use{z->
  val text=StringBuilder()
  val used=mutableSetOf<String>()
  notes.forEach{n->
   text.append("## ${n.exportHeading()}\n\n")
   if(n.body.isEmpty()){
    val path=uniquePath(n.exportPath(),used)
    text.append(if(z.writeImage(d,n,path))"![截图]($path)\n\n" else "（截图缺失）\n\n")
   }else text.append(n.body+"\n\n")
  }
  z.putNextEntry(ZipEntry("notes.md"))
  z.write(text.toString().toByteArray(Charsets.UTF_8))
  z.closeEntry()
 }
}

internal fun pdfSample(width:Int,height:Int):Int{
 var sample=1
 while(width.toLong()>1060L*sample||height.toLong()>1556L*sample)sample*=2
 return sample
}

internal fun pageEnd(start:Int,count:Int,relativeBottom:(Int)->Int):Int{
 var line=start
 while(line<count&&(line==start||relativeBottom(line)<=770))line++
 return line
}

private fun Library.pdfImage(n:Note):Bitmap?=runCatching{
 val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 BitmapFactory.decodeFile(image(n).path,bounds)
 if(bounds.outWidth<=0||bounds.outHeight<=0)null
 else screenshot(n,pdfSample(bounds.outWidth,bounds.outHeight))
}.getOrNull()

fun asPdf(d:Library,notes:List<Note>,out:OutputStream){
 val pdf=PdfDocument()
 try{
  var page=0
  fun newPage()=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,++page).create())
  val paint=TextPaint(1).apply{textSize=14f}
  notes.forEach{n->
   val text=n.exportHeading()+"\n\n"+n.body
   val layout=StaticLayout.Builder.obtain(text,0,text.length,paint,530).setLineSpacing(4f,1f).build()
   var line=0
   while(line<layout.lineCount){
    var pg=newPage()
    try{
     val cv=pg.canvas
     val y=layout.getLineTop(line)
     line=pageEnd(line,layout.lineCount){layout.getLineBottom(it)-y}
     val used=(layout.getLineTop(line)-y).coerceIn(0,770)
     cv.save()
     cv.translate(32f,32f)
     cv.clipRect(0,0,530,used)
     cv.translate(0f,-y.toFloat())
     layout.draw(cv)
     cv.restore()
     if(line==layout.lineCount&&n.body.isEmpty()){
      val b=d.pdfImage(n)
      try{
       var top=32f+used
       val height=if(b==null)24f else minOf(778f,530f*b.height/b.width)
       if(top+height>810f){
        pdf.finishPage(pg)
        pg=newPage()
        top=32f
       }
       if(b==null)pg.canvas.drawText("（截图缺失）",32f,top+16f,paint)
       else pg.canvas.drawBitmap(b,null,RectF(32f,top,32f+height*b.width/b.height,top+height),null)
      }finally{b?.recycle()}
     }
    }finally{pdf.finishPage(pg)}
   }
  }
  pdf.writeTo(out)
 }finally{pdf.close()}
}
