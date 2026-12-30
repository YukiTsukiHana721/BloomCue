package app.yanbo

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class DishTest {
 @Test fun everyDishHasItsOwnIllustration(){
  assertEquals(listOf(40,40,40),dishes.map{it.size})
  val all=dishes.flatten()
  assertEquals(120,all.map{it.name}.distinct().size)
  assertEquals(120,all.map{it.sheet to it.tile}.distinct().size)
  val fingerprints=mutableSetOf<Int>()
  for((sheet,items) in all.groupBy{it.sheet}){
   val data=File("src/main/assets/meals/$sheet.webp").readBytes()
   assertTrue(fingerprints.add(data.contentHashCode()))
   assertEquals("RIFF",String(data,0,4,Charsets.US_ASCII))
   assertEquals("WEBPVP8 ",String(data,8,8,Charsets.US_ASCII))
   val header=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
   val width=header.getShort(26).toInt() and 0x3fff
   val height=header.getShort(28).toInt() and 0x3fff
   assertEquals(1402,width)
   assertEquals(1122,height)
   val tiles=mutableSetOf<List<Int>>()
   for(dish in items){
    val region=dish.region(width,height)
    assertTrue(tiles.add(region.toList()))
    val (left,top,right,bottom)=region
    assertTrue(dish.name,left>=0&&top>=0&&right<=width&&bottom<=height)
    assertTrue(dish.name,right-left>=150&&bottom-top>=150)
   }
  }
 }
}
