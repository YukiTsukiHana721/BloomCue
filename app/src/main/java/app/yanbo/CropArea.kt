package app.yanbo

import kotlin.math.abs
import kotlin.math.roundToInt

// Normalized source coordinates, independent of the screen and thumbnail size.
data class CropArea(val left:Float=0f,val top:Float=0f,val right:Float=1f,val bottom:Float=1f){
 init{require(left>=0&&top>=0&&right<=1&&bottom<=1&&left<right&&top<bottom)}
 fun pixels(width:Int,height:Int):IntArray{
  require(width>0&&height>0){"无效的图片尺寸"}
  val x=(left*width).roundToInt().coerceIn(0,width-1)
  val y=(top*height).roundToInt().coerceIn(0,height-1)
  return intArrayOf(x,y,(right*width).roundToInt().coerceIn(x+1,width)-x,
   (bottom*height).roundToInt().coerceIn(y+1,height)-y)
 }

 // Start a fresh rectangle, resize a nearby edge or move the entire selection.
 fun drag(x:Float,y:Float,dx:Float,dy:Float,hitX:Float,hitY:Float):CropArea{
  if(!x.isFinite()||!y.isFinite()||!dx.isFinite()||!dy.isFinite()||
   !hitX.isFinite()||!hitY.isFinite()||hitX<=0f||hitY<=0f)return this
  val hx=minOf(hitX,(right-left)*.35f)
  val hy=minOf(hitY,(bottom-top)*.35f)
  val near=x in left-hx..right+hx&&y in top-hy..bottom+hy
  val l=near&&abs(x-left)<=hx
  val r=near&&abs(x-right)<=hx
  val t=near&&abs(y-top)<=hy
  val b=near&&abs(y-bottom)<=hy
  val minW=minOf(hitX,.08f,right-left)
  val minH=minOf(hitY,.08f,bottom-top)
  if(l||r||t||b)return CropArea(
   if(l)(left+dx).coerceIn(0f,right-minW) else left,
   if(t)(top+dy).coerceIn(0f,bottom-minH) else top,
   if(r)(right+dx).coerceIn(left+minW,1f) else right,
   if(b)(bottom+dy).coerceIn(top+minH,1f) else bottom
  )
  if(near&&this!=CropArea()){
   val mx=dx.coerceIn(-left,1f-right)
   val my=dy.coerceIn(-top,1f-bottom)
   return CropArea(left+mx,top+my,right+mx,bottom+my)
  }
  val x1=minOf(x,x+dx).coerceIn(0f,1f-minW)
  val y1=minOf(y,y+dy).coerceIn(0f,1f-minH)
  return CropArea(x1,y1,maxOf(x,x+dx).coerceIn(x1+minW,1f),maxOf(y,y+dy).coerceIn(y1+minH,1f))
 }
}
