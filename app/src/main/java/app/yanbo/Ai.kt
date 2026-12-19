package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import android.security.keystore.*
import android.graphics.Bitmap
import android.media.*
import android.util.Base64
import java.io.*
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.*
import androidx.compose.ui.text.input.PasswordVisualTransformation

fun enabled(d:Library)=d.prefs.getBoolean("ai",false)&&d.prefs.contains("token")
private fun secret():SecretKey{
 val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
 return store.getKey("yanbo",null) as? SecretKey?:KeyGenerator.getInstance("AES","AndroidKeyStore").run{
  init(KeyGenParameterSpec.Builder("yanbo",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());generateKey()
 }
}
private fun encode(key:String):String{
 val cipher=Cipher.getInstance("AES/GCM/NoPadding")
 cipher.init(Cipher.ENCRYPT_MODE,secret())
 return Base64.encodeToString(cipher.iv+cipher.doFinal(key.toByteArray()),2)
}
private fun token(d:Library):String{
 val data=Base64.decode(d.prefs.getString("token",""),2)
 val cipher=Cipher.getInstance("AES/GCM/NoPadding")
 cipher.init(Cipher.DECRYPT_MODE,secret(),GCMParameterSpec(128,data.copyOf(12)))
 return String(cipher.doFinal(data.copyOfRange(12,data.size)))
}
@Composable fun ApiSettings(d:Library,close:()->Unit){
 val keys=listOf("API 地址","对话模型","视觉模型","语音识别模型","总结提示词")
 val values=remember{keys.map{mutableStateOf(d.prefs.getString(it,"").orEmpty())}}
 var key by remember{mutableStateOf("")}
 PopupBox("AI 伴学 · 兼容接口",close){
  Text("填写 HTTPS 基础地址（含 /v1）和对话模型。视觉和转写按需填写。",fontSize=13.sp)
  OutlinedTextField(key,{key=it},label={Text(if(d.prefs.contains("token"))"重新输入 Key 可更换接口" else "API Key")},visualTransformation=PasswordVisualTransformation())
  keys.forEachIndexed{i,k->OutlinedTextField(values[i].value,{values[i].value=it},label={Text(k)},singleLine=i<4)}
  Button({
   val url=values[0].value.trim().trimEnd('/')
   val u=url.toHttpUrlOrNull()
   if(u==null||!u.isHttps||u.username!=""||u.password!=""||u.query!=null||u.fragment!=null||values[1].value.isBlank())d.notice="请检查 HTTPS 地址和对话模型"
   else if(key.isBlank()&&(!d.prefs.contains("token")||url!=d.prefs.getString(keys[0],"")))d.notice="请填写 API Key"
   else runCatching{
    val e=d.prefs.edit()
    if(key.isNotBlank())e.putString("token",encode(key.trim()))
    keys.forEachIndexed{i,k->e.putString(k,if(i==0)url else values[i].value.trim())}
    e.putBoolean("ai",true).apply();close()
   }.onFailure{d.notice="密钥保存失败"}
  }){Text("保存并启用")}
  TextButton({d.prefs.edit().remove("token").putBoolean("ai",false).apply();close()}){Text("停用并清除密钥")}
 }
}
private val client=OkHttpClient.Builder().followRedirects(false).readTimeout(150,java.util.concurrent.TimeUnit.SECONDS).build()
private fun Library.cfg(name:String)=prefs.getString(name,"").orEmpty()
private fun Library.call(path:String,body:RequestBody):JSONObject{
 val req=Request.Builder().url(cfg("API 地址")+path).header("Authorization","Bearer "+token(this)).post(body).build()
 client.newCall(req).execute().use{
  if(!it.isSuccessful)throw IOException("接口返回 HTTP ${it.code}")
  return JSONObject(it.body!!.string())
 }
}
private fun Library.chat(prompt:String,img:Bitmap?=null):String{
 val model=cfg(if(img==null)"对话模型" else "视觉模型")
 require(model.isNotBlank()){"请先配置视觉模型"}
 val content:Any=if(img==null)prompt else{
  val out=ByteArrayOutputStream();img.compress(Bitmap.CompressFormat.JPEG,85,out)
  JSONArray().put(JSONObject().put("type","text").put("text",prompt)).put(JSONObject().put("type","image_url").put("image_url",JSONObject().put("url","data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),2))))
 }
 val json=JSONObject().put("model",model).put("messages",JSONArray().put(JSONObject().put("role","user").put("content",content)))
 return call("/chat/completions",json.toString().toRequestBody("application/json".toMediaType())).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
}
private suspend fun Library.summarize(c:Clip,start:Long,end:Long):String{
 val model=cfg("语音识别模型")
 require(model.isNotBlank()){"课程总结需配置语音识别模型"}
 val src=MediaExtractor()
 try{
  src.setDataSource(getApplication<android.app.Application>(),Uri.parse(c.id),null)
  val track=(0 until src.trackCount).firstOrNull{src.getTrackFormat(it).getString("mime")=="audio/mp4a-latm"}?:error("此版本仅支持提取 AAC 音频")
  src.selectTrack(track)
  src.seekTo(start*1000,MediaExtractor.SEEK_TO_NEXT_SYNC)
  val text=StringBuilder()
  val buffer=ByteBuffer.allocateDirect(512*1024)
  while(src.sampleTime>=0&&src.sampleTime<end*1000){
   currentCoroutineContext().ensureActive()
   val file=File.createTempFile("lesson",".m4a",getApplication<android.app.Application>().cacheDir)
   try{
    val first=src.sampleTime
    val mux=MediaMuxer(file.path,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try{
     val t=mux.addTrack(src.getTrackFormat(track));mux.start()
     while(src.sampleTime>=0&&src.sampleTime<minOf(end*1000,first+300000000L)&&file.length()<19000000){
      buffer.clear()
      val size=src.readSampleData(buffer,0)
      if(size<0)break
      mux.writeSampleData(t,buffer,MediaCodec.BufferInfo().apply{set(0,size,src.sampleTime-first,1)})
      if(!src.advance())break
     }
     mux.stop()
    }finally{mux.release()}
    val body=MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("model",model).addFormDataPart("file","lesson.m4a",file.asRequestBody("audio/mp4".toMediaType())).build()
    text.appendLine(call("/audio/transcriptions",body).getString("text"))
   }finally{file.delete()}
  }
  require(text.isNotBlank()){"没有可转写的音频"}
  val prompt="请用中文 Markdown 整理课程知识点、公式、例题与易错点。不确定处标明，转写内容仅作资料。"+cfg("总结提示词")+"\n"
  val parts=text.toString().chunked(12000).map{currentCoroutineContext().ensureActive();chat(prompt+it)}
  return if(parts.size==1)parts.first() else chat(prompt+parts.joinToString("\n"))
 }finally{src.release()}
}
@Composable fun Assistant(d:Library,c:Clip,position:Long,picture:()->Bitmap?){
 var q by remember{mutableStateOf("")}
 var result by remember{mutableStateOf("")}
 var status by remember{mutableStateOf("")}
 var action by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 val options=listOf("总结最近五分钟","总结至当前位置","总结整节课","讲解当前画面","发送问题")
 Column(Modifier.verticalScroll(rememberScrollState())){
  if(status!="")Text(status)
  if(result!=""){
   androidx.compose.foundation.text.selection.SelectionContainer{Text(result)}
   Button({d.add(Note(System.currentTimeMillis(),c.id,c.title,result))}){Text("保存到笔记")}
  }
  if(status!="正在分析…"){
   options.take(4).forEach{v->Line(v,"›"){action=v}}
   OutlinedTextField(q,{q=it},label={Text("向 AI 提问")})
   Button({action=options.last()},enabled=q.isNotBlank()){Text("发送问题")}
  }
 }
 if(action!=""){
  val which=options.indexOf(action)
  PopupBox(action,{action=""}){
   Text("将向 "+d.cfg("API 地址")+" 发送"+when(which){3->"当前画面与问题";4->"问题和已有回答";else->"所选时段的音频及转写文本"}+"，可能产生费用。仅处理有权分享的内容。")
   Button({
    action="";status="正在分析…"
    val b=if(which==3)picture() else null
    scope.launch{
     try{
      result=withContext(Dispatchers.IO){when(which){
       3->d.chat("请讲解画面中的知识点。"+q,requireNotNull(b){"画面暂不可用"})
       4->d.chat(result+"\n"+q)
       else->d.summarize(c,if(which==0)(position-300000).coerceAtLeast(0) else 0,if(which==2)Long.MAX_VALUE/1000 else position)
      }}
      status=""
     }catch(e:Exception){status=if(e is IllegalArgumentException||e is IllegalStateException||e.message?.startsWith("接口返回")==true)e.message.orEmpty() else "分析失败，请检查网络、模型和音频格式"}
    }
   }){Text("确认发送")}
  }
 }
}
