package app.yanbo

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class StorageTest {
 @Test fun malformedRowsAreIsolated(){
  assertTrue(decodeClips("[").isEmpty())
  val rows=decodeClips("""[[],null,[1,"bad",0,"",0,false],["uri","lesson",7,"class",4,true],["id","bad","?", "",0,false]]""")
  assertEquals(listOf(Clip("uri","lesson",7,"class",4,true)),rows)
  val notes=decodeNotes("""[null,[1,"a","old","text"],[2,"b","new","",[-2,0,3,4],"math","lesson"]]""")
  assertEquals(listOf("old","lesson"),notes.map{it.lesson})
  assertEquals(CropArea(),notes.last().crop)
 }
 @Test fun onlyStudyHistoryIsMigrated(){
  val old=mapOf("2024-02-29" to 54L,"total" to 130L,"2023-02-29" to 5L,"clips" to "[]","2024-02-28" to -2L)
  assertEquals(mapOf("2024-02-29" to 54L,"total" to 130L),legacyStats(old))
  assertEquals("设置目标日期",countdown("2023-02-29",LocalDate.now()))
 }
 @Test fun safeOptions(){
  assertEquals(1f,playbackRate("NaN"))
  assertEquals(2f,playbackRate("oops",true))
  assertEquals(.25f,playbackRate("-2"))
  assertEquals(4f,playbackRate("7"))
  assertEquals(10,skipSeconds("bad"))
  assertEquals(60,skipSeconds("999"))
 }
 @Test fun updateRequiresCompleteSignerSetAndNewerLongVersion(){
  val release=Release("v1.0.0",100,"sha256:"+"0".repeat(64))
  fun valid(code:Long,certs:Set<String>,name:String="app")=validUpgrade(release,name,"app","1.0.0",code,28,certs,setOf("a","b"))
  assertTrue(valid(1L shl 33,setOf("b","a")))
  assertFalse(valid(28,setOf("a","b")))
  assertFalse(valid(29,setOf("b")))
  assertFalse(valid(29,setOf("a","b"),"other"))
 }
}
