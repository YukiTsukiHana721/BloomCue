package app.yanbo

import java.io.File
import java.io.DataInputStream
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
   val data=File("src/main/assets/meals/$sheet.png").readBytes()
   assertTrue(fingerprints.add(data.contentHashCode()))
   val (width,height)=DataInputStream(data.inputStream()).use{
    assertEquals(0x89504e47.toInt(),it.readInt())
    it.skipBytes(12)
    it.readInt() to it.readInt()
   }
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
