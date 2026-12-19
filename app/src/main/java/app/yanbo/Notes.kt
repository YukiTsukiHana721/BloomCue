package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

@Composable fun Notes(d:Library){
 val exportName=LocalContext.current.getString(R.string.app_name)+" 笔记"
 var selected by remember{mutableStateOf(emptySet<Long>())}
 var current by remember{mutableStateOf<Note?>(null)}
 var filter by remember{mutableStateOf("全部")}
 var confirm by remember{mutableStateOf(false)}
 var export by remember{mutableStateOf(listOf<Note>())}
 val scope=rememberCoroutineScope()
 fun save(uri:Uri?,pdf:Boolean){
  if(uri==null)return
  scope.launch{
   val ok=withContext(Dispatchers.IO){runCatching{
    requireNotNull(d.resolver.openOutputStream(uri)).use{out->if(pdf)asPdf(d,export,out) else markdown(d,export,out)}
   }.isSuccess}
   d.notice=if(ok)"导出成功" else "导出失败，请检查空间和权限"
  }
 }
 val pdf=rememberLauncherForActivityResult(CreateDocument("application/pdf")){save(it,true)}
 val md=rememberLauncherForActivityResult(CreateDocument("application/zip")){save(it,false)}
 Heading("笔记")
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
  listOf("全部","AI 笔记","截图").forEach{v->FilterChip(filter==v,{filter=v;selected=emptySet()},{Text(v)})}
 }
 val list=d.notes.filter{filter=="全部"||(filter=="截图")==it.body.isEmpty()}
 if(list.isEmpty())Text("播放时点相机截图，或保存 AI 回答。",Modifier.padding(vertical=24.dp))
 if(list.isNotEmpty())Row{
  TextButton({selected=if(selected.size==list.size)emptySet() else list.map{it.id}.toSet()}){Text(if(selected.size==list.size)"取消" else "全选")}
  if(selected.isNotEmpty()){
   TextButton({export=list.filter{it.id in selected}.reversed();pdf.launch("$exportName.pdf")}){Text("PDF")}
   TextButton({export=list.filter{it.id in selected}.reversed();md.launch("$exportName.zip")}){Text("Markdown")}
   IconButton({confirm=true}){Icon(Icons.Rounded.Delete,"删除")}
  }
 }
 LazyColumn{items(list,key={it.id}){n->
  Row(Modifier.fillMaxWidth().clickable{current=n}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){
    val clip=d.clips.find{it.id==n.clip}
    Text(clip?.group?.ifEmpty{"未分类"}.orEmpty()+"  /  "+n.title,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Medium)
    if(n.body=="")Photo(d,n,Modifier.fillMaxWidth().height(130.dp),4) else Text(n.body,maxLines=3,overflow=TextOverflow.Ellipsis)
   }
   Checkbox(n.id in selected,{selected=if(it)selected+n.id else selected-n.id})
  }
 }}
 current?.let{n->
  if(n.body=="")Dialog({current=null},properties=DialogProperties(usePlatformDefaultWidth=false)){
   Photo(d,n,Modifier.fillMaxSize().clickable{current=null},1)
  }else PopupBox("编辑笔记",{current=null}){
   var title by remember{mutableStateOf(n.title)}
   var body by remember{mutableStateOf(n.body)}
   OutlinedTextField(title,{title=it})
   OutlinedTextField(body,{body=it})
   Button({d.add(n.copy(title=title,body=body));current=null},enabled=body.isNotBlank()){Text("保存")}
  }
 }
 if(confirm)PopupBox("删除所选 ${selected.size} 条笔记？",{confirm=false}){
  Button({d.notes.filter{it.id in selected&&it.body==""}.forEach{d.image(it).delete()};d.notes=d.notes.filterNot{it.id in selected};d.save();selected=emptySet();confirm=false}){Text("确认删除")}
 }
}
@Composable fun Photo(d:Library,n:Note,m:Modifier,sample:Int){
 val bmp by produceState<Bitmap?>(null,n){value=withContext(Dispatchers.IO){BitmapFactory.decodeFile(d.image(n).path,BitmapFactory.Options().apply{inSampleSize=sample})}}
 bmp?.let{Image(it.asImageBitmap(),n.title,m,contentScale=ContentScale.Fit)}
}
fun markdown(d:Library,notes:List<Note>,out:OutputStream){
 ZipOutputStream(out).use{z->
  val text=StringBuilder()
  notes.forEachIndexed{i,n->
   text.append("## ${n.title}\n\n")
   if(n.body.isEmpty()){
    z.putNextEntry(ZipEntry("images/$i.png"));d.image(n).inputStream().use{it.copyTo(z)};z.closeEntry()
    text.append("![截图](images/$i.png)\n\n")
   }else text.append(n.body+"\n\n")
  }
  z.putNextEntry(ZipEntry("notes.md"));z.write(text.toString().toByteArray());z.closeEntry()
 }
}
fun asPdf(d:Library,notes:List<Note>,out:OutputStream){
 val pdf=PdfDocument();try{
  var page=0
  val paint=TextPaint(1).apply{textSize=14f}
  notes.forEach{n->
   val text=n.title+"\n\n"+n.body
   val layout=StaticLayout.Builder.obtain(text,0,text.length,paint,530).setLineSpacing(4f,1f).build()
   var line=0
   while(line<layout.lineCount){
    val pg=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,++page).create())
    val cv=pg.canvas
    val y=layout.getLineTop(line)
    while(line<layout.lineCount&&layout.getLineBottom(line)-y<770)line++
    cv.save();cv.translate(32f,32f);cv.clipRect(0,0,530,layout.getLineTop(line)-y);cv.translate(0f,-y.toFloat());layout.draw(cv);cv.restore()
    if(n.body.isEmpty()){
     val b=BitmapFactory.decodeFile(d.image(n).path)
     val r=minOf(530f/b.width,700f/b.height)
     cv.drawBitmap(b,null,RectF(32f,100f,32+b.width*r,100+b.height*r),null)
     b.recycle()
    }
    pdf.finishPage(pg)
   }
  }
  pdf.writeTo(out)
 }finally{pdf.close()}
}
