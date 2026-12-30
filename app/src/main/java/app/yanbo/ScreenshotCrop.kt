package app.yanbo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun Library.screenshot(n:Note,sample:Int=1):Bitmap?{
 val original=BitmapFactory.decodeFile(image(n).path,BitmapFactory.Options().apply{inSampleSize=sample})?:return null
 if(n.crop==CropArea())return original
 val (x,y,w,h)=n.crop.pixels(original.width,original.height)
 var result:Bitmap?=null
 return try{Bitmap.createBitmap(original,x,y,w,h).also{result=it}}
 finally{if(result!==original)original.recycle()}
}

@Composable internal fun CropDialog(d:Library,n:Note,close:()->Unit){
 val full=remember(n){n.copy(crop=CropArea())}
 var bitmap by remember(full){mutableStateOf<Bitmap?>(null)}
 LaunchedEffect(full){
  bitmap=withContext(Dispatchers.IO){d.screenshot(full)}
  if(bitmap==null){d.notice="找不到原始截图";close()}
 }
 var area by remember(n){mutableStateOf(n.crop)}
 Dialog(close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
  BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xff131317)).safeDrawingPadding()){
   val wide=maxWidth>maxHeight
   if(wide)Column(Modifier.align(Alignment.CenterEnd).padding(end=12.dp).verticalScroll(rememberScrollState()),
    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
    Button({d.crop(n,area);close()},enabled=bitmap!=null){Text("保存")}
    TextButton({area=CropArea()}){Text("重置",color=Color.White)}
    TextButton(close){Text("取消",color=Color.White)}
   }else Row(Modifier.fillMaxWidth().padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
    TextButton(close){Text("取消",color=Color.White)}
    Spacer(Modifier.weight(1f))
    TextButton({area=CropArea()}){Text("重置",color=Color.White)}
    Button({d.crop(n,area);close()},enabled=bitmap!=null){Text("保存")}
   }
   val margins=if(wide)PaddingValues(end=96.dp) else PaddingValues(top=56.dp,bottom=30.dp)
   BoxWithConstraints(Modifier.fillMaxSize().padding(margins).padding(14.dp),contentAlignment=Alignment.Center){
    bitmap?.let{src->
     val ratio=src.width.toFloat()/src.height
     val width=minOf(maxWidth,maxHeight*ratio)
     val accent=MaterialTheme.colorScheme.primary
     Box(Modifier.size(width,width/ratio)){
      Image(src.asImageBitmap(),"原始截图",Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
      Canvas(Modifier.matchParentSize().pointerInput(src){
       var start=Offset.Zero
       var total=Offset.Zero
       var base=CropArea()
       detectDragGestures(onDragStart={start=it;total=Offset.Zero;base=area},onDragCancel={area=base}){event,delta->
        if(size.width<=0||size.height<=0||!start.x.isFinite()||!start.y.isFinite()||
         !delta.x.isFinite()||!delta.y.isFinite())return@detectDragGestures
        event.consume()
        total+=delta
        val w=size.width.toFloat()
        val h=size.height.toFloat()
        val hit=22.dp.toPx()
        area=base.drag(start.x/w,start.y/h,total.x/w,total.y/h,hit/w,hit/h)
       }
      }){
       val w=size.width
       val h=size.height
       val l=area.left*w
       val r=area.right*w
       val t=area.top*h
       val b=area.bottom*h
       val shade=Color.Black.copy(.62f)
       drawRect(shade,size=Size(w,t))
       drawRect(shade,Offset(0f,b),Size(w,h-b))
       drawRect(shade,Offset(0f,t),Size(l,b-t))
       drawRect(shade,Offset(r,t),Size(w-r,b-t))
       val line=Color.White.copy(.45f)
       for(i in 1..2){
        val x=l+(r-l)*i/3
        val y=t+(b-t)*i/3
        drawLine(line,Offset(l,y),Offset(r,y),1.dp.toPx())
        drawLine(line,Offset(x,t),Offset(x,b),1.dp.toPx())
       }
       drawRect(Color.Black.copy(.4f),Offset(l,t),Size(r-l,b-t),style=Stroke(3.dp.toPx()))
       drawRect(Color.White,Offset(l,t),Size(r-l,b-t),style=Stroke(1.4.dp.toPx()))
       for(x in listOf(l,r))for(y in listOf(t,b)){
        drawCircle(Color.White,6.dp.toPx(),Offset(x,y))
        drawCircle(accent,4.5.dp.toPx(),Offset(x,y))
       }
      }
     }
    }
   }
   if(!wide)Text("拖动框选  ·  拉边调整  ·  框内移动",Modifier.align(Alignment.BottomCenter).padding(bottom=10.dp),color=Color.LightGray,fontSize=12.sp)
  }
 }
}
