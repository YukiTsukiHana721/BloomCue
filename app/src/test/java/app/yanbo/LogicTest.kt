package app.yanbo

import org.junit.Test
import org.junit.Assert.assertEquals
import java.time.LocalDate

class LogicTest{
 @Test fun shotFoldersAndNamesSurviveEdits(){
  val root=java.nio.file.Files.createTempDirectory("bloom-shots").toFile()
  try{
   val shot=Note(111,"a","第一讲.mp4")
   val old=java.io.File(root,"111.png").apply{writeText("sample")}
   val first=screenshotFile(root,shot)
   check(!old.exists())
   assertEquals("sample",first.readText())
   val rename=shot.copy(title="二次函数")
   assertEquals(first,screenshotFile(root,rename))
   assertEquals(first.parentFile,screenshotFile(root,shot.copy(id=112)).parentFile)
   check(first.parentFile!=screenshotFile(root,shot.copy(clip="b")).parentFile)
   assertEquals("第一讲.mp4 · 二次函数",rename.exportHeading())
   check(rename.exportPath().contains("二次函数"))
   check(".." !in shot.copy(title="../x").exportPath())
   assertEquals("截图 2",nextShotTitle(listOf(shot),"a"))
   assertEquals("截图 1",nextShotTitle(listOf(shot),"b"))
  }finally{root.deleteRecursively()}
 }
 @Test fun cropUsesSourceCoordinatesEvenOnScaledPreviews(){
  val box=CropArea().drag(.8f,.75f,-.6f,-.5f,.04f,.06f)
  assertEquals(listOf(200,150,600,300),box.pixels(1000,600).toList())
  assertEquals(listOf(50,38,150,75),box.pixels(250,150).toList())
  assertEquals(listOf(0,0,1000,600),CropArea().pixels(1000,600).toList())
 }
 @Test fun croppedRegionCanMoveAndResizeWithoutLeavingImage(){
  val box=CropArea(.2f,.2f,.8f,.8f)
  val moved=box.drag(.5f,.5f,2f,-2f,.05f,.05f)
  assertEquals(listOf(40,0,60,60),moved.pixels(100,100).toList())
  val corner=box.drag(.2f,.2f,-2f,-2f,.05f,.05f)
  assertEquals(listOf(0,0,80,80),corner.pixels(100,100).toList())
  val edge=box.drag(.8f,.5f,-2f,0f,.05f,.05f)
  assertEquals(listOf(20,20,5,60),edge.pixels(100,100).toList())
  assertEquals(listOf(0,0,1,1),edge.pixels(1,1).toList())
 }
 @Test fun horizontalSwipeScalesWithDistanceAndConfiguredStep(){
  assertEquals(10,swipeSeconds(250f,0f,1000,32f,10))
  assertEquals(-10,swipeSeconds(-500f,25f,2000,64f,10))
  assertEquals(30,swipeSeconds(500f,50f,1000,32f,15))
  assertEquals(60000L,seekJump(52000,60000,true,swipeSeconds(250f,0f,1000,32f,10)).target)
 }
 @Test fun incidentalMovementDoesNotSeek(){
  assertEquals(0,swipeSeconds(31f,0f,1000,32f,10))
  assertEquals(0,swipeSeconds(10f,170f,1000,32f,10))
  assertEquals(0,swipeSeconds(-100f,90f,1000,32f,10))
  assertEquals(0,swipeSeconds(0f,0f,1000,32f,10))
 }
 @Test fun singleTapSeekIsLimitedToOuterFifteenPercent(){
  assertEquals(TapAction.BACK,landscapeTap(.149f,false,true))
  assertEquals(TapAction.FORWARD,landscapeTap(.851f,false,true))
  for(x in listOf(.15f,.25f,.5f,.75f,.85f)){
   assertEquals(TapAction.CENTER,landscapeTap(x,false,true))
  }
 }
 @Test fun edgeTapsCannotSeekWhenPausedOrControlsVisible(){
  for(x in listOf(.05f,.95f)){
   assertEquals(TapAction.CONTROLS,landscapeTap(x,true,true))
   assertEquals(TapAction.CONTROLS,landscapeTap(x,false,false))
   assertEquals(TapAction.CONTROLS,landscapeTap(x,true,false))
  }
 }
 @Test fun sideTapsUseConfiguredStepAndReportActualDistance(){
  assertEquals(SeekJump(25000,true,"快进 10 秒"),seekJump(15000,60000,true))
  assertEquals(SeekJump(5000,false,"后退 10 秒"),seekJump(15000,60000,false))
  assertEquals(SeekJump(30000,true,"快进 15 秒"),seekJump(15000,60000,true,15))
  assertEquals(SeekJump(0,false,"后退 2.5 秒"),seekJump(2500,60000,false))
  assertEquals(SeekJump(60000,true,"快进 3 秒"),seekJump(57000,60000,true))
  assertEquals("已到片头",seekJump(0,60000,false).label)
  assertEquals("已到片尾",seekJump(60000,60000,true).label)
 }
 @Test fun episodeSearchKeepsOrderAndProgress(){
  val clips=listOf(Clip("1","课程 01.MP4",done=true),Clip("2","复习",group="课程"),Clip("3","课程 02.mp4",pos=500))
  val results=listOf(clips.first(),clips.last())
  assertEquals(results,clips.searchTitles(" 课程 "))
  assertEquals(results,clips.searchTitles("Mp4"))
  assertEquals(clips,clips.searchTitles("  "))
  assertEquals(emptyList<Clip>(),clips.searchTitles("03"))
 }
 @Test fun titleOrderHandlesNumbersAndRenames(){
  val lesson=Clip("1","课程10")
  val next=Clip("2","课程2")
  assertEquals(listOf(next,lesson),listOf(lesson,next).sortedBy{it.order})
  val renamed=lesson.copy(title="课程1")
  assertEquals(listOf(renamed,next),listOf(next,renamed).sortedBy{it.order})
 }
 @Test fun deletingCategoryPreservesVideosAndProgress(){
  val lesson=Clip("1","第一课",60000L,"数学",12000L)
  val finished=Clip("2","第二课",90000L,"数学",90000L,true)
  val other=Clip("3","第三课",group="英语")
  val clips=listOf(lesson,finished,other)
  assertEquals(listOf(lesson.copy(group=""),finished.copy(group=""),other),unassignGroup(clips,"数学"))
  assertEquals(clips,unassignGroup(clips,"空分类"))
 }
 @Test fun resumeUnfinishedClips(){
  val clip=Clip("1","第一课",duration=60000L,pos=12000L)
  assertEquals(12000L,clip.startPosition())
  assertEquals(12000L,clip.copy(done=true).startPosition())
  assertEquals(0L,Clip("2","第二课").startPosition())
 }
 @Test fun completionKeepsTheTailPlayable(){
  val c=Clip("1","一")
  check(!reachedCompletion(0,0))
  check(!c.progress(56999,60000,false).done)
  val tail=c.progress(57000,60000,false)
  check(tail.done)
  assertEquals(57000L,tail.startPosition())
  check(tail.progress(5000,60000,false).done)
  assertEquals(0L,tail.progress(59920,60000,true).startPosition())
 }
 @Test fun manualMarksAreScopedAndReversible(){
  val a=Clip("1","A",60000,pos=58000,done=true)
  val b=Clip("2","B",60000,pos=32000)
  val list=listOf(a,b)
  assertEquals(listOf(a,b.copy(done=true)),list.markWatched(setOf("2"),true))
  assertEquals(listOf(a.copy(pos=0,done=false),b),list.markWatched(setOf("1","2"),false))
 }
 @Test fun smartAndFixedRewind(){
  assertEquals(listOf(0L,2000L,2000L,5000L,5000L,10000L),
   listOf(4999L,5000L,29999L,30000L,179999L,180000L).map{rewindMillis("智能",it)})
  assertEquals(3000L,rewindMillis("3",100))
  assertEquals(0L,rewindMillis("0",500000))
 }
 @Test fun dateIsSavedBeforeNavigation(){
  var stored=""
  val state=SavedOption(stored){stored=it}
  var setting by state
  val home by state
  setting=pickerDate(2028,1,29).toString()
  assertEquals("2028-02-29",stored)
  assertEquals(stored,home)
  val reloaded by SavedOption(stored){error("unexpected write")}
  assertEquals("1 天",countdown(reloaded,LocalDate.of(2028,2,28)))
  assertEquals("2027-12-18",pickerDate(2027,11,18).toString())
 }
 @Test fun selectionOnly(){
  val found=listOf(Clip("1","第一课"),Clip("2","第二课"))
  assertEquals(emptyList<Clip>(),mergeVideos(emptyList(),emptyList(),"数学"))
  assertEquals(listOf(Clip("2","第二课",group="数学")),mergeVideos(emptyList(),found.takeLast(1),"数学"))
 }
 @Test fun duplicateKeepsProgressAndNotesKey(){
  val saved=Clip("content://com.android.providers.media.documents/document/video%3A51","课",60000,"英语",24000)
  val scan=Clip("content://media/external/video/media/51","课")
  val alt=scan.copy(id="content://media/external_primary/video/media/51")
  assertEquals(listOf(saved.copy(group="数学")),mergeVideos(listOf(saved),listOf(scan,alt),"数学"))
  assertEquals(2,mergeVideos(listOf(saved),listOf(scan.copy(id="other")),"数学").size)
 }
 @Test fun differentSayingOnRefresh(){
  assertEquals(sayings.size,sayings.map{it.original}.distinct().size)
  for(entry in sayings){
   check(entry.chinese.isNotBlank()&&entry.source.isNotBlank())
   check(nextSaying(entry.original)!=entry)
  }
  check(nextSaying("旧版谚语") in sayings)
 }
 @Test fun quoteLineOrder(){
  assertEquals(30,sayings.count{it.translation!=null})
  assertEquals(6,sayings.count{it.translation==null})
  for(q in sayings){
   val lines=listOfNotNull(q.original,q.translation)
   check(lines.all{it.isNotBlank()&&!it.contains('\n')})
   if(q.english==null)assertEquals(listOf(q.chinese),lines)
   else assertEquals(listOf(q.english,q.chinese),lines)
  }
  assertEquals(null,Saying("山月"," ","出处").translation)
 }
 @Test fun fitLinesIndependently(){
  assertEquals(15f,fitLineFont(15f,310){(it*12).toInt()})
  assertEquals(7.75f,fitLineFont(15f,310){(it*40).toInt()})
  assertEquals(13f,fitLineFont(13f,310){(it*20).toInt()})
 }
 @Test fun dates(){
  val now=LocalDate.of(2028,2,28)
  assertEquals("2 天",countdown("2028-03-01",now))
  assertEquals("考试加油",countdown("2028-02-28",now))
  assertEquals("已结束",countdown("2028-02-27",now))
  assertEquals("设置目标日期",countdown("",now))
 }
 @Test fun order(){
  assertEquals(listOf("1","2","10"),listOf("10","2","1").sortedBy(::natural))
 }
 @Test fun times(){
  assertEquals("1:01:01",stamp(3661000))
  assertEquals("1小时1分钟",study(3661))
 }
 @Test fun meals(){
  assertEquals(listOf(0,1,1,2),listOf(9,10,15,16).map(::mealIndex))
  assertEquals("米饭",choose(listOf("面","米饭"),"面"))
  assertEquals("",choose(emptyList(),""))
 }
 @Test fun dishRoundsAndResume(){
  var order=dishOrder(40,"")
  var previous=-1
  repeat(12){
   val seen=mutableSetOf<Int>()
   repeat(40){
    val current=order.first()
    check(current!=previous&&seen.add(current))
    previous=current
    assertEquals(order,dishOrder(40,order.joinToString(",")))
    order=nextDishes(40,order)
   }
   assertEquals((0..39).toSet(),seen)
  }
  assertEquals(40,dishOrder(40,"300,-1").size)
 }
 @Test fun categoryChangesPreserveFileAndProgress(){
  val a=Clip("a","第一节",50000,"数学",15000)
  val b=Clip("b","第二节",10000,"数学",10000,true)
  val moved=changeGroup(listOf(a,b),setOf("a"),"英语")
  assertEquals(listOf(a.copy(group="英语"),b),moved)
  val removed=changeGroup(moved,setOf("a","b"),"")
  assertEquals(listOf(a.copy(group=""),b.copy(group="")),removed)
 }
 @Test fun folderRemovalOnlyAffectsSelectedMembers(){
  val a=Clip("a","第一课",60000,"数学",15000)
  val b=Clip("b","第二课",60000,"",20000)
  val c=Clip("c","第三课",60000,"英语",60000,true)
  val other=Clip("d","第四课",60000,"数学")
  val selected=listOf(a,b,c)
  assertEquals(listOf(a,c),selected.folderMembers())
  assertEquals(emptyList<Clip>(),listOf(b).folderMembers())
  val ids=selected.folderMembers().map{it.id}.toSet()
  assertEquals(listOf(a.copy(group=""),b,c.copy(group=""),other),changeGroup(selected+other,ids,""))
 }
 @Test fun localDeleteOnlyRemovesConfirmedFilesAcrossFolders(){
  val a=Clip("a","第一课",group="数学")
  val b=Clip("b","第二课")
  val c=Clip("c","第三课",group="英语")
  assertEquals(listOf(c),removeDeleted(listOf(a,b,c),setOf("a","b")))
 }
 @Test fun cancelledAndPartialLocalDeletesKeepRemainingVideos(){
  val list=listOf(Clip("a","a"),Clip("b","b"))
  assertEquals(list,removeDeleted(list,emptySet()))
  assertEquals(list.takeLast(1),removeDeleted(list,setOf("a")))
 }
}
