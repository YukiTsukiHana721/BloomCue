package app.yanbo

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Some launchers close a task rooted at an alias when that alias is disabled.
// Put the real UI in its own stable task, independent of the selected flower.
class LauncherEntry:Activity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  startActivity(Intent.makeMainActivity(ComponentName(this,MainActivity::class.java))
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
  finish()
 }
}

private val launcherLock=Mutex()

// Never disable the actual activity. Publish a new launcher entry before retiring
// the old one on phones that do not support atomic component changes.
internal suspend fun Context.syncLauncherIcon(theme:Journal)=launcherLock.withLock{
 withContext(Dispatchers.IO){
  val pm=packageManager
  val changes=Journal.entries.mapNotNull{style->
   val name=ComponentName(packageName,"$packageName.launcher.${style.name}")
   val enabled=when(pm.getComponentEnabledSetting(name)){
    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT->style==Journal.Lavender
    PackageManager.COMPONENT_ENABLED_STATE_ENABLED->true
    else->false
   }
   if(enabled==(style==theme))null else name to if(style==theme)
    PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
  }
  if(changes.isEmpty())return@withContext
  val flags=PackageManager.DONT_KILL_APP
  if(Build.VERSION.SDK_INT>=33){
   pm.setComponentEnabledSettings(changes.map{(name,state)->
    PackageManager.ComponentEnabledSetting(name,state,flags)
   })
  }else{
   for((name,state) in changes.sortedByDescending{it.second==PackageManager.COMPONENT_ENABLED_STATE_ENABLED}){
    pm.setComponentEnabledSetting(name,state,flags)
   }
  }
 }
}
