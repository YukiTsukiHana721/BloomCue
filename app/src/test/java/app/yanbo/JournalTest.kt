package app.yanbo

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class JournalTest{
 @Test fun moonKeepsDarkContrastWhenRequestedInLightMode(){
  val scheme=Journal.Moon.scheme(false)
  assertTrue(scheme.onPrimary.luminance()<scheme.primary.luminance())
  assertTrue(scheme.onSurface.luminance()>scheme.surface.luminance())
  assertTrue(scheme.onSurfaceVariant.luminance()>scheme.outlineVariant.luminance())
 }
 @Test fun journalChoices(){
  assertEquals(7,Journal.entries.map{it.title}.distinct().size)
  for(style in Journal.entries){
   assertSame(style,Journal.valueOf(style.name))
   assertEquals(style.accent,style.palette.ink)
   assertEquals(style.paper,style.scheme(style==Journal.Moon).background)
   val dark=style.scheme(true)
   assertTrue(dark.onBackground.luminance()>dark.background.luminance())
   assertEquals(style.palette.accent,dark.primary)
   if(style!=Journal.Moon)assertEquals(style.accent,style.scheme(false).primary)
  }
 }
 @Test fun firstLaunchSavesOnceAndMigratesRetiredChoices(){
  for(old in listOf(null,"Classic","","Unknown")){
   var saved=old
   var writes=0
   val first=initialJournal(saved){saved=it.name;writes++}
   assertTrue(first in Journal.entries)
   assertEquals(first.name,saved)
   assertSame(first,initialJournal(saved){writes++})
   assertEquals(1,writes)
  }
  for(style in Journal.entries){
   assertSame(style,initialJournal(style.name){error("Overwrote saved choice")})
  }
 }
 @Test fun effectsFollowStyleUnlessOverridden(){
  for(style in Journal.entries){
   assertTrue(style.effectFor("") in effects)
   assertEquals(style.effectFor(""),style.effectFor("unknown"))
   for(effect in effects.keys)assertEquals(effect,style.effectFor(effect))
  }
  assertEquals("下雨",Journal.Jasmine.effectFor(""))
  assertEquals("星河",Journal.Moon.effectFor(""))
  assertEquals("桂花",Journal.Osmanthus.effectFor(""))
 }
 @Test fun weekUsesInclusiveDatesAndZeros(){
  val today=java.time.LocalDate.of(2028,3,1)
  val week=studyWeek(today){if(it==today)90 else if(it.dayOfMonth==29)3600 else -1}
  assertEquals(7,week.size)
  assertEquals(today.minusDays(6),week.first().date)
  assertEquals(today,week.last().date)
  assertEquals(3690L,week.sumOf{it.seconds})
  assertTrue(studyWeek(today.minusWeeks(1)){0}.none{it in week})
 }
}
