package app.yanbo

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal enum class Journal(
 val title:String,val flower:String,val paper:Color,val ink:Color,val muted:Color,
 val accent:Color,val second:Color,val card:Color,val other:Color,val tape:Color,val rule:Color
){
 Camellia("椿庭初绽","椿花",
  Color(0xfffffaf1),Color(0xff402d29),Color(0xff81635d),Color(0xffa52833),Color(0xff2d6054),
  Color(0xfff3d6ca),Color(0xffd9e8de),Color(0xffb34044),Color(0xffb99676)),
 Lavender("紫雾临风","薰衣草",
  Color(0xfffaf8ff),Color(0xff463956),Color(0xff7a6e8b),Color(0xff77539d),Color(0xff536ba0),
  Color(0xffe9dff9),Color(0xffe0e8f6),Color(0xffb59bd3),Color(0xffa78cbc)),
 Jasmine("茉香听雨","茉莉花",
  Color(0xfff6faf4),Color(0xff254338),Color(0xff61796d),Color(0xff316748),Color(0xff616e39),
  Color(0xffd8eade),Color(0xfff1efd6),Color(0xff8fb397),Color(0xff95ab89)),
 Cherry("樱吹雪","樱花",
  Color(0xffffeff6),Color(0xff542237),Color(0xff965270),Color(0xffc12366),Color(0xff9c3564),
  Color(0xffffc6dd),Color(0xffffdcea),Color(0xffed659f),Color(0xffed8fb8)),
 Osmanthus("桂雨满庭","桂花",
  Color(0xfffff7e9),Color(0xff503a28),Color(0xff856e52),Color(0xffad581d),Color(0xff706a31),
  Color(0xffffe2b2),Color(0xffeee8c9),Color(0xffdc9f51),Color(0xffc59553)),
 Sunset("忘川暮渡","彼岸花 · 朱红",
  Color(0xfffbf4e7),Color(0xff382522),Color(0xff79554d),Color(0xffbc2012),Color(0xff71342c),
  Color(0xfff3d9c7),Color(0xffefe4d4),Color(0xffd3321c),Color(0xffb4543e)),
 Moon("霜月彼岸","彼岸花 · 黑白",
  Color(0xff0b0b0b),Color(0xfff5f5f5),Color(0xffb8b8b8),Color(0xffffffff),Color(0xffeeeeee),
  Color(0xff282828),Color(0xff191919),Color(0xff8a8a8a),Color(0xff747474));

 val palette=ThemePalette(title,accent,lerp(accent,Color.White,.54f),card,other)

 fun scheme(dark:Boolean)=palette.scheme(dark||this==Moon).let{scheme->
  when{
   this==Moon->scheme.copy(
    background=paper,surface=other,onSurface=ink,onBackground=ink,onSurfaceVariant=muted,
    primaryContainer=card,onPrimaryContainer=ink,secondaryContainer=card,onSecondaryContainer=ink,
    outlineVariant=rule.copy(.5f))
   dark->scheme
   else->scheme.copy(background=paper,onBackground=ink,onSurface=ink,
    onSurfaceVariant=lerp(muted,ink,.18f),surface=lerp(Color.White,paper,.3f))
  }
 }
}

internal val LocalJournal=staticCompositionLocalOf<Journal>{error("Missing BloomCue theme")}

// Older installations may have saved "Classic" or no choice at all.
internal fun initialJournal(saved:String?,save:(Journal)->Unit):Journal =
 Journal.entries.firstOrNull{it.name==saved} ?: Journal.entries.random().also(save)

internal fun Journal.effectFor(custom:String):String{
 if(custom in effects)return custom
 return when(this){
  Journal.Camellia->"椿花"
  Journal.Lavender->"薰衣草"
  Journal.Jasmine->"下雨"
  Journal.Osmanthus->"桂花"
  Journal.Sunset->"彼岸花"
  Journal.Moon->"星河"
  Journal.Cherry->"樱花飘落"
 }
}
