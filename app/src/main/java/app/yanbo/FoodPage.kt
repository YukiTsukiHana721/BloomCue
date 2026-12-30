package app.yanbo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalTime

private val meals=listOf("早餐","午餐","晚餐")

private val pictures=object:android.util.LruCache<Dish,ImageBitmap>(6*1024*1024){
 override fun sizeOf(key:Dish,value:ImageBitmap)=value.width*value.height*4
}

// WebP region decoders may round an odd origin down to the chroma grid. Decode
// the enclosing even rectangle first, then restore the measured tile bounds.
internal fun BitmapRegionDecoder.dishTile(dish:Dish):Bitmap{
 val (l,t,r,b)=dish.region(width,height)
 val box=Rect(l and -2,t and -2,minOf(width,(r+1) and -2),minOf(height,(b+1) and -2))
 val decoded=checkNotNull(decodeRegion(box,BitmapFactory.Options()))
 var tile:Bitmap?=null
 try{
  return Bitmap.createBitmap(decoded,l-box.left,t-box.top,r-l,b-t).also{tile=it}
 }finally{if(tile!==decoded)decoded.recycle()}
}

@Suppress("DEPRECATION")
@Composable private fun DishPicture(dish:Dish){
 val assets=LocalContext.current.assets
 // Each meal has two atlases. Decode just the current illustration off the UI thread.
 var picture by remember{mutableStateOf<Pair<Dish,ImageBitmap>?>(null)}
 LaunchedEffect(dish){
  val bitmap=pictures.get(dish)?:withContext(Dispatchers.IO){runCatching{
   assets.open("meals/${dish.sheet}.webp").use{stream->
    val decoder=if(Build.VERSION.SDK_INT>=31)BitmapRegionDecoder.newInstance(stream)
     else BitmapRegionDecoder.newInstance(stream,false)
    requireNotNull(decoder)
    try{decoder.dishTile(dish).asImageBitmap()}finally{decoder.recycle()}
   }
  }.getOrNull()?.also{pictures.put(dish,it)}}
  picture=bitmap?.let{dish to it}
 }
 Box(Modifier.fillMaxWidth().heightIn(max=280.dp).aspectRatio(1.18f),contentAlignment=Alignment.Center){
  picture?.let{(shown,it)->
   val frame=Modifier.aspectRatio(it.width.toFloat()/it.height)
   // The edge of the fish plate interlocks with the skewer illustration.
   val mask=if(shown.sheet==5&&shown.tile in 6..7)Modifier.clip(GenericShape{size,_->
    val edge=if(shown.tile==6)0f else size.width
    val offset=if(shown.tile==6)289 else 565
    fun x(at:Int)=size.width*(at-offset)/it.width
    moveTo(edge,0f)
    lineTo(x(588),0f);lineTo(x(588),size.height*.345f)
    lineTo(x(566),size.height*.42f);lineTo(x(566),size.height)
    lineTo(edge,size.height);close()
   }) else Modifier
   Image(it,shown.name,frame.then(mask),contentScale=ContentScale.Fit,
    alpha=if(MaterialTheme.colorScheme.background.luminance()<.5f).82f else 1f)
  }
 }
}

@Composable fun FoodPage(d:Library){
 var meal by rememberSaveable{mutableIntStateOf(mealIndex(LocalTime.now().hour))}
 val colors=MaterialTheme.colorScheme
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
  Heading("今日吃什么")
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   meals.forEachIndexed{i,label->
    FilterChip(meal==i,{meal=i},modifier=Modifier.weight(1f).height(46.dp),
     label={Text(label,Modifier.fillMaxWidth(),textAlign=TextAlign.Center)},
     colors=FilterChipDefaults.filterChipColors(selectedContainerColor=colors.primaryContainer,selectedLabelColor=colors.onPrimaryContainer))
   }
  }
  key(meal){
   val items=dishes[meal]
   var saved by option(d,"food-round-v1-$meal","")
   val order=remember(saved){dishOrder(items.size,saved)}
   LaunchedEffect(order){saved=order.joinToString(",")}
   val dish=items[order.first()]
   Spacer(Modifier.height(18.dp))
   Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),color=colors.surface,
    border=BorderStroke(1.dp,colors.outlineVariant.copy(alpha=.45f))){
    Column(horizontalAlignment=Alignment.CenterHorizontally){
     Box(Modifier.fillMaxWidth().background(if(colors.background.luminance()<.5f)colors.surface else Color.White).padding(horizontal=14.dp,vertical=10.dp),
      contentAlignment=Alignment.Center){
      DishPicture(dish)
     }
     Column(Modifier.fillMaxWidth().background(colors.primary.copy(alpha=.055f)).padding(vertical=18.dp),
      horizontalAlignment=Alignment.CenterHorizontally){
      Text(dish.name,fontSize=27.sp,lineHeight=35.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
      Spacer(Modifier.height(6.dp))
      Text(meals[meal]+"  ·  ${items.size} 种可选",fontSize=14.sp,color=colors.onSurfaceVariant)
     }
    }
   }
   Spacer(Modifier.height(22.dp))
   Button({saved=nextDishes(items.size,order).joinToString(",")},Modifier.fillMaxWidth().height(52.dp)){
    Icon(BloomIcons.Shuffle,null,Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Text("换一个",fontSize=16.sp)
   }
   Spacer(Modifier.height(14.dp))
  }
 }
}
