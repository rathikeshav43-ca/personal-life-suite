@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.dayroutine.app

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal object HealthPlusStore {
    private fun prefs(c: Context) = c.getSharedPreferences("health_plus_v1", Context.MODE_PRIVATE)
    fun read(c: Context, key: String): List<JSONObject> = runCatching { JSONArray(prefs(c).getString(key, "[]") ?: "[]").objs() }.getOrDefault(emptyList())
    fun write(c: Context, key: String, list: List<JSONObject>): Boolean = prefs(c).edit().putString(key, JSONArray(list).toString()).commit()
    fun today(): String = LocalDate.now().toString()
}

/** One alarm per schedule, inexact by design. No medicine names in notification text. */
object HealthReminders {
    private const val CHANNEL = "health_medicine_v1"
    private fun intent(c: Context, id: String): PendingIntent = PendingIntent.getBroadcast(c, 0,
        Intent(c, HealthReminderReceiver::class.java).setAction("com.dayroutine.app.HEALTH_DOSE").setData(android.net.Uri.parse("pls-health://dose/$id")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun cancel(c: Context, id: String) { c.getSystemService(AlarmManager::class.java)?.cancel(intent(c,id)) }
    fun schedule(c: Context, row: JSONObject) {
        if (!Suite.health || !SuiteConsent.accepted(c)) return
        val time = SuiteRules.time(row.str("time")) ?: return
        val next = SuiteRules.nextDaily(time, Instant.now(), ZoneId.systemDefault()).toEpochMilli()
        c.getSystemService(AlarmManager::class.java)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, intent(c,row.str("id")))
    }
    fun refresh(c: Context) { if(Suite.health && SuiteConsent.accepted(c)) HealthPlusStore.read(c,"schedules").forEach { schedule(c,it) } }
    fun deliver(c: Context,id: String) {
        if (!Suite.health || !SuiteConsent.accepted(c)) return
        val row = HealthPlusStore.read(c,"schedules").firstOrNull { it.str("id")==id } ?: return
        schedule(c,row)
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL,"Medicine reminders",NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(c, 281, Intent(c,MainActivity::class.java).putExtra("open","medicineSchedule").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        nm.notify(id.hashCode(),Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_stat).setContentTitle("Scheduled medicine check").setContentText("Open Health Assistant to review your prescribed schedule.").setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
    }
}
class HealthReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if(intent.action=="com.dayroutine.app.HEALTH_DOSE") intent.data?.lastPathSegment?.let { HealthReminders.deliver(context,it) }
        else HealthReminders.refresh(context)
    }
}

@Composable fun MedicineScheduleScreen() {
    val c=LocalContext.current
    var list by remember { mutableStateOf(HealthPlusStore.read(c,"schedules")) }
    var name by remember { mutableStateOf("") }; var dose by remember { mutableStateOf("") }; var time by remember { mutableStateOf("08:00") }
    var stock by remember { mutableStateOf("") }; var threshold by remember { mutableStateOf("5") }
    var permitted by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted=it }
    fun persist(next: List<JSONObject>): Boolean { if(!HealthPlusStore.write(c,"schedules",next)) { toast(c,"Could not save"); return false }; list=next; return true }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Medicine schedule",style=MaterialTheme.typography.headlineSmall)
        Text("One daily reminder per schedule. Add another schedule for another time. Follow your prescription; Android may delay reminders or suppress them. Use a separate reliable alarm for critical medication.")
        if(!permitted) OutlinedButton(onClick={ if(Build.VERSION.SDK_INT>=33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow reminder notifications") }
        OutlinedTextField(name,{name=it},label={Text("Medicine name")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(dose,{dose=it},label={Text("Prescribed dose / instructions")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(time,{time=it},label={Text("Daily time (24-hour HH:mm)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(stock,{stock=it},label={Text("Stock units (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(threshold,{threshold=it},label={Text("Low stock threshold (units)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        val count=stock.toIntOrNull(); val low=threshold.toIntOrNull()
        Button(enabled=name.isNotBlank()&&dose.isNotBlank()&&SuiteRules.time(time)!=null&&(stock.isBlank()||(count!=null&&count>=0))&&low!=null&&low>=0,onClick={
            val r=JSONObject().put("id",uid()).put("name",name.trim()).put("dose",dose.trim()).put("time",time).put("stock",count?:-1).put("low",low?:0)
            if(persist(list+r)){HealthReminders.schedule(c,r);name="";dose="";stock=""}
        }) {Text("Add daily schedule")}
        HorizontalDivider(); Text("Your schedules",style=MaterialTheme.typography.titleLarge)
        if(list.isEmpty()) Text("No schedules yet.")
        list.sortedBy{it.str("time")}.forEach { r ->
            val id=r.str("id"); val qty=r.optInt("stock",-1); val refill=qty>=0&&qty<=r.optInt("low")
            ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text("${r.str("time")} · ${r.str("name")}",style=MaterialTheme.typography.titleMedium);Text(r.str("dose"))
                Text(if(qty<0) "Stock not tracked" else "Stock: $qty units"+(if(refill) " · Refill due" else ""),color=if(refill)MaterialTheme.colorScheme.error else LocalPal.current.mu)
                var adjusted by remember(id,qty){mutableStateOf(if(qty<0) "" else qty.toString())}
                OutlinedTextField(adjusted,{adjusted=it},label={Text("Update remaining units")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    TextButton(enabled=adjusted.toIntOrNull()?.let{it>=0}==true,onClick={ val next=list.map{if(it.str("id")==id) JSONObject(it.toString()).put("stock",adjusted.toInt()) else it};persist(next) }){Text("Save stock")}
                    TextButton(onClick={confirm(c,"Remove this schedule and reminder?","Remove"){if(persist(list.filter{it.str("id")!=id}))HealthReminders.cancel(c,id)}}){Text("Remove")}
                }
            } }
        }
        Text("Record taken, missed or skipped doses in Medicine log. Stock is deliberately adjusted manually; a reminder never assumes a dose was taken.",color=LocalPal.current.mu)
    }
}

/** Native personal health logs. No clinical interpretation or prescribed goals. */
@Composable fun HealthRecordScreen(kind: String) {
    val c=LocalContext.current
    val hydration=kind=="hydration"
    val title=when(kind){"hydration"->"Hydration";"symptoms"->"Symptoms";"appointments"->"Appointments";"medicalRecords"->"Medical notes";else->"Sleep diary"}
    val field=when(kind){"hydration"->"Water (ml)";"symptoms"->"Symptom / severity";"appointments"->"Doctor / appointment time";"medicalRecords"->"Report / prescription reference";else->"Sleep hours"}
    var list by remember(kind){mutableStateOf(HealthPlusStore.read(c,kind))}
    var value by remember(kind){mutableStateOf("")};var note by remember(kind){mutableStateOf("")};var day by remember(kind){mutableStateOf(HealthPlusStore.today())}
    fun persist(next:List<JSONObject>):Boolean {if(!HealthPlusStore.write(c,kind,next)){toast(c,"Could not save");return false};list=next;return true}
    val validDate=runCatching{LocalDate.parse(day)}.isSuccess
    val validValue=when(kind){"hydration"->value.toIntOrNull()?.let{it in 1..10000}==true;"sleep"->value.toDoubleOrNull()?.let{it.isFinite()&&it>=0&&it<=24}==true;else->value.isNotBlank()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(title,style=MaterialTheme.typography.headlineMedium)
        if(hydration) {val total=list.filter{it.str("date")==HealthPlusStore.today()}.sumOf{it.str("value").toLongOrNull()?:0L};Text("$total ml logged today",style=MaterialTheme.typography.displaySmall);Text("No automatic intake target is prescribed.")}
        if(kind=="appointments") Text("Personal appointment list; automatic appointment alerts are not yet enabled.")
        if(kind=="medicalRecords") Text("Text references and notes only; document attachments are not yet supported here.")
        OutlinedTextField(day,{day=it},label={Text("Date (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(value,{value=it},label={Text(field)},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(note,{note=it},label={Text("Notes / context")},modifier=Modifier.fillMaxWidth())
        Button(enabled=validDate&&validValue,onClick={if(persist(listOf(JSONObject().put("id",uid()).put("date",day).put("value",value.trim()).put("note",note.trim()))+list)){value="";note=""}}){Text("Save record")}
        HorizontalDivider();Text("History",style=MaterialTheme.typography.titleLarge)
        if(list.isEmpty()) Text("No records yet.")
        list.sortedByDescending{it.str("date")}.forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){
            Text(r.str("date"),color=LocalPal.current.mu);Text(r.str("value")+(if(hydration) " ml" else if(kind=="sleep") " hours" else ""));if(r.str("note").isNotBlank())Text(r.str("note"))
            TextButton(onClick={confirm(c,"Delete this record?","Delete"){persist(list.filter{it.str("id")!=r.str("id")})}}){Text("Delete")}
        }}}
    }
}
