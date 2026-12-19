package app.yanbo

import org.junit.Assert.*
import org.junit.Test

class ReleaseTest{
 @Test fun versionsAreNumeric(){
  assertTrue(isUpgrade("v0.4.10","0.4.9"))
  assertTrue(isUpgrade("1.0.0","0.99.99"))
  assertFalse(isUpgrade("v0.4.7","0.4.7"))
  assertFalse(isUpgrade("v0.3.99","0.4.7"))
  assertFalse(isUpgrade("v0.5.0-beta","0.4.7"))
 }
 @Test fun onlyExpectedReleasePath(){
  val hash="sha256:"+"a".repeat(64)
  assertEquals("$REPO_URL/releases/download/v0.4.8/BloomCue-0.4.8.apk",Release("v0.4.8",123,hash).url)
  for(tag in listOf("../bad","v1.2","v1.0.0-rc1","v1.0.0/other","v999999999999.0.1")){
   assertTrue(runCatching{Release(tag,10,hash)}.isFailure)
  }
  assertTrue(runCatching{Release("v1.0.0",10,"")}.isFailure)
  assertTrue(runCatching{Release("v1.0.0",Long.MAX_VALUE,hash)}.isFailure)
 }
}
