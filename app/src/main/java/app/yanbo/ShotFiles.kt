package app.yanbo

import java.io.File
import java.util.UUID

// Physical names stay stable across lesson moves and screenshot renames.
@Synchronized internal fun screenshotFile(root:File,n:Note):File{
 val key=UUID.nameUUIDFromBytes(n.clip.toByteArray())
 val folder=File(root,"screenshots/$key")
 val target=File(folder,"${n.id}.png")
 if(target.exists())return target
 val old=File(root,target.name)
 if(!folder.isDirectory)folder.mkdirs()
 if(old.isFile&&!old.renameTo(target))return old
 return target
}

internal fun nextShotTitle(notes:List<Note>,clip:String):String{
 val used=notes.filter{it.clip==clip&&it.body.isEmpty()}.map{it.title}.toSet()
 var next=used.size+1
 while("截图 $next" in used)next++
 return "截图 $next"
}

internal fun Note.exportPath():String{
 fun safe(name:String)=name.trim().take(60).map{if(it.isLetterOrDigit()||it=='-')it else '_'}.joinToString("").ifEmpty{"截图"}
 val key=UUID.nameUUIDFromBytes(clip.toByteArray()).toString().take(12)
 return "images/${safe(lesson)}-$key/${safe(title)}-$id.png"
}

internal fun Note.exportHeading()=if(body.isEmpty()&&title!=lesson)"$lesson · $title" else title
