package app.yanbo

const val REPOSITORY="YukiTsukiHana721/BloomCue"
const val REPO_URL="https://github.com/$REPOSITORY"

private fun versionParts(value:String):List<Int>?{
 if(!Regex("""v?[0-9]+\.[0-9]+\.[0-9]+""").matches(value))return null
 return value.removePrefix("v").split('.').map{it.toIntOrNull()?:return null}
}

internal fun <T> validUpgrade(release:Release,packageName:String?,expected:String,version:String?,
 code:Long,currentCode:Long,signers:Set<T>,installed:Set<T>):Boolean =
 packageName==expected && version==release.version && code>currentCode &&
 installed.isNotEmpty() && installed==signers

fun isUpgrade(tag:String,current:String):Boolean{
 val remote=versionParts(tag)?:return false
 val local=versionParts(current)?:return false
 for(i in remote.indices)if(remote[i]!=local[i])return remote[i]>local[i]
 return false
}

data class Release(val tag:String,val bytes:Long,val digest:String){
 val version=tag.removePrefix("v")
 val fileName="BloomCue-$version.apk"
 val url="$REPO_URL/releases/download/$tag/$fileName"
 init{
  require(versionParts(tag)!=null)
  require(bytes in 1L..256L*1024*1024)
  require(Regex("sha256:[0-9a-f]{64}").matches(digest))
 }
}
