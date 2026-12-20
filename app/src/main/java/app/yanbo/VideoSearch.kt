package app.yanbo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction

@Composable internal fun VideoSearch(query:String,change:(String)->Unit,modifier:Modifier){
 val focus=LocalFocusManager.current
 val colors=MaterialTheme.colorScheme
 val style=MaterialTheme.typography.bodySmall.copy(color=colors.onSurface)
 BasicTextField(query,change,modifier.heightIn(min=26.dp)
  .background(colors.onSurface.copy(alpha=.09f),CircleShape),
  singleLine=true,textStyle=style,cursorBrush=SolidColor(colors.primary),
  keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
  keyboardActions=KeyboardActions(onSearch={focus.clearFocus()}),
  decorationBox={input->
   Row(Modifier.padding(start=10.dp,end=4.dp),verticalAlignment=Alignment.CenterVertically){
    Icon(BloomIcons.Search,null,Modifier.size(14.dp),tint=colors.onSurfaceVariant)
    Box(Modifier.weight(1f).padding(horizontal=6.dp),contentAlignment=Alignment.CenterStart){
     if(query.isEmpty())Text("搜索视频名称",style=style,color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
     input()
    }
    if(query.isNotEmpty())Text("清空",Modifier.clip(CircleShape).clickable{change("")}
     .padding(horizontal=8.dp,vertical=3.dp),color=colors.primary,style=MaterialTheme.typography.labelSmall)
   }
  })
}
