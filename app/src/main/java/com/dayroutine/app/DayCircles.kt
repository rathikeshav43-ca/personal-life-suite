package com.dayroutine.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Story-inspired date navigation; filled ring indicates selected date, accent outline indicates recorded data. */
@Composable fun DayCircles(selected:LocalDate?, futureDays:Int=0, hasData:(LocalDate)->Boolean, onPick:(LocalDate)->Unit, onAll:(()->Unit)?=null) {
    val p=LocalPal.current; val ctx=LocalContext.current; val today=LocalDate.now()
    val dates=SuiteNavigation.dayWindow(today,selected,futureDays)
    Column(Modifier.fillMaxWidth().padding(vertical=6.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=4.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.Top) {
            if(onAll!=null) Column(Modifier.width(56.dp).selectable(selected==null,role=Role.Tab,onClick=onAll).testTag("day_all"),horizontalAlignment=Alignment.CenterHorizontally){
                Box(Modifier.size(52.dp).clip(CircleShape).background(if(selected==null)p.acT else p.sf).border(2.dp,if(selected==null)p.ac else p.line,CircleShape),contentAlignment=Alignment.Center){Icon(Ico.journal,"All dates",tint=p.ac)};Text("All",fontSize=11.sp,color=p.mu)
            }
            dates.forEach { d ->
                val on=d==selected; val recorded=hasData(d)
                Column(Modifier.width(56.dp).selectable(on,role=Role.Tab,onClick={onPick(d)}).semantics{contentDescription="$d${if(recorded) ", recorded" else ""}"}.testTag("day_$d"),horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.size(52.dp).clip(CircleShape).border(2.dp,if(on||recorded)p.ac else p.line,CircleShape).padding(4.dp).clip(CircleShape).background(if(on)p.ac else p.sf),contentAlignment=Alignment.Center){Text(d.dayOfMonth.toString(),color=if(on)p.acTx else p.tx,fontWeight=FontWeight.Bold,fontSize=19.sp)}
                    Text(if(d==today)"Today" else d.dayOfWeek.getDisplayName(TextStyle.SHORT,Locale.getDefault()),fontSize=11.sp,color=if(on)p.ac else p.mu,maxLines=1)
                }
            }
            Column(Modifier.width(56.dp).selectable(false,role=Role.Button,onClick={pickDate(ctx,selected?:today,onPick)}).testTag("day_picker"),horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.size(52.dp).clip(CircleShape).border(1.dp,p.line,CircleShape),contentAlignment=Alignment.Center){Icon(Ico.calendar,"Choose date",tint=p.ac)};Text("Date",fontSize=11.sp,color=p.mu)
            }
        }
        Text(selected?.toString()?:"All dates",fontSize=12.sp,color=p.mu,modifier=Modifier.padding(start=8.dp,top=6.dp))
    }
}
