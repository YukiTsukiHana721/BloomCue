package app.yanbo

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class LauncherIconTest{
 @Test fun everyThemeHasOneDistinctLauncherWithTheSameTarget(){
  val root=File("src/main")
  val xml=DocumentBuilderFactory.newInstance().newDocumentBuilder()
  val doc=xml.parse(File(root,"AndroidManifest.xml"))
  val aliases=doc.getElementsByTagName("activity-alias")
  val entries=(0 until aliases.length).map{aliases.item(it) as Element}
  val activities=doc.getElementsByTagName("activity")
  val entry=(0 until activities.length).map{activities.item(it) as Element}
   .single{it.getAttribute("android:name")==".LauncherEntry"}
  assertTrue(entry.hasAttribute("android:taskAffinity"))
  assertEquals("",entry.getAttribute("android:taskAffinity"))
  assertEquals("true",entry.getAttribute("android:excludeFromRecents"))
  assertEquals(Journal.entries.size,entries.size)
  assertEquals(Journal.entries.size,doc.getElementsByTagName("category").length)
  assertEquals("Lavender",entries.single{it.getAttribute("android:enabled")=="true"}
   .getAttribute("android:name").substringAfterLast('.'))
  val illustrations=mutableSetOf<Int>()
  for(theme in Journal.entries){
   val alias=entries.single{it.getAttribute("android:name").endsWith(".launcher.${theme.name}")}
   assertEquals(".LauncherEntry",alias.getAttribute("android:targetActivity"))
   val name=theme.name.lowercase()
   assertEquals("@drawable/launcher_$name",alias.getAttribute("android:icon"))
   val icon=xml.parse(File(root,"res/drawable/launcher_$name.xml"))
   val layer=icon.getElementsByTagName("foreground").item(0) as Element
   assertEquals("@drawable/flower_$name",layer.getAttribute("android:drawable"))
   val bytes=File(root,"res/drawable-nodpi/flower_$name.webp").readBytes()
   assertEquals("WEBP",String(bytes,8,4,Charsets.US_ASCII))
   assertTrue(illustrations.add(bytes.contentHashCode()))
  }
 }
}
