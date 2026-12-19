package app.yanbo

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private val client by lazy{
 OkHttpClient.Builder().followSslRedirects(false).callTimeout(3,TimeUnit.MINUTES).build()
}

private fun latestRelease():Release{
 val request=Request.Builder().url("https://api.github.com/repos/$REPOSITORY/releases/latest")
  .header("Accept","application/vnd.github+json").header("User-Agent","BloomCue").build()
 val json=client.newCall(request).apply{timeout().timeout(20,TimeUnit.SECONDS)}.execute().use{
  check(it.isSuccessful)
  JSONObject(it.body!!.string())
 }
 check(!json.getBoolean("draft")&&!json.getBoolean("prerelease"))
 val tag=json.getString("tag_name")
 val assets=json.getJSONArray("assets")
 val name="BloomCue-"+tag.removePrefix("v")+".apk"
 val apk=(0 until assets.length()).map{assets.getJSONObject(it)}.single{it.getString("name")==name}
 return Release(tag,apk.getLong("size"),apk.getString("digest"))
}

@Suppress("DEPRECATION")
private fun verifyApk(context:Context,file:File,release:Release):Boolean{
 if(file.length()!=release.bytes)return false
 val digest=MessageDigest.getInstance("SHA-256")
 file.inputStream().buffered().use{input->
  val buffer=ByteArray(65536)
  while(true){
   val n=input.read(buffer)
   if(n<0)break
   digest.update(buffer,0,n)
  }
 }
 if("sha256:"+digest.digest().joinToString(""){"%02x".format(it)}!=release.digest)return false
 val pm=context.packageManager
 val current=pm.getPackageInfo(context.packageName,PackageManager.GET_SIGNATURES)
 val next=pm.getPackageArchiveInfo(file.path,PackageManager.GET_SIGNATURES)?:return false
 return next.packageName==context.packageName && next.versionName==release.version &&
  next.versionCode>BuildConfig.VERSION_CODE && !current.signatures.isNullOrEmpty() &&
  current.signatures.contentEquals(next.signatures)
}

class AppUpdates(private val app:Context,private val prefs:SharedPreferences,private val scope:CoroutineScope){
 var automatic by mutableStateOf(prefs.getBoolean("automaticUpdates",false))
  private set
 var busy by mutableStateOf(false)
  private set
 var status by mutableStateOf("")
  private set
 var available by mutableStateOf<Release?>(null)
  private set
 var installer by mutableStateOf<File?>(null)
  private set
 private val network get()=app.getSystemService(ConnectivityManager::class.java)
 private var automaticJob:Job?=null
 private val today get()=LocalDate.now().toString()

 fun enable(value:Boolean){
  automatic=value
  prefs.edit().putBoolean("automaticUpdates",value).apply()
  if(value)checkIfDue() else automaticJob?.cancel()
 }

 fun checkIfDue(){
  if(automatic && prefs.getString("lastUpdateCheck",null)!=today)checkNow(true)
 }

 fun checkNow(auto:Boolean=false){
  if(busy || available!=null)return
  val job=scope.launch{
   busy=true
   status="正在检查…"
   try{
    val release=withContext(Dispatchers.IO){latestRelease()}
    prefs.edit().putString("lastUpdateCheck",today).apply()
    if(!isUpgrade(release.tag,BuildConfig.VERSION_NAME)){
     status="已是最新版本"
     return@launch
    }
    installer=null
    if(auto && !network.isActiveNetworkMetered)fetch(release,true)
    else status="有新版本 "+release.version
    available=release
   }catch(e:CancellationException){
    status=""
    throw e
   }catch(_:Exception){
    status="检查失败，点此重试"
   }finally{busy=false}
  }
  if(auto)automaticJob=job
 }

 private suspend fun fetch(release:Release,auto:Boolean){
  status="正在下载…"
  try{
   installer=withContext(Dispatchers.IO){
    val dir=File(app.cacheDir,"updates").apply{mkdirs()}
    val apk=File(dir,"BloomCue.apk")
    if(!verifyApk(app,apk,release)){
     val temp=File.createTempFile("update",".apk",dir)
     try{
      val request=Request.Builder().url(release.url).build()
      client.newCall(request).execute().use{response->
       check(response.isSuccessful)
       val input=response.body!!.byteStream()
       temp.outputStream().use{output->
        val buffer=ByteArray(65536)
        var total=0L
        var lastPercent=-1
        while(true){
         ensureActive()
         val n=input.read(buffer)
         if(n<0)break
         total+=n
         check(total<=release.bytes)
         val percent=(total*100/release.bytes).toInt()
         if(lastPercent!=percent){
          check(!auto || !network.isActiveNetworkMetered)
          withContext(Dispatchers.Main){status="正在下载 $percent%"}
          lastPercent=percent
         }
         output.write(buffer,0,n)
        }
       }
      }
      check(verifyApk(app,temp,release))
      check(temp.renameTo(apk))
     }finally{temp.delete()}
    }
    apk
   }
   status="已下载并校验"
  }catch(e:CancellationException){throw e}
  catch(_:Exception){status="下载或校验失败，请重试"}
 }

 fun download(){
  val release=available?:return
  if(busy)return
  scope.launch{
   busy=true
   try{fetch(release,false)}finally{busy=false}
  }
 }

 fun dismiss(){
  if(!busy)available=null
 }
}
