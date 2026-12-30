package app.yanbo

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.net.InetAddress

internal class DownloadProblem(message:String):IOException(message)

internal sealed interface DownloadSource{
 data class Link(val url:HttpUrl):DownloadSource
 data class Magnet(val value:String):DownloadSource
 data class Seed(val uri:String):DownloadSource
}

private val hexHash=Regex("[0-9a-fA-F]{40}")
private val magnetHash=Regex("urn:(btih:([a-f0-9]{40}|[a-z2-7]{32})|btmh:1220[a-f0-9]{64})",RegexOption.IGNORE_CASE)
internal fun parseDownload(text:String):DownloadSource?{
 val input=text.trim()
 if(input.length !in 1..8192 || input.any{it.isISOControl()})return null
 if(hexHash.matches(input))return DownloadSource.Magnet("magnet:?xt=urn:btih:$input")
 if(input.startsWith("magnet:?",ignoreCase=true)){
  val query=input.substringAfter('?')
  val parsed="https://localhost/?$query".toHttpUrlOrNull()?:return null
  if(parsed.queryParameterValues("xt").none{it!=null&&magnetHash.matches(it)})return null
  return DownloadSource.Magnet("magnet:?$query")
 }
 val url=input.toHttpUrlOrNull()?:return null
 if(url.username.isNotEmpty()||url.password.isNotEmpty())return null
 return DownloadSource.Link(url)
}

private val types=mapOf(
 "mp4" to "video/mp4","m4v" to "video/x-m4v","mkv" to "video/x-matroska",
 "webm" to "video/webm","mov" to "video/quicktime","avi" to "video/x-msvideo",
 "3gp" to "video/3gpp","ts" to "video/mp2t","mpeg" to "video/mpeg","mpg" to "video/mpeg",
 "flv" to "video/x-flv","wmv" to "video/x-ms-wmv","m2ts" to "video/mp2t")
internal fun videoMime(name:String)=types[name.substringAfterLast('.',"").lowercase()]
internal fun videoName(raw:String,mime:String):String{
 val name=raw.substringAfterLast('/').substringAfterLast('\\')
  .replace(Regex("""[\p{Cntrl}\p{Cf}:*?"<>|]"""),"_").trim(' ','.')
 val extension=if(videoMime(name)!=null)name.substringAfterLast('.').lowercase()
  else types.entries.firstOrNull{it.value==mime}?.key?:"mp4"
 val suffix=name.substringAfterLast('.',"").lowercase()
 val strip=suffix in types || suffix in setOf("apk","exe","html","htm","zip","torrent","m3u8","mpd")
 val stem=(if(strip)name.substringBeforeLast('.') else name).take(60).trim().ifBlank{"BloomCue"}
 return "$stem.$extension"
}

internal fun sourceName(url:HttpUrl,disposition:String?):String{
 val header=disposition.orEmpty()
 val encoded=Regex("""(?i)filename\*\s*=\s*UTF-8'[a-z0-9-]*'([^;]+)""").find(header)?.groupValues?.get(1)
 val plain=Regex("""(?i)filename\s*=\s*"?([^";]+)""").find(header)?.groupValues?.get(1)
 return encoded?.let{runCatching{java.net.URLDecoder.decode(it.replace("+","%2B"),"UTF-8")}.getOrNull()}
  ?:plain?:url.pathSegments.last()
}

internal data class Transfer(val status:String,val bytes:Long=0,val total:Long=0,val running:Boolean=true,val count:Int=0){
 val fraction get()=if(total>0)(bytes.toFloat()/total).coerceIn(0f,1f) else null
}

internal fun publicAddress(ip:InetAddress):Boolean{
 if(ip.isAnyLocalAddress||ip.isLoopbackAddress||ip.isLinkLocalAddress||ip.isSiteLocalAddress||ip.isMulticastAddress)return false
 val bytes=ip.address
 val first=bytes[0].toInt() and 255
 val second=bytes[1].toInt() and 255
 if(bytes.size==4)return first!=0&&first<240&&!(first==100&&second in 64..127)
 if(first and 0xfe==0xfc)return false
 // IPv4-compatible and well-known NAT64 addresses can embed local IPv4 destinations.
 if(bytes.take(12).all{it==0.toByte()} ||
    (first==0&&second==100&&bytes[2]==(-1).toByte()&&bytes[3]==(-101).toByte()&&bytes.slice(4..11).all{it==0.toByte()}))
  return publicAddress(InetAddress.getByAddress(bytes.copyOfRange(12,16)))
 return true
}

internal fun allowedRedirect(from:HttpUrl,to:HttpUrl)=
 (!from.isHttps||to.isHttps)&&to.username.isEmpty()&&to.password.isEmpty()
