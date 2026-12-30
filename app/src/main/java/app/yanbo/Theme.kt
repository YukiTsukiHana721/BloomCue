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
   onSurfaceVariant=lerp(Color(0xffd0cfd3),accent,.14f),
   outline=lerp(Color(0xff99989e),accent,.14f),outlineVariant=lerp(Color(0xff47474e),accent,.10f),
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
