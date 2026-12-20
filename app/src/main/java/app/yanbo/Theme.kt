package app.yanbo

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// Use a lighter shade on dark surfaces, including the video controls.
data class ThemePalette(
 val name:String,val ink:Color,val accent:Color,val tint:Color,val alternate:Color
){
 fun scheme(dark:Boolean)=if(dark){
  val background=lerp(Color(0xff151517),ink,.08f)
  val container=lerp(background,ink,.43f)
  darkColorScheme(primary=accent,onPrimary=background,secondary=accent,onSecondary=background,
   background=background,surface=lerp(background,accent,.055f),surfaceTint=accent,
   primaryContainer=container,onPrimaryContainer=Color.White,
   secondaryContainer=container,onSecondaryContainer=tint)
 }else{
  val text=lerp(Color(0xff242329),ink,.12f)
  lightColorScheme(primary=ink,onPrimary=Color.White,secondary=ink,onSecondary=Color.White,
   background=lerp(Color.White,tint,.23f),surface=Color.White,surfaceTint=Color.White,
   onBackground=text,onSurface=text,onSurfaceVariant=lerp(Color(0xff555458),ink,.23f),
   primaryContainer=tint,onPrimaryContainer=lerp(ink,Color.Black,.23f),
   secondaryContainer=tint,onSecondaryContainer=lerp(ink,Color.Black,.23f),
   outlineVariant=lerp(tint,Color.Gray,.12f),outline=lerp(Color.Gray,ink,.28f))
 }
}

val themePalettes=listOf(
 ThemePalette("樱花粉",Color(0xff984060),Color(0xffffb4ca),Color(0xffffe5ee),Color(0xfff4edf8)),
 ThemePalette("晴空蓝",Color(0xff235f9b),Color(0xff96ceff),Color(0xffdeedff),Color(0xffe6f5fa)),
 ThemePalette("薄荷绿",Color(0xff196b53),Color(0xff92e4c2),Color(0xffd8f5e8),Color(0xffeaf6e3)),
 ThemePalette("薰衣草紫",Color(0xff6b49a3),Color(0xffd4b7ff),Color(0xffede4ff),Color(0xffefedff)),
 ThemePalette("蜜桃橙",Color(0xff9a4d1a),Color(0xffffba87),Color(0xffffe7d6),Color(0xfffff1da)),
 ThemePalette("石墨灰",Color(0xff455260),Color(0xffd1dbe6),Color(0xffe5eaf0),Color(0xffeef0f2))
)

fun paletteFor(name:String)=themePalettes.firstOrNull{it.name==name}?:themePalettes.first()
