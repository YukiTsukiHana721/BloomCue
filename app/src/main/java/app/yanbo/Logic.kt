package app.yanbo

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

data class Clip(val id:String,val title:String,val duration:Long=0,val group:String="",val pos:Long=0,val done:Boolean=false,val document:String=""){
 val source get()=document.ifEmpty{id}
 val order=natural(title)
}
fun Clip.startPosition()=if(duration>0&&pos>=duration)0L else pos.coerceAtLeast(0L)

internal fun reachedCompletion(position:Long,duration:Long)=duration>0&&position>=duration-duration/20

internal fun Clip.progress(position:Long,length:Long,ended:Boolean):Clip{
 if(length<=0)return this
 val time=if(ended)length else position.coerceIn(0L,length)
 return copy(duration=length,pos=time,done=done||ended||reachedCompletion(time,length))
}

internal fun List<Clip>.markWatched(ids:Set<String>,watched:Boolean)=map{
 if(it.id !in ids)it else it.copy(done=watched,
  pos=if(!watched&&reachedCompletion(it.pos,it.duration))0L else it.pos)
}

internal fun rewindMillis(mode:String,pausedMs:Long):Long{
 val seconds=mode.toIntOrNull()?:when{
  pausedMs<5000->0
  pausedMs<30000->2
  pausedMs<180000->5
  else->10
 }
 return seconds.coerceIn(0,10)*1000L
}
const val DEFAULT_SKIP_SECONDS=10
internal enum class TapAction { BACK, FORWARD, CONTROLS, CENTER }

internal fun landscapeTap(x:Float,controlsVisible:Boolean,playing:Boolean):TapAction=when{
 x in .15f.. .85f->TapAction.CENTER
 controlsVisible||!playing->TapAction.CONTROLS
 x<.15f->TapAction.BACK
 else->TapAction.FORWARD
}

data class SeekJump(val target:Long,val forward:Boolean,val label:String)
// A quarter of the screen corresponds to one configured skip, with one-second precision.
internal fun swipeSeconds(dx:Float,dy:Float,width:Int,threshold:Float,step:Int):Int{
 if(width<=0||abs(dx)<threshold||abs(dx)<abs(dy)*1.6f)return 0
 val seconds=(abs(dx)/width).coerceAtMost(1f)*4*step
 return seconds.roundToInt().coerceAtLeast(1)*if(dx<0)-1 else 1
}

fun seekJump(position:Long,duration:Long,forward:Boolean,seconds:Int=DEFAULT_SKIP_SECONDS):SeekJump{
 val delta=seconds*1000L
 val target=(position+if(forward)delta else -delta).coerceIn(0L,duration.takeIf{it>0}?:Long.MAX_VALUE)
 val moved=kotlin.math.abs(target-position)
 val amount=when{
  moved<100L->"不到 0.1"
  moved%1000L==0L->(moved/1000L).toString()
  else->java.math.BigDecimal.valueOf(moved,3).setScale(1,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
 }
 val label=when{
  moved==0L->if(forward)"已到片尾" else "已到片头"
  forward->"快进 $amount 秒"
  else->"后退 $amount 秒"
 }
 return SeekJump(target,forward,label)
}
fun List<Clip>.searchTitles(query:String):List<Clip>{
 val term=query.trim()
 return if(term.isEmpty())this else filter{it.title.contains(term,ignoreCase=true)}
}
fun unassignGroup(clips:List<Clip>,name:String)=
 clips.map{if(it.group==name)it.copy(group="") else it}
fun changeGroup(clips:List<Clip>,ids:Set<String>,group:String)=
 clips.map{if(it.id in ids)it.copy(group=group) else it}

fun removeDeleted(clips:List<Clip>,confirmed:Set<String>):List<Clip>{
 val keys=confirmed.map(::videoKey).toSet()
 return clips.filterNot{videoKey(it.id) in keys}
}

fun List<Clip>.folderMembers()=filter{it.group.isNotEmpty()}

data class ScanItem(val clip:Clip,val folder:String)
private val mediaId=Regex("""content://media/(?:external|external_primary)/video/media/(\d+)""")
private val documentId=Regex("""content://com\.android\.providers\.media\.documents/document/video(?:%3[Aa]|:)(\d+)""")
fun videoKey(id:String):String{
 val match=mediaId.matchEntire(id)?:documentId.matchEntire(id)?:return id
 return "media:"+match.groupValues[1]
}
fun mergeVideos(current:List<Clip>,selected:List<Clip>,group:String):List<Clip>{
 val result=current.toMutableList()
 val indices=current.indices.associateBy{videoKey(current[it].id)}.toMutableMap()
 for(c in selected){
  val key=videoKey(c.id)
  val i=indices[key]
  if(i==null){
   indices[key]=result.size
   result+=c.copy(group=group)
  }else{
   val prev=result[i]
   result[i]=prev.copy(title=c.title,document=c.document.ifEmpty{prev.document},group=group.ifEmpty{prev.group},duration=c.duration.takeIf{it>0}?:prev.duration)
  }
 }
 return result
}

fun pickerDate(year:Int,zeroBasedMonth:Int,day:Int):LocalDate=LocalDate.of(year,zeroBasedMonth+1,day)
private val numbers=Regex("[0-9]+")
fun natural(name:String)=numbers.replace(name.lowercase()){it.value.padStart(16,'0')}
fun stamp(ms:Long):String{
 val s=ms.coerceAtLeast(0)/1000
 return (if(s>=3600)"${s/3600}:" else "")+"%02d:%02d".format(s/60%60,s%60)
}
fun study(s:Long)=if(s>=3600)"${s/3600}小时${s/60%60}分钟" else "${s/60}分钟${s%60}秒"
internal fun playbackRate(raw:String,hold:Boolean=false):Float=
 raw.toFloatOrNull()?.takeIf{it.isFinite()}?.coerceIn(if(hold)1.5f else .25f,4f)?:if(hold)2f else 1f
internal fun skipSeconds(raw:String)=raw.toIntOrNull()?.coerceIn(5,60)?:DEFAULT_SKIP_SECONDS
internal fun targetDay(raw:String)=runCatching{LocalDate.parse(raw)}.getOrNull()?.takeIf{it.year in 1..9999}
fun countdown(date:String,today:LocalDate):String{
 val day=targetDay(date)?:return "设置目标日期"
 val n=ChronoUnit.DAYS.between(today,day)
 return when{n>0->"$n 天";n==0L->"考试加油";else->"已结束"}
}
fun choose(menu:List<String>,last:String)=menu.filter{it!=last}.randomOrNull()?:menu.firstOrNull().orEmpty()
fun mealIndex(hour:Int)=when{hour<10->0;hour<16->1;else->2}
// Pick the largest size in quarter-sp steps that fits the actual rendered line.
fun fitLineFont(maximum:Float,width:Int,measure:(Float)->Int):Float{
 var low=1
 var high=(maximum*4).toInt()
 if(measure(maximum)<=width)return maximum
 while(low<high){
  val mid=(low+high+1)/2
  if(measure(mid/4f)<=width)low=mid else high=mid-1
 }
 return low/4f
}
// The first index is the displayed dish. The rest are the unused dishes in this round.
fun nextDishes(count:Int,order:List<Int>):List<Int>{
 require(count>0)
 if(order.size>1)return order.drop(1)
 val fresh=(0 until count).shuffled().toMutableList()
 if(count>1&&fresh.first()==order.firstOrNull())java.util.Collections.swap(fresh,0,1)
 return fresh
}
fun dishOrder(count:Int,saved:String):List<Int>{
 val order=saved.split(',').mapNotNull{it.toIntOrNull()}
 if(order.isEmpty()||order.any{it !in 0 until count}||order.distinct().size!=order.size)
  return nextDishes(count,emptyList())
 return order
}
