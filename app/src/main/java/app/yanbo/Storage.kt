package app.yanbo

import android.content.SharedPreferences
import org.json.JSONArray
import java.time.LocalDate

internal fun SharedPreferences.text(key:String,default:String="")=
 runCatching{getString(key,default)}.getOrNull()?:default
internal fun SharedPreferences.flag(key:String)=runCatching{getBoolean(key,false)}.getOrDefault(false)
internal fun SharedPreferences.seconds(key:String)=runCatching{getLong(key,0)}.getOrDefault(0L).coerceAtLeast(0L)

internal fun <T> decodeRows(raw:String,read:(JSONArray)->T):List<T>{
 val rows=runCatching{JSONArray(raw)}.getOrNull()?:return emptyList()
 return (0 until rows.length()).mapNotNull{i->runCatching{read(rows.getJSONArray(i))}.getOrNull()}
}

internal fun JSONArray.requiredString(i:Int)=(get(i) as String).also{require(it.isNotBlank())}
internal fun decodeClips(raw:String)=decodeRows(raw){row->
 Clip(row.requiredString(0),row.requiredString(1),row.getLong(2).coerceAtLeast(0),row.get(3) as String,
  row.getLong(4).coerceAtLeast(0),row.getBoolean(5),row.optString(6,"").takeIf{it.startsWith("content://")}.orEmpty())
}.distinctBy{it.id}

internal fun decodeNotes(raw:String)=decodeRows(raw){row->
 val crop=row.optJSONArray(4)?.let{v->runCatching{
  CropArea(v.getDouble(0).toFloat(),v.getDouble(1).toFloat(),v.getDouble(2).toFloat(),v.getDouble(3).toFloat())
 }.getOrNull()}?:CropArea()
 Note(row.getLong(0),row.get(1) as String,row.get(2) as String,row.get(3) as String,crop,
  row.optString(5,""),row.optString(6,row.getString(2)))
}.distinctBy{it.id}

internal fun legacyStats(values:Map<String,*>)=values.mapNotNull{(key,value)->
 if(key!="total" && (key.length!=10 || runCatching{LocalDate.parse(key)}.isFailure))return@mapNotNull null
 val seconds=(value as? Number)?.toLong()?.takeIf{it>=0}?:return@mapNotNull null
 key to seconds
}.toMap()

internal fun SharedPreferences.migrateStats(legacy:SharedPreferences){
 if(flag("migrated"))return
 // Keep the old values intact. The marker and all missing dates land in one atomic edit.
 val edit=edit()
 legacyStats(legacy.all).forEach{(key,value)->if(!contains(key))edit.putLong(key,value)}
 edit.putBoolean("migrated",true).apply()
}
