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
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.geometry.Offset
import androidx.core.view.*
import android.content.pm.ActivityInfo
import android.view.*
import android.graphics.Bitmap
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.compose.ui.draw.clipToBounds
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.*
import androidx.compose.ui.Alignment
import kotlin.math.*

@androidx.annotation.OptIn(UnstableApi::class)
@Composable fun Player(d:Library,c:Clip,active:Boolean,open:(String)->Unit,exit:()->Unit){
 val a=LocalContext.current as MainActivity
 val p=remember{ExoPlayer.Builder(a).build()}
 val view=remember{a.layoutInflater.inflate(R.layout.video,null) as PlayerView}
 val window=a.window
 var independent by option(d,"独立倍速","开")
 var speed by option(d,if(independent=="开")"倍速:"+c.group else "倍速","1.0")
 var hold by option(d,"长按","2.0")
 var skip by option(d,"快进","10")
 var rewind by option(d,"回退","3")
 var resume by option(d,"续播","开")
 var auto by option(d,"连播","开")
 var fit by option(d,"比例","适应")
 var panel by remember{mutableStateOf("")}
 var controls by remember{mutableStateOf(true)}
 var locked by remember{mutableStateOf(false)}
 var fast by remember{mutableStateOf(false)}
 var running by remember{mutableStateOf(false)}
 var pos by remember{mutableLongStateOf(c.pos)}
 var len by remember{mutableLongStateOf(c.duration)}
 var drag by remember{mutableStateOf<Long?>(null)}
 var scale by remember{mutableFloatStateOf(1f)}
 var pan by remember{mutableStateOf(Offset.Zero)}
 var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 val list=remember{d.clips.filter{it.group==c.group}.sortedBy{natural(it.title)}}
 val following=list.getOrNull(list.indexOfFirst{it.id==c.id}+1)
 fun persist(){
  if(p.duration>0)d.update(c.copy(duration=p.duration,pos=p.currentPosition,done=p.playbackState==androidx.media3.common.Player.STATE_ENDED||p.currentPosition>=p.duration-500))
 }
 fun toggle(){
  if(p.playWhenReady&&p.playbackState!=androidx.media3.common.Player.STATE_ENDED)p.pause()
  else{p.seekTo(if(p.playbackState==androidx.media3.common.Player.STATE_ENDED)0 else (p.currentPosition-rewind.toLong()*1000).coerceAtLeast(0));p.play()}
 }
 fun bitmap()=(view.videoSurfaceView as? TextureView)?.bitmap
 fun shot(){
  val b=bitmap()?:return
  val n=Note(System.currentTimeMillis(),c.id,c.title)
  scope.launch{
   val ok=withContext(Dispatchers.IO){runCatching{d.image(n).outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}}.getOrDefault(false)}
   if(ok)d.add(n) else d.notice="截图保存失败"
  }
 }
 BackHandler{if(panel!="")panel="" else if(locked)locked=false else exit()}
 DisposableEffect(Unit){
  val bars=WindowCompat.getInsetsController(window,window.decorView)
  bars.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
  bars.hide(WindowInsetsCompat.Type.systemBars())
  a.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
  val brightness=window.attributes.screenBrightness
  view.player=p
  p.addListener(object:androidx.media3.common.Player.Listener{
   override fun onPlayerError(e:PlaybackException){error="无法播放 · "+e.errorCodeName+"\n请检查文件授权或视频编码"}
   override fun onIsPlayingChanged(value:Boolean){running=value;view.keepScreenOn=value}
  })
  p.setMediaItem(MediaItem.fromUri(Uri.parse(c.id)),if(resume=="开"&&!c.done)c.pos else 0)
  p.prepare();p.playWhenReady=active
  onDispose{
   persist();view.player=null;p.release()
   window.attributes=window.attributes.apply{screenBrightness=brightness}
   bars.show(WindowInsetsCompat.Type.systemBars())
  }
 }
 LaunchedEffect(active){if(!active){p.pause();persist()}}
 LaunchedEffect(speed,fast){p.setPlaybackSpeed((if(fast)hold else speed).toFloat())}
 LaunchedEffect(controls,running,panel,drag){if(running&&panel==""&&drag==null){delay(3000);controls=false}}
 LaunchedEffect(Unit){
  var elapsed=0L
  var t=android.os.SystemClock.elapsedRealtime()
  var lastSave=t
  while(true){
   delay(200)
   val now=android.os.SystemClock.elapsedRealtime()
   if(p.isPlaying&&active)elapsed+=(now-t).coerceAtMost(500)
   t=now
   if(elapsed>=1000){d.tick();elapsed-=1000}
   pos=p.currentPosition
   if(p.duration>0)len=p.duration
   if(now-lastSave>=5000){persist();lastSave=now}
   if(p.playbackState==androidx.media3.common.Player.STATE_ENDED){
    controls=true
    if(auto=="开"&&following!=null&&active){open(following.id);break}
   }
  }
 }
 val white=Color.White
 MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xffb6ebc6))){
 Row(Modifier.fillMaxSize().background(Color.Black)){
 Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()){
  AndroidView({view},Modifier.fillMaxSize().graphicsLayer{scaleX=scale;scaleY=scale;translationX=pan.x;translationY=pan.y}){
   it.resizeMode=when(fit){"铺满"->AspectRatioFrameLayout.RESIZE_MODE_ZOOM;"拉伸"->AspectRatioFrameLayout.RESIZE_MODE_FILL;else->AspectRatioFrameLayout.RESIZE_MODE_FIT}
  }
  Box(Modifier.fillMaxSize().pointerInput(locked,skip,panel){
   detectTapGestures(onTap={if(panel!="")panel="" else controls=!controls},onDoubleTap={
    if(!locked)when{
     scale>1->{scale=1f;pan=Offset.Zero}
     it.x<size.width*.33f->p.seekBackBy(-skip.toLong()*1000)
     it.x>size.width*.67f->p.seekBackBy(skip.toLong()*1000)
     else->toggle()
    }
   },onLongPress={if(!locked)fast=true},onPress={try{tryAwaitRelease()}finally{fast=false}})
  }.pointerInput(locked){
   if(!locked)detectTransformGestures{_,delta,z,_->
    scale=(scale*z).coerceIn(1f,4f)
    val w=size.width*(scale-1)/2;val h=size.height*(scale-1)/2
    pan=Offset((pan.x+delta.x).coerceIn(-w,w),(pan.y+delta.y).coerceIn(-h,h))
   }
  })
  if(error!="")Text(error,Modifier.align(Alignment.Center),color=white)
  if(fast)Text(hold+"× 快进",Modifier.align(Alignment.TopCenter).background(Color.Black.copy(.6f)),color=white)
  if(controls&&panel=="")CompositionLocalProvider(LocalContentColor provides white){
   IconButton({locked=!locked},Modifier.align(Alignment.CenterStart).padding(start=12.dp).background(Color.Black.copy(.38f),RoundedCornerShape(30.dp))){Icon(if(locked)Icons.Rounded.Lock else Icons.Rounded.LockOpen,"锁定")}
   if(!locked){
    Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.8f),Color.Transparent))).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
     IconButton(exit){Icon(Icons.Rounded.ArrowBack,"退出播放")}
     Text(c.title,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
     IconButton({panel="播放设置"}){Icon(Icons.Rounded.MoreVert,"播放设置")}
    }
    Column(Modifier.align(Alignment.CenterEnd).padding(end=12.dp).background(Color.Black.copy(.4f),RoundedCornerShape(22.dp))){
     if(enabled(d))TextButton({panel="AI 伴学"}){Text("AI",color=white)}
     IconButton({shot()}){Icon(Icons.Rounded.PhotoCamera,"截图")}
    }
    Column(Modifier.align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(.86f)))).padding(horizontal=16.dp)){
     Slider((drag?:pos).toFloat().coerceIn(0f,len.coerceAtLeast(1).toFloat()),{drag=it.toLong()},valueRange=0f..len.coerceAtLeast(1).toFloat(),onValueChangeFinished={drag?.let{p.seekTo(it);pos=it};drag=null})
     Row(verticalAlignment=Alignment.CenterVertically){
      IconButton({toggle()}){Icon(if(running)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,"播放或暂停")}
      IconButton({following?.let{open(it.id)}},enabled=following!=null){Icon(Icons.Rounded.SkipNext,"下一集")}
      Text(stamp(drag?:pos)+" / "+stamp(len),Modifier.weight(1f),fontSize=13.sp)
      TextButton({panel="播放倍速"}){Text(speed+"×",color=white)}
      TextButton({panel="选集"}){Text("选集",color=white)}
      IconButton({a.requestedOrientation=if(a.resources.configuration.orientation==2)1 else 6}){Icon(Icons.Rounded.ScreenRotation,"旋转")}
     }
    }
   }
  }
 }
 if(panel!="")Surface(Modifier.fillMaxHeight().fillMaxWidth(.42f)){
  Column(Modifier.padding(horizontal=14.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text(panel,Modifier.weight(1f),fontWeight=FontWeight.Bold)
    IconButton({panel=""}){Icon(Icons.Rounded.Close,"关闭")}
   }
   when(panel){
    "选集"->LazyColumn{items(list){v->Line(v.title,if(v.id==c.id)"正在播放" else ""){panel="";open(v.id)}}}
    "AI 伴学"->Assistant(d,c,p.currentPosition){bitmap()}
    "播放倍速"->Column(Modifier.verticalScroll(rememberScrollState())){
     Slider(speed.toFloat(),{speed=((it*20).roundToInt()/20f).toString()},valueRange=.25f..4f)
     Text("当前 "+speed+"×")
     listOf("0.5","1.0","1.25","1.5","1.75","2.0","2.5","3.0","4.0").forEach{v->Line(v+"×",""){speed=v;panel=""}}
    }
    else->Column(Modifier.verticalScroll(rememberScrollState())){
     Line("播放倍速",speed+"×"){panel="播放倍速"}
     Line("长按加速",hold+"×"){hold=next(hold,listOf("1.5","2.0","2.5","3.0","4.0"))}
     Line("双击快进快退",skip+" 秒"){skip=next(skip,listOf("5","10","15","30","60"))}
     Line("恢复回退",rewind+" 秒"){rewind=next(rewind,listOf("0","3","5","10"))}
     Line("画面比例",fit){fit=next(fit,listOf("适应","铺满","拉伸"))}
     Line("自动连播",auto){auto=flip(auto)}
     Line("断点续播",resume){resume=flip(resume)}
     Line("独立倍速记忆",independent){independent=flip(independent)}
     listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_TEXT).forEach{type->
      if(type==C.TRACK_TYPE_TEXT)Line("关闭字幕",""){p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(type,true).build()}
      p.currentTracks.groups.filter{it.type==type}.forEach{g->repeat(g.length){i->
       val f=g.getTrackFormat(i)
       Line((if(type==C.TRACK_TYPE_AUDIO)"音轨 " else "字幕 ")+(f.label?:f.language?:i.toString()),if(g.isTrackSelected(i))"✓" else ""){
        p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(type,false).setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup,i)).build();panel=""
       }
      }}
     }
    }
   }
  }
 }
 }
 }
}
fun ExoPlayer.seekBackBy(delta:Long)=seekTo((currentPosition+delta).coerceAtLeast(0))
