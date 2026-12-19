package app.yanbo

import android.app.*
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import java.io.*
import android.net.Uri

class SmokeRunner:Instrumentation(){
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
   Thread.sleep(1500)
   click("播放")
   Thread.sleep(2200)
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
