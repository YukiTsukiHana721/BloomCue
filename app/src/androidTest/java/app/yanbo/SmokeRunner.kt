package app.yanbo

import android.app.*
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.descendants
import androidx.media3.ui.PlayerView
import java.io.*
import android.net.Uri

class SmokeRunner:Instrumentation(){
 @Suppress("DEPRECATION")
 private fun checkDishTiles(){
  for((sheet,menu) in dishes.flatten().groupBy{it.sheet}){
   targetContext.assets.open("meals/$sheet.webp").use{input->
    val decoder=if(android.os.Build.VERSION.SDK_INT>=31)android.graphics.BitmapRegionDecoder.newInstance(input)
     else android.graphics.BitmapRegionDecoder.newInstance(input,false)
    requireNotNull(decoder)
    try{
     for(dish in menu){
      val (l,t,r,b)=dish.region(decoder.width,decoder.height)
      val tile=decoder.dishTile(dish)
      try{check(tile.width==r-l&&tile.height==b-t){dish.name}}finally{tile.recycle()}
     }
    }finally{decoder.recycle()}
   }
  }
 }
 override fun onCreate(args:Bundle?){super.onCreate(args);start()}
 private fun find(n:AccessibilityNodeInfo?,name:String):AccessibilityNodeInfo?{
  if(n==null||n.packageName?.toString()!="app.yanbo")return null
  if(n.text?.toString()==name||n.contentDescription?.toString()==name)return n
  repeat(n.childCount){find(n.getChild(it),name)?.let{return it}}
  return null
 }
 private fun click(name:String){
  repeat(15){
   Thread.sleep(300)
   var n=find(uiAutomation.rootInActiveWindow,name)
   while(n!=null){
    if(n.performAction(16))return
    n=n.parent
   }
  }
  error("Missing button: $name")
 }
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 private fun checkLandscapeGestures(a:MainActivity){
  val root=a.window.decorView as android.view.ViewGroup
  fun position():Long{
   var ms=-1L
   runOnMainSync{ms=root.descendants.filterIsInstance<PlayerView>().first().player!!.currentPosition}
   return ms
  }
  fun swipe(direction:Int):Long{
   check(root.width>root.height)
   val from=position()
   val start=SystemClock.uptimeMillis()
   for(i in 0..10){
    val action=when(i){0->MotionEvent.ACTION_DOWN;10->MotionEvent.ACTION_UP;else->MotionEvent.ACTION_MOVE}
    val event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,
     root.width*(.5f+direction*(i-5)/40f),root.height*.5f,0)
    try{sendPointerSync(event)}finally{event.recycle()}
    Thread.sleep(24)
   }
   Thread.sleep(150)
   return position()-from
  }
  fun tap(x:Float=.5f,y:Float=.5f){
   val start=SystemClock.uptimeMillis()
   for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)){
    val event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,root.width*x,root.height*y,0)
    try{sendPointerSync(event)}finally{event.recycle()}
    Thread.sleep(35)
   }
  }
  fun doubleTap(x:Float){
   tap(x)
   Thread.sleep(55)
   tap(x)
   Thread.sleep(350)
  }
  fun isPlaying():Boolean{
   var playing=false
   runOnMainSync{playing=root.descendants.filterIsInstance<PlayerView>().first().player!!.isPlaying}
   return playing
  }
  click("锁定")
  Thread.sleep(300)
  check(find(uiAutomation.rootInActiveWindow,"暂停播放")==null)
  tap(.5f,.08f)
  Thread.sleep(400)
  check(isPlaying()){"Single tap paused locked playback"}
  doubleTap(.5f)
  check(!isPlaying()){"Locked double tap did not pause"}
  check(find(uiAutomation.rootInActiveWindow,"继续播放")==null)
  check(find(uiAutomation.rootInActiveWindow,"播放设置")==null)
  check(swipe(1)==0L){"Locked pause moved"}
  tap(.1f);tap(.9f)
  Thread.sleep(500)
  check(!isPlaying()){"Distant taps resumed playback"}
  doubleTap(.9f)
  check(isPlaying()){"Locked double tap did not resume"}
  check(swipe(-1) in 0L..2500L){"Locked swipe moved"}
  click("解锁")
  check(swipe(1) in 8500L..12000L){"Right swipe did not advance"}
  check(swipe(-1) in -11500L..-8000L){"Left swipe did not rewind"}
 }
 override fun onStart(){
  val out=Bundle()
  val app=targetContext
  val file=File(app.cacheDir,"study-test.mp4")
  val id=Uri.fromFile(file).toString()
  val pref=app.getSharedPreferences("library",0)
  try{
   check(pref.all.isEmpty()){"Requires clean install, skipped to protect existing data"}
   context.assets.open("sample.mp4").use{input->file.outputStream().use{input.copyTo(it)}}
   val a=startActivitySync(Intent(app,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
   val d=a.db
   runOnMainSync{
    d.groups=listOf("高等数学","线性代数","概率论","考研英语")
    val sample=Clip(id,"BloomCue 测试",60000,d.groups.first(),9000)
    d.clips=listOf(sample)
    d.update(sample)
   }
   // Cancel on the same main-loop turn, before the service can receive onStartCommand.
   val blocked=requireNotNull(parseDownload("https://127.0.0.1/test.mp4"))
   runOnMainSync{
    VideoDownloadService.start(a,blocked)
    VideoDownloadService.cancel()
   }
   Thread.sleep(2900)
   check(VideoDownloadService.state.value?.status=="下载已取消")
   runOnMainSync{VideoDownloadService.start(a,blocked)}
   for(i in 1..50){
    if(VideoDownloadService.state.value?.running==false)break
    Thread.sleep(100)
   }
   check(VideoDownloadService.state.value?.status=="仅支持公网下载地址")
   click("播放")
   Thread.sleep(1500)
   checkLandscapeGestures(a)
   click("播放设置")
   click("自动连播")
   click("关闭")
   click("截图")
   Thread.sleep(1100)
   click("退出播放")
   Thread.sleep(1400)
   val pos=d.clips.first().pos
   check(pos>9500){"Position $pos"}
   val n=d.notes.single()
   val pdf=ByteArrayOutputStream()
   asPdf(d,listOf(n),pdf)
   check(pdf.size()>1000)
   val zip=ByteArrayOutputStream()
   markdown(d,listOf(n),zip)
   check(zip.size()>1000)
   click("笔记");click("今日吃什么");click("换一个")
   checkDishTiles()
   out.putString("stream","OK position=$pos seconds=${d.total} pdf=${pdf.size()} zip=${zip.size()}")
   runOnMainSync{a.finish()}
  }catch(e:Throwable){out.putString("stream",e.stackTraceToString().take(800))}
  finally{
   if(pref.getString("last","")==id){
    val d=Library(app.applicationContext as Application)
    d.notes.filter{it.clip==id}.forEach{d.image(it).delete()}
    pref.edit().clear().commit()
   }
   file.delete()
  }
  finish(if(out.getString("stream")!!.startsWith("OK"))Activity.RESULT_OK else Activity.RESULT_CANCELED,out)
 }
}
