package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import android.os.SystemClock
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.*
import android.net.Uri
import kotlinx.coroutines.*
import androidx.lifecycle.viewModelScope
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.geometry.Offset
import androidx.core.view.*
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.*
import android.graphics.Bitmap
import androidx.media3.common.*
import androidx.media3.common.Player as MediaPlayer
import androidx.media3.common.util.UnstableApi
import androidx.compose.ui.draw.clipToBounds
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.*
import androidx.compose.ui.Alignment
import kotlin.math.*

private suspend fun PointerInputScope.lockedDoubleTap(radius:Float,toggle:()->Unit){
 var previousUp:Long?=null
 var previousPoint=Offset.Zero
 awaitEachGesture{
  val down=awaitFirstDown()
  val interval=previousUp?.let{down.uptimeMillis-it}
  previousUp=null
  // Without the unlocked pan detector, reject drags and extra fingers here.
  if(currentEvent.changes.size!=1)return@awaitEachGesture
  while(true){
   val change=awaitPointerEvent().changes.singleOrNull()?:return@awaitEachGesture
   if(change.id!=down.id||change.isConsumed||
    change.uptimeMillis-down.uptimeMillis>=viewConfiguration.longPressTimeoutMillis||
    (change.position-down.position).getDistance()>viewConfiguration.touchSlop)return@awaitEachGesture
   if(!change.pressed){
    if(interval!=null&&interval in viewConfiguration.doubleTapMinTimeMillis..viewConfiguration.doubleTapTimeoutMillis&&
      (down.position-previousPoint).getDistance()<=radius){
     toggle()
    }else{
     previousUp=change.uptimeMillis
     previousPoint=down.position
    }
    break
   }
  }
 }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable fun Player(d:Library,c:Clip,active:Boolean,playerLock:MutableState<Boolean>,open:(String)->Unit,exit:()->Unit){
 val a=LocalContext.current as MainActivity
 val p=remember{ExoPlayer.Builder(a).setHandleAudioBecomingNoisy(true)
  .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true)
  .build()}
 val view=remember{a.layoutInflater.inflate(R.layout.video,a.findViewById<ViewGroup>(android.R.id.content),false) as PlayerView}
 val window=a.window
 var independent by option(d,"独立倍速","开")
 var savedSpeed by option(d,if(independent=="开")"倍速:"+c.group else "倍速","1.0")
 var previewRate by remember{mutableStateOf<Float?>(null)}
 val speed=previewRate?:playbackRate(savedSpeed)
 var hold by option(d,"长按","2.0")
 val landscape=LocalConfiguration.current.orientation==Configuration.ORIENTATION_LANDSCAPE
 var skip by option(d,if(landscape)"横屏单击跳转" else "快进",DEFAULT_SKIP_SECONDS.toString())
 var rewind by option(d,"恢复回退模式","智能")
 var pausedAt by remember{mutableStateOf<Long?>(null)}
 var auto by option(d,"连播","开")
 var fit by option(d,"比例","适应")
 var panel by remember{mutableStateOf("")}
 var controls by remember{mutableStateOf(true)}
 val barsVisible=remember{MutableTransitionState(!playerLock.value)}
 var locked by playerLock
 var fast by remember{mutableStateOf(false)}
 var jump by remember{mutableStateOf<SeekJump?>(null)}
 var swipe by remember{mutableStateOf<SeekJump?>(null)}
 var hideJump by remember{mutableStateOf<Job?>(null)}
 var running by remember{mutableStateOf(false)}
 var pos by remember{mutableLongStateOf(c.pos)}
 var len by remember{mutableLongStateOf(c.duration)}
 var drag by remember{mutableStateOf<Long?>(null)}
 var recentShot by remember{mutableStateOf<Note?>(null)}
 var cropping by remember{mutableStateOf<Note?>(null)}
 var scale by remember{mutableFloatStateOf(1f)}
 var pan by remember{mutableStateOf(Offset.Zero)}
 var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 fun playbackEnabled()=p.playWhenReady&&p.playbackState!=androidx.media3.common.Player.STATE_ENDED
 fun applyJump(step:SeekJump){
  if(step.target!=p.currentPosition)p.seekTo(step.target)
  pos=step.target
  jump=step
  hideJump?.cancel()
  hideJump=scope.launch{delay(850);jump=null}
 }
 fun tapSide(forward:Boolean){
  if(playbackEnabled())applyJump(seekJump(p.currentPosition,p.duration,forward,skipSeconds(skip)))
  else controls=!controls
 }
 fun setLock(value:Boolean){
  jump=null
  fast=false
  locked=value
  controls=!value
 }
 val list=remember(d.clips,c.group){d.clips.filter{it.group==c.group}.sortedBy{it.order}}
 val following by rememberUpdatedState(list.getOrNull(list.indexOfFirst{it.id==c.id}+1))
 var tracks by remember{mutableStateOf(Tracks.EMPTY)}
 fun persist(){
  val current=d.clips.firstOrNull{it.id==c.id}?:return
  if(p.duration>0)d.update(current.progress(p.currentPosition,p.duration,p.playbackState==androidx.media3.common.Player.STATE_ENDED))
 }
 fun toggle(){
  if(playbackEnabled()){jump=null;p.pause()}
  else{
   val back=pausedAt?.let{rewindMillis(rewind,SystemClock.elapsedRealtime()-it)}?:0L
   if(p.playbackState==androidx.media3.common.Player.STATE_ENDED)p.seekTo(0)
   else if(back>0)p.seekTo((p.currentPosition-back).coerceAtLeast(0))
   p.play()
  }
 }
 fun bitmap(maxEdge:Int=Int.MAX_VALUE):Bitmap?{
  val texture=view.videoSurfaceView as? TextureView?:return null
  if(!texture.isAvailable||texture.width<=0||texture.height<=0)return null
  val scale=minOf(1f,maxEdge.toFloat()/maxOf(texture.width,texture.height))
  return texture.getBitmap((texture.width*scale).roundToInt().coerceAtLeast(1),
   (texture.height*scale).roundToInt().coerceAtLeast(1))
 }
 fun shot(){
  val b=bitmap()?:run{d.notice="当前画面暂时无法截图";return}
  val n=Note(d.nextNoteId(),c.id,"",course=c.group,lesson=c.title)
  d.viewModelScope.launch{
   val ok=withContext(Dispatchers.IO){
    try{
     val file=runCatching{createShot(d.dir,n)}.getOrNull()?:return@withContext false
     runCatching{file.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}}.getOrDefault(false)
      .also{if(!it)file.delete()}
    }finally{b.recycle()}
   }
   if(ok){
    val saved=n.copy(title=nextShotTitle(d.notes,c.id))
    d.add(saved,notify=false)
    if(scope.isActive)recentShot=saved
   }else d.notice="截图保存失败"
  }
 }
 BackHandler{if(panel!="")panel="" else if(locked)setLock(false) else exit()}
 DisposableEffect(Unit){
  val bars=WindowCompat.getInsetsController(window,window.decorView)
  bars.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
  bars.hide(WindowInsetsCompat.Type.systemBars())
  a.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
  val brightness=window.attributes.screenBrightness
  view.player=p
  p.addListener(object:androidx.media3.common.Player.Listener{
   override fun onTracksChanged(value:Tracks){tracks=value}
   override fun onPlayerError(e:PlaybackException){error="无法播放 · "+e.errorCodeName+"\n请检查文件授权或视频编码"}
   override fun onIsPlayingChanged(value:Boolean){running=value;view.keepScreenOn=value}
   override fun onPlayWhenReadyChanged(playWhenReady:Boolean,reason:Int){
    pausedAt=if(playWhenReady)null else SystemClock.elapsedRealtime()
    if(!playWhenReady){
     d.flushStats();persist()
     fast=false
     if(!locked)controls=true
    }
   }
   override fun onPositionDiscontinuity(oldPosition:MediaPlayer.PositionInfo,newPosition:MediaPlayer.PositionInfo,reason:Int){
    if(reason==MediaPlayer.DISCONTINUITY_REASON_SEEK&&!p.playWhenReady)pausedAt=null
   }
  })
  p.setMediaItem(MediaItem.fromUri(Uri.parse(c.source)),c.startPosition())
  p.prepare();p.playWhenReady=active
  onDispose{
   d.flushStats();persist();view.player=null;p.release()
   window.attributes=window.attributes.apply{screenBrightness=brightness}
   bars.show(WindowInsetsCompat.Type.systemBars())
  }
 }
 LaunchedEffect(active){if(!active){p.pause();persist()}}
 LaunchedEffect(speed,fast,hold){p.setPlaybackSpeed(if(fast)playbackRate(hold,true) else speed)}
 LaunchedEffect(recentShot){if(recentShot!=null){delay(4500);recentShot=null}}
 LaunchedEffect(controls,running,panel,drag!=null){if(running&&panel==""&&drag==null){delay(3000);controls=false}}
 val foreground by rememberUpdatedState(active)
 val watched by rememberUpdatedState(c.done)
 LaunchedEffect(Unit){
  var elapsed=0L
  var t=android.os.SystemClock.elapsedRealtime()
  var lastSave=t
  while(true){
   delay(200)
   val now=android.os.SystemClock.elapsedRealtime()
   if(p.isPlaying&&foreground)elapsed+=(now-t).coerceAtMost(500)
   t=now
   if(elapsed>=1000){d.tick();elapsed-=1000}
   pos=p.currentPosition
   if(p.duration>0)len=p.duration
   if(now-lastSave>=30000||(!watched&&reachedCompletion(pos,p.duration))){persist();lastSave=now}
   if(p.playbackState==androidx.media3.common.Player.STATE_ENDED){
    controls=true
    d.flushStats()
    val nextClip=following
    if(auto=="开"&&nextClip!=null&&foreground&&panel.isEmpty()&&cropping==null&&drag==null){open(nextClip.id);break}
   }
  }
 }
 val white=Color.White
 barsVisible.targetState=controls&&!locked&&!fast&&panel.isEmpty()
 MaterialTheme(colorScheme=remember(d.palette){d.palette.scheme(dark=true)}){
 val panelWidth=.42f
 val overlay=panel=="播放设置"||panel=="播放倍速"
 val videoWidth=if(panel.isEmpty()||overlay)1f else 1f-panelWidth
 Box(Modifier.fillMaxSize().background(Color.Black)){
 Box(Modifier.fillMaxWidth(videoWidth).fillMaxHeight().clipToBounds()){
  AndroidView({view},Modifier.fillMaxSize().graphicsLayer{scaleX=scale;scaleY=scale;translationX=pan.x;translationY=pan.y}){
   it.resizeMode=when(fit){"铺满"->AspectRatioFrameLayout.RESIZE_MODE_ZOOM;"拉伸"->AspectRatioFrameLayout.RESIZE_MODE_FILL;else->AspectRatioFrameLayout.RESIZE_MODE_FIT}
  }
  Box(Modifier.fillMaxSize().pointerInput(locked,skip,panel,landscape,active){
   if(locked){
    if(landscape&&active)lockedDoubleTap(ViewConfiguration.get(a).scaledDoubleTapSlop.toFloat()){toggle()}
    return@pointerInput
   }
   coroutineScope{
    // Remember the state at touch-down so controls fading mid-tap cannot trigger a seek.
    var controlsAtPress=false
    var pending:Job?=null
    val timeout=viewConfiguration.doubleTapTimeoutMillis
    detectTapGestures(onTap={point->
     val x=point.x/size.width
     val action=if(landscape&&scale==1f)landscapeTap(x,controlsAtPress||controls,p.isPlaying)
      else TapAction.CENTER
     when{
      panel!=""->panel=""
      action!=TapAction.CENTER->{
       pending?.cancel()
       if(action==TapAction.CONTROLS)controls=!controls else tapSide(action==TapAction.FORWARD)
      }
      pending?.isActive==true->{
       pending?.cancel()
       when{
        scale>1f->{scale=1f;pan=Offset.Zero}
        !landscape&&(x<1f/3||x>2f/3)->tapSide(x>.5f)
        else->toggle()
       }
      }
      else->pending=launch{delay(timeout);controls=!controls}
     }
    },onLongPress={if(!locked&&panel.isEmpty()&&playbackEnabled()){jump=null;fast=true}},
     onPress={controlsAtPress=controls||barsVisible.currentState;try{tryAwaitRelease()}finally{fast=false}})
   }
  }.pointerInput(locked,panel){
   if(!locked&&panel.isEmpty())detectTransformGestures{_,delta,z,_->
    scale=(scale*z).coerceIn(1f,4f)
    val w=size.width*(scale-1)/2;val h=size.height*(scale-1)/2
    pan=Offset((pan.x+delta.x).coerceIn(-w,w),(pan.y+delta.y).coerceIn(-h,h))
   }
  }.pointerInput(locked,landscape,panel,active,skip){
   if(locked||!landscape||panel.isNotEmpty()||!active)return@pointerInput
   val threshold=max(24.dp.toPx(),viewConfiguration.touchSlop*2)
   // Observe before the pan detector consumes motion. A second finger hands off to zoom.
   awaitEachGesture{
    val down=awaitFirstDown(pass=PointerEventPass.Initial)
    if(!p.isPlaying||!p.isCurrentMediaItemSeekable||p.duration<=0||scale!=1f||drag!=null)return@awaitEachGesture
    val origin=p.currentPosition
    var lastSeconds=0
    try{
     while(true){
      val change=awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull()?:break
      if(change.id!=down.id||change.isConsumed||fast||scale!=1f||!p.isPlaying||drag!=null)break
      val delta=change.position-down.position
      if(abs(delta.y)>viewConfiguration.touchSlop&&abs(delta.y)>abs(delta.x))break
      val seconds=swipeSeconds(delta.x,delta.y,size.width,threshold,skipSeconds(skip))
      if(seconds!=lastSeconds){
       jump=null
       swipe=if(seconds==0)null else seekJump(origin,p.duration,seconds>0,abs(seconds))
       lastSeconds=seconds
      }
      if(!change.pressed){
       swipe?.let{change.consume();applyJump(it)}
       break
      }
     }
    }finally{swipe=null}
   }
  })
  if(error!="")Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally){
   Text(error,color=white)
   Button({error="";p.prepare();p.play()}){Text("重试")}
  }
  if(fast)PlaybackHint(playbackRate(hold,true).toString()+"× 快进",Modifier.align(Alignment.TopCenter).padding(top=12.dp))
  if(!fast&&panel=="")CompositionLocalProvider(LocalContentColor provides white){
   val lockPosition=if(landscape)BiasAlignment(-1f,-.36f) else Alignment.CenterStart
   if(locked||controls||barsVisible.currentState)IconButton({setLock(!locked)},Modifier.align(lockPosition).padding(start=12.dp).background(Color.Black.copy(.38f),RoundedCornerShape(30.dp))){
    Icon(if(locked)BloomIcons.Lock else BloomIcons.Unlock,if(locked)"解锁" else "锁定")
   }
   if(!locked)AnimatedVisibility(visibleState=barsVisible,enter=fadeIn(tween(170)),exit=fadeOut(tween(180))){
    Box(Modifier.fillMaxSize()){
    Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.8f),Color.Transparent))).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
     IconButton(exit){Icon(BloomIcons.Back,"退出播放")}
     Text(c.title,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
     IconButton({panel="播放设置"}){Icon(BloomIcons.More,"播放设置")}
    }
    Column(Modifier.align(Alignment.CenterEnd).offset(y=if(landscape)(-18).dp else 0.dp)
     .padding(end=12.dp).background(Color.Black.copy(.4f),RoundedCornerShape(22.dp))){
     if(enabled(d))TextButton({panel="AI 伴学"}){Text("AI",color=white)}
     IconButton({shot()}){Icon(BloomIcons.Camera,"截图")}
    }
    Column(Modifier.align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(.86f)))).padding(horizontal=16.dp)){
     PlaybackSlider(landscape,drag?:swipe?.target?:pos,len,{drag=it}){
      drag?.let{p.seekTo(it);pos=it}
      drag=null
     }
     Row(verticalAlignment=Alignment.CenterVertically){
      IconButton({toggle()}){Icon(if(running)BloomIcons.Pause else BloomIcons.Play,"播放或暂停")}
      IconButton({following?.let{open(it.id)}},enabled=following!=null){Icon(BloomIcons.Skip,"下一集")}
      Text(stamp(drag?:pos)+" / "+stamp(len),Modifier.weight(1f),fontSize=13.sp)
      TextButton({panel="播放倍速"}){Text(speed.toString()+"×",color=white)}
      TextButton({panel="选集"}){Text("选集",color=white)}
      IconButton({a.requestedOrientation=if(landscape)ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE}){Icon(BloomIcons.Rotate,"旋转")}
     }
    }
    }
   }
  }
  if(!locked&&panel.isEmpty())drag?.let{SeekPreview(c.source,it,len)}
  if(!locked&&panel.isEmpty()&&drag==null&&swipe==null)recentShot?.let{note->
   TextButton({
    p.pause()
    cropping=note
    recentShot=null
   },Modifier.align(Alignment.BottomCenter).padding(bottom=102.dp),
    colors=ButtonDefaults.textButtonColors(containerColor=Color.Black.copy(.76f))){
    Text("截图已保存",color=white)
    Text("裁剪",Modifier.padding(start=14.dp),fontWeight=FontWeight.Bold)
   }
  }
  cropping?.let{note->CropDialog(d,note){cropping=null}}
  swipe?.let{step->
   PlaybackHint(step.label+"  ·  "+stamp(step.target),Modifier.align(Alignment.BottomCenter).padding(bottom=90.dp))
  }
  if(!locked&&panel.isEmpty())jump?.let{step->
   val edge=if(step.forward)Alignment.BottomEnd else Alignment.BottomStart
   val shape=if(step.forward)RoundedCornerShape(topStart=16.dp,bottomStart=16.dp)
    else RoundedCornerShape(topEnd=16.dp,bottomEnd=16.dp)
   val tint=MaterialTheme.colorScheme.primary
   // Keep the same baseline when the controls hide: 48 dp toolbar, half a slider, then a gap.
   val aboveTrack=48.dp+24.dp+14.dp
   Text(step.label,Modifier.align(edge)
    .padding(bottom=aboveTrack)
    .background(Brush.verticalGradient(listOf(tint.copy(alpha=.66f),tint.copy(alpha=.58f))),shape)
    .border(1.dp,Color.White.copy(alpha=.14f),shape)
    .padding(horizontal=16.dp,vertical=7.dp),
    color=MaterialTheme.colorScheme.onPrimary,fontSize=17.sp,fontWeight=FontWeight.SemiBold)
  }
 }
 if(panel!="")Surface(
  modifier=Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(panelWidth)
   .then(if(overlay)Modifier.padding(top=10.dp,bottom=10.dp,end=10.dp) else Modifier),
  shape=if(overlay)RoundedCornerShape(22.dp) else RectangleShape,
  color=MaterialTheme.colorScheme.surface.copy(alpha=if(overlay).89f else 1f),
  contentColor=MaterialTheme.colorScheme.onSurface,
  border=if(overlay)BorderStroke(1.dp,white.copy(alpha=.14f)) else null
 ){
  Column(Modifier.padding(horizontal=14.dp)){
   var query by remember(panel){mutableStateOf("")}
   val inlineSearch=panel=="选集"&&landscape
   Row(Modifier.heightIn(min=42.dp),verticalAlignment=Alignment.CenterVertically){
    Text(panel,if(inlineSearch)Modifier.padding(end=12.dp) else Modifier.weight(1f),
     style=if(panel=="选集")MaterialTheme.typography.titleSmall else LocalTextStyle.current,
     fontWeight=FontWeight.Bold)
    if(inlineSearch)VideoSearch(query,{query=it},Modifier.weight(1f))
    else IconButton({panel=""}){Icon(BloomIcons.Close,"关闭")}
   }
   when(panel){
    "选集"->{
     if(!inlineSearch)VideoSearch(query,{query=it},Modifier.fillMaxWidth().padding(bottom=6.dp))
     Episodes(list,c.id,query){id->panel="";open(id)}
    }
    "AI 伴学"->Assistant(d,c,p.currentPosition){bitmap(1280)}
    "播放倍速"->Column(Modifier.verticalScroll(rememberScrollState())){
     DisposableEffect(Unit){onDispose{previewRate=null}}
     SlimSlider(speed,{previewRate=(it*20).roundToInt()/20f},.25f..4f,
      onFinish={savedSpeed=(previewRate?:speed).toString();previewRate=null},
      modifier=Modifier.padding(horizontal=4.dp),thumbSize=10.dp,trackHeight=2.dp)
     Text("当前 "+speed.toString()+"×")
     listOf("0.5","1.0","1.25","1.5","1.75","2.0","2.5","3.0","4.0").forEach{v->Line(v+"×",""){savedSpeed=v;panel=""}}
    }
    else->Column(Modifier.verticalScroll(rememberScrollState())){
     Line("播放倍速",speed.toString()+"×"){panel="播放倍速"}
     Line("长按加速",playbackRate(hold,true).toString()+"×"){hold=next(hold,listOf("1.5","2.0","2.5","3.0","4.0"))}
     Line(if(landscape)"边缘单击快进后退" else "双击快进后退",skipSeconds(skip).toString()+" 秒"){skip=next(skip,listOf("5","10","15","30","60"))}
     Line("恢复回退",when(rewind){"智能"->"智能";"0"->"关闭";else->"$rewind 秒"}){rewind=next(rewind,listOf("智能","0","3","5","10"))}
     Line("画面比例",fit){fit=next(fit,listOf("适应","铺满","拉伸"))}
     Line("自动连播",auto){auto=flip(auto)}
     Line("独立倍速记忆",independent){independent=flip(independent)}
     listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_TEXT).forEach{type->
      val groups=tracks.groups.filter{it.type==type}
      if(type==C.TRACK_TYPE_TEXT&&groups.isNotEmpty())Line("关闭字幕","",if(!tracks.isTypeSelected(type))BloomIcons.Check else null){p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(type,true).build()}
      groups.forEach{g->repeat(g.length){i->
       val f=g.getTrackFormat(i)
       Line((if(type==C.TRACK_TYPE_AUDIO)"音轨 " else "字幕 ")+(f.label?:f.language?:i.toString()),"",if(g.isTrackSelected(i))BloomIcons.Check else null){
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
@Composable private fun Episodes(episodes:List<Clip>,playing:String,query:String,choose:(String)->Unit){
 val matches=remember(episodes,query){episodes.searchTitles(query)}
 if(matches.isEmpty())Text("没有匹配的视频",Modifier.padding(vertical=14.dp),
  style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 else key(query.trim()){
  val start=if(query.isBlank())matches.indexOfFirst{it.id==playing}.coerceAtLeast(0) else 0
  LazyColumn(state=rememberLazyListState(initialFirstVisibleItemIndex=start),verticalArrangement=Arrangement.spacedBy(4.dp)){
   items(matches,key={it.id}){video->
    val current=video.id==playing
    Row(Modifier.fillMaxWidth().watchedShade(video.done).clickable{choose(video.id)}
     .padding(horizontal=10.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
     Text(video.title,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,
      style=MaterialTheme.typography.bodyMedium,
      color=if(current)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
     if(current)Text("正在播放",Modifier.padding(start=8.dp),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
     else if(video.done)Icon(BloomIcons.Check,"已看完",Modifier.padding(start=8.dp).size(16.dp),
      tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
   }
  }
 }
}

@Composable private fun PlaybackSlider(landscape:Boolean,position:Long,duration:Long,onDrag:(Long)->Unit,onFinish:()->Unit){
 val range=0f..duration.coerceAtLeast(1).toFloat()
 val value=position.toFloat().coerceIn(range)
 if(!landscape){
  Slider(value,{onDrag(it.toLong())},valueRange=range,onValueChangeFinished=onFinish)
  return
 }
 SlimSlider(value,{onDrag(it.toLong())},range,Modifier.padding(horizontal=12.dp),onFinish=onFinish)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun SlimSlider(
 value:Float,change:(Float)->Unit,range:ClosedFloatingPointRange<Float>,modifier:Modifier,
 thumbSize:Dp=12.dp,trackHeight:Dp=3.dp,onFinish:(()->Unit)?=null
){
 val accent=MaterialTheme.colorScheme.primary
 Slider(value=value,onValueChange=change,valueRange=range,onValueChangeFinished=onFinish,
  modifier=modifier,
  interactionSource=remember{MutableInteractionSource()},
  thumb={
   // The slider uses the thumb's measured height for its drag area.
   Box(Modifier.size(width=thumbSize,height=48.dp),contentAlignment=Alignment.Center){
    Box(Modifier.size(thumbSize).background(accent,CircleShape))
   }
  },
  track={state->
   val fraction=(state.value-range.start)/(range.endInclusive-range.start)
   Box(Modifier.fillMaxWidth().height(trackHeight).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha=.36f))){
    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f,1f)).background(accent))
   }
  })
}

@Composable private fun PlaybackHint(text:String,modifier:Modifier){
 Text(text,modifier.background(Color.Black.copy(alpha=.64f),CircleShape)
  .padding(horizontal=14.dp,vertical=5.dp),color=Color.White,fontSize=14.sp,fontWeight=FontWeight.Medium)
}
