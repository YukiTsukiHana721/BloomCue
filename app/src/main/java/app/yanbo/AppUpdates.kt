package app.yanbo

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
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

private suspend fun latestRelease():Release{
 val request=Request.Builder().url("https://api.github.com/repos/$REPOSITORY/releases/latest")
  .header("Accept","application/vnd.github+json").header("User-Agent","BloomCue").build()
 val json=client.newCall(request).apply{timeout().timeout(20,TimeUnit.SECONDS)}.await{
  check(it.isSuccessful)
  JSONObject(it.body!!.string())
 }
 check(!json.getBoolean("draft")&&!json.getBoolean("prerelease"))
 val tag=json.getString("tag_name")
 val assets=json.getJSONArray("assets")
 val name="BloomCue-"+tag.removePrefix("v")+".apk"
 val apk=(0 until assets.length()).mapNotNull{assets.optJSONObject(it)}.single{it.optString("name")==name}
 return Release(tag,apk.getLong("size"),apk.getString("digest"))
}

@Suppress("DEPRECATION")
private fun signatureFlags()=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun PackageInfo.certificates()=
 (if(Build.VERSION.SDK_INT>=28)signingInfo?.apkContentsSigners else signatures)?.toSet().orEmpty()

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
 val current=pm.getPackageInfo(context.packageName,signatureFlags())
 val next=pm.getPackageArchiveInfo(file.path,signatureFlags())?:return false
 return validUpgrade(release,next.packageName,context.packageName,next.versionName,
  PackageInfoCompat.getLongVersionCode(next),PackageInfoCompat.getLongVersionCode(current),
  next.certificates(),current.certificates())
}

class AppUpdates(private val app:Context,private val prefs:SharedPreferences,private val scope:CoroutineScope){
 var automatic by mutableStateOf(prefs.flag("automaticUpdates"))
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
 private var manualJob:Job?=null
 private val cleanup=scope.launch(Dispatchers.IO){
  runCatching{
   val apk=File(app.cacheDir,"updates/BloomCue.apk")
   val info=if(apk.isFile)app.packageManager.getPackageArchiveInfo(apk.path,0) else null
   if(info!=null && PackageInfoCompat.getLongVersionCode(info)<=BuildConfig.VERSION_CODE.toLong())apk.delete()
  }
 }
 private val today get()=LocalDate.now().toString()

 fun enable(value:Boolean){
  automatic=value
  prefs.edit().putBoolean("automaticUpdates",value).apply()
  if(value)checkIfDue() else automaticJob?.cancel()
 }

 fun checkIfDue(){
  if(automatic && prefs.text("lastUpdateCheck")!=today)checkNow(true)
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
    if(auto && !network.isActiveNetworkMetered){
     fetch(release,true)
     if(network.isActiveNetworkMetered)return@launch
    }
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
  cleanup.join()
  installer=withContext(Dispatchers.IO){
    val dir=File(app.cacheDir,"updates").apply{mkdirs()}
    val apk=File(dir,"BloomCue.apk")
    if(!verifyApk(app,apk,release)){
     val temp=File.createTempFile("update",".apk",dir)
     try{
      val request=Request.Builder().url(release.url).build()
      val owner=currentCoroutineContext()
      client.newCall(request).await{response->
       check(response.isSuccessful)
       val input=response.body!!.byteStream()
       temp.outputStream().use{output->
        val buffer=ByteArray(65536)
        var total=0L
        var lastPercent=-1
        while(true){
         owner.ensureActive()
         val n=input.read(buffer)
         if(n<0)break
         total+=n
         check(total<=release.bytes)
         val percent=(total*100/release.bytes).toInt()
         if(lastPercent!=percent){
          check(!auto || !network.isActiveNetworkMetered)
          scope.launch{if(owner.isActive)status="正在下载 $percent%"}
          lastPercent=percent
         }
         output.write(buffer,0,n)
        }
       }
      }
      ensureActive()
      check(!auto || !network.isActiveNetworkMetered)
      check(verifyApk(app,temp,release))
      check(temp.renameTo(apk))
     }finally{temp.delete()}
    }
    apk
   }
  status="已下载并校验"
 }

 private fun manual(action:suspend (Release)->Unit){
  val release=available?:return
  if(busy)return
  manualJob=scope.launch{
   busy=true
   try{action(release)}
   catch(e:CancellationException){status="";throw e}
   catch(_:Exception){installer=null;status="下载或校验失败，请重试"}
   finally{busy=false}
  }
 }

 fun download()=manual{fetch(it,false)}

 fun installVerified(install:(File)->Unit)=manual{release->
  val apk=checkNotNull(installer)
  status="正在校验…"
  check(withContext(Dispatchers.IO){verifyApk(app,apk,release)})
  status="已下载并校验"
  install(apk)
 }

 fun dismiss(){
  manualJob?.cancel()
  available=null
 }
}
