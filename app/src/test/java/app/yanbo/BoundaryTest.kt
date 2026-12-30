package app.yanbo

import java.net.InetAddress
import java.nio.file.Files
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.*
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request

class BoundaryTest {
 @Test fun filenamesPreserveVersionsAndDecodeLanguageTags(){
  val url="https://example.org/lesson".toHttpUrl()
  assertEquals("course.v1.2.mp4",videoName("course.v1.2","video/mp4"))
  assertEquals("课+件.ts",sourceName(url,"filename*=UTF-8'zh-CN'%E8%AF%BE+%E4%BB%B6.ts"))
  assertEquals("lesson",sourceName(url,"filename*=UTF-8'en'%ZZ"))
 }
 @Test fun publicDestinationsAndRedirects(){
  listOf("127.0.0.1","0.0.0.0","10.0.0.1","172.16.0.1","192.168.1.1","169.254.1.2",
   "100.64.0.1","::1","::ffff:192.168.0.2","fe80::1","fd00::1","64:ff9b::7f00:1").forEach{
   assertFalse(it,publicAddress(InetAddress.getByName(it)))
  }
  assertTrue(publicAddress(InetAddress.getByName("8.8.8.8")))
  val http="http://example.org/lesson".toHttpUrl()
  val https="https://example.org/lesson".toHttpUrl()
  assertFalse(allowedRedirect(https,http))
  assertFalse(allowedRedirect(http,"https://user@example.org/".toHttpUrl()))
  assertTrue(allowedRedirect(http,https))
  assertTrue(allowedRedirect(https,https.newBuilder().addPathSegment("1").build()))
 }
 @Test fun brokenItemsDoNotBlockDeleteBatches(){
  val items=(1..500).toList()
  val valid=validBatches(items){if(7 in it||500 in it)null else it.size}
  assertEquals(items-listOf(7,500).toSet(),valid.flatMap{it.first})
  assertTrue(valid.all{it.first.size==it.second})
 }
 @Test fun reimportKeepsIdentityAndGrant(){
  val saved=Clip("content://media/external/video/media/3","课",pos=9)
  val doc="content://com.android.providers.media.documents/document/video%3A3"
  val merged=mergeVideos(listOf(saved),listOf(Clip(doc,"课",document=doc)),"")
  assertEquals(saved.copy(document=doc),merged.single())
  assertEquals(doc,mergeVideos(merged,listOf(saved),"").single().source)
 }
 @Test fun invalidDragAndDimensions(){
  val area=CropArea()
  assertEquals(area,area.drag(Float.NaN,0f,0f,1f,.01f,.01f))
  assertEquals(area,area.drag(0f,0f,0f,1f,0f,0f))
  assertThrows(IllegalArgumentException::class.java){area.pixels(0,10)}
  assertThrows(IllegalArgumentException::class.java){area.pixels(10,-1)}
 }
 @Test fun pageLoopAdvancesEvenOnVeryTallLines(){
  assertEquals(1,pageEnd(0,4){1000})
  assertEquals(3,pageEnd(1,4){it*385})
  assertEquals(4,pageEnd(3,4){770})
  assertEquals(4,pdfSample(3840,2160))
  assertEquals(1,pdfSample(1060,700))
  val used=mutableSetOf<String>()
  assertEquals("图.png",uniquePath("图.png",used))
  assertEquals("图-2.png",uniquePath("图.png",used))
 }
 @Test fun deletingNeverCreatesOrDeletesSiblingFolders(){
  val root=Files.createTempDirectory("shots").toFile()
  try{
   val a=Note(1,"video","a")
   val b=a.copy(id=2)
   assertTrue(deleteShot(root,a))
   assertFalse(screenshotFile(root,a).parentFile!!.exists())
   val folder=createShot(root,a).parentFile!!
   val sibling=createShot(root,b)
   assertTrue(deleteShot(root,a))
   assertTrue(sibling.isFile)
   assertTrue(deleteShot(root,b))
   assertFalse(folder.exists())
  }finally{root.deleteRecursively()}
 }
 @Test fun cancellingAwaitCancelsOkHttp()=runBlocking{
  val delegate=OkHttpClient().newCall(Request.Builder().url("https://example.invalid").build())
  val call=object:Call by delegate{
   override fun enqueue(responseCallback:Callback){ /* Keep pending without opening a network connection. */ }
  }
  val job=launch(start=CoroutineStart.UNDISPATCHED){call.await{it.code}}
  assertTrue(job.isActive)
  job.cancelAndJoin()
  assertTrue(delegate.isCanceled())
 }
 @Test fun timestampsAndTokens(){
  assertEquals(0L,samplePts(8,10,-1))
  assertEquals(11L,samplePts(9,10,10))
  assertEquals(20L,samplePts(30,10,10))
  assertTrue(validApiKey("sk-test!~"))
  listOf("","a b","ab\n","中文").forEach{assertFalse(validApiKey(it))}
 }
}
