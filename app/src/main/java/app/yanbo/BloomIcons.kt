package app.yanbo

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** All paths share a 24 dp viewport. Icon supplies the current theme's tint. */
object BloomIcons {
 private val paint=SolidColor(Color.Black)
 private fun icon(name:String,outline:String="",solid:String="",weight:Float=1.85f):ImageVector {
  val vector=ImageVector.Builder(name,24.dp,24.dp,24f,24f)
  if(outline.isNotEmpty())vector.addPath(
   pathData=addPathNodes(outline),stroke=paint,strokeLineWidth=weight,
   strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round
  )
  if(solid.isNotEmpty())vector.addPath(
   pathData=addPathNodes(solid),fill=paint,pathFillType=PathFillType.EvenOdd
  )
  return vector.build()
 }

 private const val play="M9.5 9.2 Q9.5 7.8 10.8 8.5 L15.4 11.2 Q16.8 12 15.4 12.8 L10.8 15.5 Q9.5 16.2 9.5 14.8 Z"
 private const val folder="M2.4 8.4 Q2.4 4 6.8 4 H8.1 Q9.6 4 10.6 5.2 L11.4 6.1 Q12 6.9 13.5 6.9 H17.1 Q21.6 6.9 21.6 11.4 V15.8 Q21.6 20.4 17 20.4 H7 Q2.4 20.4 2.4 15.8 Z"
 private const val padlock="M4.2 13.4 Q4.2 9.5 8.1 9.5 H15.9 Q19.8 9.5 19.8 13.4 V17.6 Q19.8 21.5 15.9 21.5 H8.1 Q4.2 21.5 4.2 17.6 Z M12 14.2 V16.8 "

 val Video=icon("Video","M2.5 10 Q2.5 3.5 9 3.5 H15 Q21.5 3.5 21.5 10 V14 Q21.5 20.5 15 20.5 H9 Q2.5 20.5 2.5 14 Z",play)
 val Notes=icon("Notes","M4 8 Q4 2.8 9.2 2.8 H15.3 Q20.5 2.8 20.5 8 V16 Q20.5 21.2 15.3 21.2 H9.2 Q4 21.2 4 16 Z M2.4 8.4 H5.7 M2.4 15.6 H5.7 M9.8 9.8 H15.4 M9.8 14 H13.6")
 val Meal=icon("Meal","M3.7 10 H20.3 Q21.8 10 21.4 11.6 C20.3 16.8 17.3 19 12 19 C6.7 19 3.7 16.8 2.6 11.6 Q2.2 10 3.7 10 Z M8.2 20.8 H15.8 M7 6.9 C5.5 5.4 8.2 4.8 7 3.4 M12 6.8 C10.4 5.3 13.6 4.2 12 2.4 M17 6.9 C15.5 5.4 18.2 4.8 17 3.4")
 val Folder=icon("Folder",folder+" M7.3 12.2 H12.8")
 val Download=icon("Download","M12 3 V15 M7 10 L12 15 L17 10 M3 15 V17 Q3 21 7 21 H17 Q21 21 21 17 V15")
 val Settings=icon("Settings","M3 7.3 H6 M12 7.3 H21 M3 16.7 H12 M18 16.7 H21 M12 7.3 A3 3 0 1 1 6 7.3 A3 3 0 1 1 12 7.3 Z M18 16.7 A3 3 0 1 1 12 16.7 A3 3 0 1 1 18 16.7 Z")

 val Math=icon("Math","M18.2 6.5 V5 Q18.2 3.5 16.7 3.5 H6.9 Q4.7 3.5 6.1 5.4 L11.1 11.2 Q11.8 12 11.1 12.8 L6.1 18.6 Q4.7 20.5 6.9 20.5 H16.7 Q18.2 20.5 18.2 19 V17.5",weight=2.2f)
 val School=icon("School","M2.7 8 L10.6 4.1 Q12 3.4 13.4 4.1 L21.3 8 Q22.8 8.8 21.3 9.6 L13.4 13.5 Q12 14.2 10.6 13.5 L2.7 9.6 Q1.2 8.8 2.7 8 Z M5.6 11.4 V15.7 C5.6 20.1 18.4 20.1 18.4 15.7 V11.4 M21.5 9.2 V15.4")
 val Book=icon("Book","M12 6 Q8.8 3.7 4.3 4.4 Q2.5 4.7 2.5 6.7 V16.8 Q2.5 18.5 4.3 18.3 Q8.8 17.6 12 20 Q15.2 17.6 19.7 18.3 Q21.5 18.5 21.5 16.8 V6.7 Q21.5 4.7 19.7 4.4 Q15.2 3.7 12 6 V20")
 val Science=icon("Science","M8 3 H16 M9.3 3 V9 L4.3 17.1 Q2.1 21 6.6 21 H17.4 Q21.9 21 19.7 17.1 L14.7 9 V3 M6.8 13.3 Q9 12.4 12 13.8 Q15 15.2 17.3 13.4")
 val Categories=listOf(Math,School,Book,Science)

 val Library=icon("Library","M2.7 12 Q2.7 7.3 7.4 7.3 H16.6 Q21.3 7.3 21.3 12 V16.5 Q21.3 21.2 16.6 21.2 H7.4 Q2.7 21.2 2.7 16.5 Z M6.4 3.6 H17.6","M10 11.9 Q10 10.8 11 11.3 L15 13.6 Q16 14.3 15 14.9 L11 17.2 Q10 17.7 10 16.5 Z")
 val RemoveFolder=icon("RemoveFolder",folder+" M8.4 13.6 H15.6")
 val MoveFolder=icon("MoveFolder",folder+" M8 13.6 H16 M13.2 10.9 L16 13.6 L13.2 16.3")
 val Delete=icon("Delete","M3.5 6.3 H20.5 M8.3 6.3 Q8.3 2.7 11 2.7 H13 Q15.7 2.7 15.7 6.3 M5.3 6.5 L6 17.7 Q6.2 21.3 9.8 21.3 H14.2 Q17.8 21.3 18 17.7 L18.7 6.5 M10 10.9 V16.7 M14 10.9 V16.7")
 val Search=icon("Search","M18 10.5 A7.5 7.5 0 1 1 3 10.5 A7.5 7.5 0 1 1 18 10.5 Z M16 16 L21 21")
 val Shuffle=icon("Shuffle","M3 6 H5.3 C11 6 12 18 17.5 18 H21 M18 15 L21 18 L18 21 M3 18 H5.3 Q8 18 9.8 15 M14.2 9 Q16 6 17.5 6 H21 M18 3 L21 6 L18 9")
 val Back=icon("Back","M10.5 5 L4.5 11 Q3.5 12 4.5 13 L10.5 19 M4 12 H20")
 val Next=icon("Next","M9 5.5 L14.5 11 Q15.5 12 14.5 13 L9 18.5",weight=2.2f)
 val Check=icon("Check","M4.3 12.5 L9 17.2 Q9.5 17.7 10 17.2 L19.7 6.9",weight=2.3f)
 val Add=icon("Add","M4.5 12 H19.5 M12 4.5 V19.5",weight=2.2f)
 val Close=icon("Close","M5.6 5.6 L18.4 18.4 M18.4 5.6 L5.6 18.4",weight=2.1f)

 val PlayCircle=icon("PlayCircle",solid="M22 12 A10 10 0 1 1 2 12 A10 10 0 1 1 22 12 Z "+play)
 val Play=icon("Play",solid="M5.6 6 Q5.6 2.5 8.7 4.3 L19 10.2 Q22 12 19 13.8 L8.7 19.7 Q5.6 21.5 5.6 18 Z")
 val Pause=icon("Pause","M8 5.6 V18.4 M16 5.6 V18.4",weight=4f)
 val Skip=icon("Skip","M19 5.8 V18.2","M4 6.7 Q4 4 6.5 5.4 L15 10.6 Q17.3 12 15 13.4 L6.5 18.6 Q4 20 4 17.3 Z",weight=2.6f)
 val Lock=icon("Lock",padlock+"M7.6 9.4 V7 A4.4 4.4 0 0 1 16.4 7 V9.4")
 val Unlock=icon("Unlock",padlock+"M7.6 9.4 V7 A4.4 4.4 0 0 1 16.4 7")
 val Camera=icon("Camera","M6.5 6.5 Q7.6 6.5 8.2 5 Q8.9 3.7 10.6 3.7 H13.4 Q15.1 3.7 15.8 5 Q16.4 6.5 17.5 6.5 Q21.7 6.5 21.7 10.9 V16 Q21.7 20.4 17.3 20.4 H6.7 Q2.3 20.4 2.3 16 V10.9 Q2.3 6.5 6.5 6.5 Z M15.6 13 A3.6 3.6 0 1 1 8.4 13 A3.6 3.6 0 1 1 15.6 13 Z")
 val Rotate=icon("Rotate","M2.5 11 C2.5 6.4 6 2.5 11 2.5 L8.5 5 M21.5 13 C21.5 17.6 18 21.5 13 21.5 L15.5 19 M5.1 12.4 L12.4 5.1 Q14 3.5 15.6 5.1 L18.9 8.4 Q20.5 10 18.9 11.6 L11.6 18.9 Q10 20.5 8.4 18.9 L5.1 15.6 Q3.5 14 5.1 12.4 Z")
 val More=icon("More","M12 5 V5.1 M12 12 V12.1 M12 19 V19.1",weight=3.8f)
}
