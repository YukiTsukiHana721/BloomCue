package app.yanbo

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.roundToInt

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val thumbnailSlots=Semaphore(3)
private val thumbnails=object:android.util.LruCache<String,Bitmap>(12*1024*1024){
 override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
}

internal suspend fun thumbnail(context:android.content.Context,id:String,framed:Boolean):Bitmap?{
 val key="$framed:$id"
 return thumbnails.get(key)?:thumbnailSlots.withPermit{
  thumbnails.get(key)?:withContext(Dispatchers.IO){
   runCatching{MediaMetadataRetriever().run{
    try{
     setDataSource(context,Uri.parse(id))
     if(framed)frameAt(1000,false,720,405) else frameAt(1000,false,320,180)
    }finally{release()}
   }}.getOrNull()?.also{thumbnails.put(key,it)}
  }
 }
}

private fun MediaMetadataRetriever.frameAt(ms:Long,exact:Boolean,width:Int=384,height:Int=216):Bitmap?{
 val option=if(exact)MediaMetadataRetriever.OPTION_CLOSEST else MediaMetadataRetriever.OPTION_CLOSEST_SYNC
 return runCatching{
  if(Build.VERSION.SDK_INT>=27)getScaledFrameAtTime(ms*1000,option,width,height)
  else getFrameAtTime(ms*1000,option)?.let{frame->
   val ratio=minOf(width.toFloat()/frame.width,height.toFloat()/frame.height,1f)
   Bitmap.createScaledBitmap(frame,(frame.width*ratio).roundToInt().coerceAtLeast(1),
    (frame.height*ratio).roundToInt().coerceAtLeast(1),true).also{if(it!==frame)frame.recycle()}
  }
 }.getOrNull()
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable internal fun BoxScope.SeekPreview(id:String,position:Long,duration:Long){
 val context=LocalContext.current.applicationContext
 val target by rememberUpdatedState(position.coerceIn(0,(duration-1).coerceAtLeast(0)))
 var image by remember(id){mutableStateOf<Bitmap?>(null)}
 // A single decoder for the drag. Skip obsolete positions and refine when the thumb stops.
 LaunchedEffect(id){
  val reader=MediaMetadataRetriever()
  try{
   val ready=withContext(Dispatchers.IO){runCatching{reader.setDataSource(context,Uri.parse(id))}.isSuccess}
   if(ready)snapshotFlow{target}.transformLatest{ms->
    emit(ms to false)
    delay(135)
    emit(ms to true)
   }.conflate().collect{(ms,exact)->
    val frame=withContext(Dispatchers.IO){reader.frameAt(ms,exact)}
    if(!exact||ms==target)image=frame?:image.takeIf{exact}
   }
  }finally{withContext(NonCancellable+Dispatchers.IO){runCatching{reader.release()}}}
 }
 BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start=16.dp,end=16.dp,bottom=92.dp)){
  val width=minOf(148.dp,maxWidth,maxHeight*1.5f)
  val fraction=(position.toFloat()/duration.coerceAtLeast(1)).coerceIn(0f,1f)
  val x=(maxWidth*fraction-width/2).coerceIn(0.dp,maxWidth-width)
  val shape=RoundedCornerShape(12.dp)
  Box(Modifier.offset(x=x).width(width).clip(shape).background(Color(0xe619181e))
   .border(1.dp,Color.White.copy(.38f),shape)){
   image?.let{Image(it.asImageBitmap(),"进度预览",Modifier.fillMaxWidth().aspectRatio(16f/9f),contentScale=ContentScale.Fit)}
   Text(stamp(position),Modifier.align(Alignment.BottomCenter).padding(4.dp)
    .background(Color.Black.copy(.65f),RoundedCornerShape(7.dp)).padding(horizontal=7.dp,vertical=2.dp),
    fontSize=12.sp,color=Color.White)
  }
 }
}
