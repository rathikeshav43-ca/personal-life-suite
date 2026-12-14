@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.dayroutine.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private fun localPrefs(c: Context) = c.getSharedPreferences("suite_features_v2", Context.MODE_PRIVATE)
private fun rows(c: Context, key: String): List<JSONObject> = try { JSONArray(localPrefs(c).getString(key,"[]") ?: "[]").objs() } catch (_: Exception) { emptyList() }
private fun saveRows(c: Context, key: String, items: List<JSONObject>) = localPrefs(c).edit().putString(key, JSONArray(items).toString()).commit()
private fun clock(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
private fun dateOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable private fun FeatureCard(title: String, subtitle: String, action: () -> Unit) {
    ElevatedCard(onClick = action, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, color = LocalPal.current.mu)
        }
    }
}

@Composable fun HealthOverview(open: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Your health, today", style = MaterialTheme.typography.headlineMedium)
        Text(LocalDate.now().toString(), color = LocalPal.current.mu)
        FeatureCard("Movement & nutrition", "Workouts, exercise history, food and nutrition tools") { open("train") }
        FeatureCard("Medicines", "Record prescribed doses and review your history") { open("meds") }
        FeatureCard("Vital measurements", "Blood pressure, glucose, weight and other readings") { open("vitals") }
        FeatureCard("Medicine schedules & stock", "Daily reminder times and refill indicators") { open("medicineSchedule") }
        FeatureCard("Hydration", "Log water and view daily totals") { open("hydration") }
        FeatureCard("Sleep diary", "Record duration and quality in notes") { open("sleep") }
        FeatureCard("Symptoms", "Record symptoms and their context") { open("symptoms") }
        FeatureCard("Appointments", "Keep a dated appointment list") { open("appointments") }
        FeatureCard("Medical records", "Keep prescription and report notes, PDFs and images") { open("medicalRecords") }
        Text("Personal tracking only. Not a diagnostic or emergency service. Professional consultations are not enabled.", color = LocalPal.current.mu)
    }
}

@Composable fun VitalLog() {
    val c = LocalContext.current
    var items by remember { mutableStateOf(rows(c,"vitals")) }
    var type by remember { mutableStateOf("BP (mmHg)") }
    var value by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("New measurement", style = MaterialTheme.typography.headlineSmall)
        Box { OutlinedButton(onClick = { menu = true }, modifier=Modifier.fillMaxWidth().testTag("vital_picker")) { Text(type) }; DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { listOf("BP (mmHg)","Glucose (mg/dL)","Weight (kg)","Pulse (bpm)","Sleep (hours)","SpO2 (%)","HbA1c (%)","Other").forEach { t -> DropdownMenuItem(text = { Text(t) }, onClick = { type = t; menu = false }, modifier=Modifier.testTag("vital_type_$t")) } } }
        OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Reading") }, modifier = Modifier.fillMaxWidth().testTag("vital_reading"))
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Context / notes") }, modifier = Modifier.fillMaxWidth())
        Button(modifier=Modifier.fillMaxWidth().testTag("vital_save"), enabled = value.isNotBlank(), onClick = { val next = listOf(JSONObject().put("type",type).put("value",value.trim()).put("note",note.trim()).put("at",System.currentTimeMillis())) + items; if(saveRows(c,"vitals",next)) { items=next; value=""; note="" } else toast(c,"Unable to save") }) { Text("Save measurement") }
        Text("History", style = MaterialTheme.typography.titleLarge)
        items.forEachIndexed { i, x -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(x.str("type")+" · "+x.str("value")); Text(dateOf(x.optLong("at")).toString()+" · "+clock(x.optLong("at")),color=LocalPal.current.mu); Text(x.str("note")); if(Suite.health) TextButton(onClick={shareHealthRecord(c,"Measurement · ${dateOf(x.optLong("at"))} ${clock(x.optLong("at"))}\n${x.str("type")}: ${x.str("value")}")}){Text("Share measurement")}; TextButton(onClick = { confirm(c,"Delete this measurement?","Delete") { val next=items.filterIndexed { j,_ -> j!=i }; if(saveRows(c,"vitals",next)) items=next } }) { Text("Delete") } } } }
    }
}

@Composable fun PlannerToday(act: MainActivity, nav: Nav) {
    val c = LocalContext.current
    var mode by remember { mutableStateOf(localPrefs(c).getString("mode","plan") ?: "plan") }
    LaunchedEffect(nav.logReq) { if(nav.logReq!=null) { mode="plan"; localPrefs(c).edit().putString("mode","plan").apply() } }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(12.dp)) { Seg(listOf("plan" to "Planned routine", "free" to "Free tracking"),mode) { mode=it; localPrefs(c).edit().putString("mode",it).apply() } }
        if(Suite.planner) {
            val count=remember { runCatching { PlannerTasks.read(c).count{!it.done && it.due?.isAfter(LocalDate.now())==false} }.getOrDefault(0) }
            if(count>0) TextButton(onClick={nav.tab=Tab.MORE;nav.more="tasks"},modifier=Modifier.fillMaxWidth()){Text("$count tasks due or overdue · View tasks")}
        }
        Box(Modifier.weight(1f)) { if(mode=="plan") TodayScreen(act,nav) else FreeTracking() }
    }
}

@Composable private fun FreeTracking() {
    val c = LocalContext.current; val prefs = localPrefs(c)
    var name by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(prefs.getString("active_name", "") ?: "") }
    var start by remember { mutableLongStateOf(prefs.getLong("active_start",0L)) }
    var resumed by remember { mutableLongStateOf(prefs.getLong("active_resume",start)) }
    var saved by remember { mutableLongStateOf(prefs.getLong("active_saved",0L)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var items by remember { mutableStateOf(rows(c,"free")) }
    var historyDate by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(resumed) { while(resumed>0) { now=System.currentTimeMillis(); delay(1000) } }
    fun duration(x:JSONObject):Long = x.optLong("activeMs",(x.optLong("end")-x.optLong("start")).coerceAtLeast(0)).coerceAtLeast(0)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if(Suite.planner) DayCircles(historyDate,hasData={d->items.any{dateOf(it.optLong("start"))==d}},onPick={historyDate=it.coerceAtMost(LocalDate.now())})
        Text("Track your day", style=MaterialTheme.typography.headlineMedium)
        Text("Start, pause and resume an activity. Only one session runs at a time.",color=LocalPal.current.mu)
        if(start==0L) {
            OutlinedTextField(value=name,onValueChange={name=it},label={Text("Activity, e.g. Study")},modifier=Modifier.fillMaxWidth())
            Button(enabled=name.isNotBlank(),onClick={ val t=System.currentTimeMillis(); if(prefs.edit().putString("active_name",name.trim()).putLong("active_start",t).putLong("active_resume",t).putLong("active_saved",0).commit()) {active=name.trim(); start=t; resumed=t; saved=0; now=t; name=""} }) { Text("Start activity") }
        } else {
            ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                val elapsed=SuiteRules.activeMillis(saved,resumed,now)/1000
                Text(active,style=MaterialTheme.typography.titleLarge); Text(if(resumed==0L) "Paused" else "In progress");Text("${elapsed/60} min ${elapsed%60} sec",style=MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick={ val t=System.currentTimeMillis(); val next=SuiteRules.activeMillis(saved,resumed,t); val r=if(resumed>0) 0L else t; if(prefs.edit().putLong("active_resume",r).putLong("active_saved",next).commit()){saved=next;resumed=r;now=t} }) {Text(if(resumed>0) "Pause" else "Resume")}
                    Button(onClick={ val end=System.currentTimeMillis().coerceAtLeast(start); val next=listOf(JSONObject().put("name",active).put("start",start).put("end",end).put("activeMs",SuiteRules.activeMillis(saved,resumed,end)))+items; if(prefs.edit().putString("free",JSONArray(next).toString()).remove("active_name").remove("active_start").remove("active_resume").remove("active_saved").commit()){items=next; start=0; resumed=0; saved=0; active=""} }) { Text("Finish") }
                }
            } }
        }
        if(!Suite.planner) Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick={historyDate=historyDate.minusDays(1)}){Text("Previous")}
            TextButton(onClick={historyDate=LocalDate.now()}){Text("Today")}
            OutlinedButton(enabled=historyDate<LocalDate.now(),onClick={historyDate=historyDate.plusDays(1)}){Text("Next")}
        }
        val day=items.filter { dateOf(it.optLong("start"))==historyDate }
        Text("$historyDate · ${day.sumOf { duration(it) }/60000} active min",style=MaterialTheme.typography.titleLarge)
        day.groupBy{it.str("name")}.entries.sortedByDescending{(_,v)->v.sumOf{duration(it)}}.forEach{(label,v)->Text("$label · ${v.sumOf{duration(it)}/60000} min")}
        day.forEach { x -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(x.str("name")); Text(clock(x.optLong("start"))+" – "+clock(x.optLong("end"))+" · ${duration(x)/60000} active min",color=LocalPal.current.mu); TextButton(onClick={confirm(c,"Delete this session?","Delete"){val next=items.filter{it!==x};if(saveRows(c,"free",next))items=next}}){Text("Delete")} } } }
        Text("Sessions spanning midnight are grouped by their start date. Changing the device clock may affect measured durations.",color=LocalPal.current.mu)
    }
}

@Composable fun FocusStudio() {
    val c=LocalContext.current; val prefs=localPrefs(c)
    var minutes by remember { mutableIntStateOf(25) }
    var profile by remember { mutableStateOf(prefs.getString("focus_profile","Study") ?: "Study") }
    var chooser by remember { mutableStateOf(false) }
    var end by remember { mutableLongStateOf(prefs.getLong("focus_end",0)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end) { while(end>System.currentTimeMillis()) { now=System.currentTimeMillis(); delay(1000) }; now=System.currentTimeMillis() }
    fun settings(action:String) { try { c.startActivity(Intent(action)) } catch (_:Exception) { toast(c,"Open Android Settings manually") } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Focus studio",style=MaterialTheme.typography.headlineMedium)
        Text("Study, work or read without unnecessary interruptions.")
        Box { OutlinedButton(onClick={chooser=true}){Text("Profile: $profile")};DropdownMenu(expanded=chooser,onDismissRequest={chooser=false}){listOf("Study","Deep work","Communication only","Reading","Digital detox","Custom").forEach{v->DropdownMenuItem(text={Text(v)},onClick={profile=v;prefs.edit().putString("focus_profile",v).apply();chooser=false})}} }
        Text(when(profile){"Communication only"->"In Android settings, permit calls and messages from essential contacts. Leave emergency access available.";"Study"->"Choose social media, video and game apps to pause in Digital Wellbeing.";"Deep work"->"Allow essential work apps and priority contacts.";"Reading"->"Silence non-essential notifications.";"Digital detox"->"Select distracting apps in Digital Wellbeing.";else->"Choose your own system focus and notification settings."},color=LocalPal.current.mu)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf(25,45,60).forEach { m -> FilterChip(selected=minutes==m,onClick={minutes=m},label={Text("$m min")}) } }
        val left=((end-now).coerceAtLeast(0)+999)/1000
        Text("%02d:%02d".format(left/60,left%60),style=MaterialTheme.typography.displayMedium)
        Button(onClick={ if(left>0) {end=0; prefs.edit().remove("focus_end").apply()} else {now=System.currentTimeMillis();end=now+minutes*60000L;prefs.edit().putLong("focus_end",end).apply()} }) {Text(if(left>0) "End focus" else "Start timer")}
        FeatureCard("Silence notifications", "Configure Do Not Disturb; allow calls and messages from people you select.") { settings("android.settings.ZEN_MODE_SETTINGS") }
        FeatureCard("Pause distracting apps", "Open device settings and use Digital Wellbeing / Focus mode to select apps.") { settings(Settings.ACTION_SETTINGS) }
        Text("This preview provides a timer and system settings shortcuts only. It cannot disable apps or guarantee communication delivery. Keep Phone and emergency access available. System settings must be stopped separately.",color=LocalPal.current.mu)
    }
}

private fun routineSummary(c: Context): String {
    val d=LocalDate.now(); val tracked=Track.rows(d)
    val free=rows(c,"free").filter{dateOf(it.optLong("start"))==d}.sortedBy{it.optLong("start")}
    val planned=Repo.acts(d).filter { it.track }
    val actual=tracked.associateBy{it.id}
    return buildString {
        appendLine("Day overview · $d")
        appendLine("Planned routine:")
        planned.forEach{a->val r=actual[a.id];appendLine("• ${a.name}: ${r?.status ?: "not logged"}, ${r?.actual ?: 0} min recorded / ${a.minutes} min planned")}
        if(planned.isEmpty()) appendLine("No planned activities.")
        val extra=tracked.filter{r->planned.none{it.id==r.id}}
        extra.forEach{appendLine("• ${it.name}: ${it.status}, ${it.actual} min recorded (historical block)")}
        val percent=SuiteRules.adherence(planned.map{it.minutes},planned.map{actual[it.id]?.actual?:0})
        if(percent!=null)appendLine("Recorded schedule adherence: $percent% (unlogged time counts as zero; no offset for overruns).")
        appendLine("Free tracking:")
        free.forEach{appendLine("• ${clock(it.optLong("start"))}–${clock(it.optLong("end"))} ${it.str("name")} · ${it.optLong("activeMs",(it.optLong("end")-it.optLong("start")).coerceAtLeast(0))/60000} active min")}
        if(free.isEmpty()) appendLine("No completed free sessions.")
        val p=localPrefs(c);if(p.getLong("active_start",0)>0)appendLine("An activity is still open: ${p.getString("active_name", "Activity")} (not included in completed totals).")
        appendLine("Planned and free logs may overlap; totals are not combined.")
    }
}

// Explicit user confirmation before any summary leaves the planner process.
class RoutineExportActivity : Activity() {
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); setResult(RESULT_CANCELED)
        if(!Suite.planner || callingPackage != "com.dayroutine.app.journal" || !SuiteConsent.accepted(this) || !SuiteAccount.mayOpen(this)) {finish(); return}
        Repo.ready(this); val summary=routineSummary(this)
        android.app.AlertDialog.Builder(this).setTitle("Share today's activity summary?").setMessage(summary).setPositiveButton("Share with journal") { _,_ -> setResult(RESULT_OK,Intent().putExtra("summary",summary));finish() }.setNegativeButton("Cancel") {_,_->finish()}.setOnCancelListener{finish()}.show()
    }
}

@Composable fun JournalImport(act: MainActivity, nav: Nav) {
    var message by remember { mutableStateOf("") }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if(r.resultCode==Activity.RESULT_OK) { message=r.data?.getStringExtra("summary").orEmpty().take(20000) } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Reflect on your day",style=MaterialTheme.typography.headlineMedium)
        Text("Ask the planner for today's logged activity. Preview it before saving; nothing is imported automatically.")
        Button(onClick={ try { launcher.launch(Intent().setClassName("com.dayroutine.app.planner","com.dayroutine.app.RoutineExportActivity")) } catch (_:Exception) {toast(act,"Install the matching planner build first") } }) {Text("Fetch today's activity")}
        if(message.isNotBlank()) { OutlinedTextField(value=message,onValueChange={message=it},modifier=Modifier.fillMaxWidth(),label={Text("Editable draft")}); Button(onClick={ val write={ val e=Journal.newEntry(LocalDate.now()).put("title","Day reflection").put("text",message);Journal.save(e);nav.journalEntry=e.str("id");nav.more=null;nav.tab=Tab.JOURNAL }; if(Journal.lockEnabled&&!Lock.unlocked.value) Lock.prompt(act,"Unlock journal",write) else write() }) {Text("Create journal entry")} }
    }
}
