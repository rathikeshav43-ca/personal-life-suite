@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.dayroutine.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

data class PlannerTask(val id:String, val title:String, val notes:String, val due:LocalDate?, val priority:String, val done:Boolean)
internal object PlannerTasks {
    private fun prefs(c:Context)=c.getSharedPreferences("planner_tasks_v1",Context.MODE_PRIVATE)
    fun read(c:Context):List<PlannerTask> = JSONArray(prefs(c).getString("tasks","[]") ?: "[]").objs().map { o ->
        PlannerTask(o.str("id"),o.str("title"),o.str("notes"),o.str("due").takeIf{it.isNotBlank()}?.let{LocalDate.parse(it)},o.str("priority","Normal"),o.optBoolean("done"))
    }
    fun save(c:Context, list:List<PlannerTask>):Boolean = prefs(c).edit().putString("tasks",JSONArray().apply { list.forEach { t -> put(JSONObject().put("id",t.id).put("title",t.title).put("notes",t.notes).put("due",t.due?.toString() ?: "").put("priority",t.priority).put("done",t.done)) } }.toString()).commit()
}

@Composable fun PlannerTasksScreen() {
    val ctx=LocalContext.current
    var loadError by remember { mutableStateOf(false) }
    var tasks by remember { mutableStateOf(runCatching { PlannerTasks.read(ctx) }.getOrElse { loadError=true; emptyList() }) }
    var filter by remember { mutableStateOf("Open") }
    var editing by remember { mutableStateOf<PlannerTask?>(null) }
    val today=LocalDate.now()
    fun persist(next:List<PlannerTask>):Boolean {
        if(loadError || !PlannerTasks.save(ctx,next)) { toast(ctx,"Could not save tasks");return false }
        tasks=next;return true
    }
    val visible=tasks.filter { SuiteRules.taskMatches(filter,it.done,it.due,today) }.sortedWith(compareBy<PlannerTask>{it.done}.thenBy{it.due ?: LocalDate.MAX}.thenBy{when(it.priority){"High"->0;"Normal"->1;else->2}})
    Column(Modifier.fillMaxSize().padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=10.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your to-do list",style=MaterialTheme.typography.headlineSmall)
                Text("${tasks.count{!it.done}} open · ${tasks.count{!it.done && it.due?.isBefore(today)==true}} overdue",color=LocalPal.current.mu)
            }
            FilledIconButton(onClick={editing=PlannerTask(UUID.randomUUID().toString(),"","",today,"Normal",false)},enabled=!loadError,modifier=Modifier.size(48.dp).testTag("task_add")){Icon(Ico.plus,"Add task")}
        }
        if(loadError) Text("Tasks could not be read. No data will be overwritten.",color=LocalPal.current.bad)
        Seg(listOf("Open","Today","Completed","All").map{it to it},filter){filter=it}
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)) {
            if(visible.isEmpty()) item { Text("No tasks in this view. Tap + to create one.",modifier=Modifier.padding(16.dp),color=LocalPal.current.mu) }
            items(visible,key={it.id}) { t ->
                ElevatedCard(Modifier.fillMaxWidth()) { Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(checked=t.done,onCheckedChange={checked->persist(tasks.map{if(it.id==t.id)it.copy(done=checked) else it})},modifier=Modifier.testTag("task_check_${t.id}"))
                    Column(Modifier.weight(1f).padding(vertical=8.dp)) {
                        Text(t.title,style=MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(t.due?.toString() ?: "No deadline",t.priority.takeIf{it!="Normal"},"Overdue".takeIf{!t.done && t.due?.isBefore(today)==true}).joinToString(" · "),color=LocalPal.current.mu,style=MaterialTheme.typography.bodySmall)
                        if(t.notes.isNotBlank())Text(t.notes,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    IconButton(onClick={editing=t},modifier=Modifier.size(48.dp)){Icon(Ico.chev,"Edit ${t.title}")}
                } }
            }
        }
    }
    editing?.let { original -> key(original.id) {
        val exists=tasks.any{it.id==original.id}
        TaskEditor(original,exists,onClose={editing=null},onDelete={if(persist(tasks.filter{it.id!=original.id}))editing=null},onSave={t->
            val next=if(exists)tasks.map{if(it.id==t.id)t else it} else tasks+t
            if(persist(next)){ editing=null;filter=if(t.done)"Completed" else "Open" }
        })
    } }
}

@Composable private fun TaskEditor(t:PlannerTask,exists:Boolean,onClose:()->Unit,onDelete:()->Unit,onSave:(PlannerTask)->Unit) {
    val ctx=LocalContext.current
    var title by remember {mutableStateOf(t.title)};var notes by remember{mutableStateOf(t.notes)}
    var due by remember{mutableStateOf(t.due)};var priority by remember{mutableStateOf(t.priority)}
    var done by remember{mutableStateOf(t.done)}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=LocalPal.current.bg) {
            Column(Modifier.fillMaxSize().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(if(exists)"Edit task" else "New task",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.weight(1f))
                    IconButton(onClick=onClose){Icon(Ico.close,"Close task editor")}
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(title,{title=it.take(160)},label={Text("Task")},modifier=Modifier.fillMaxWidth().testTag("task_title"))
                    OutlinedTextField(notes,{notes=it.take(2000)},label={Text("Notes (optional)")},minLines=3,modifier=Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){OutlinedButton(onClick={pickDate(ctx,due?:LocalDate.now()){due=it}},modifier=Modifier.weight(1f)){Text(due?.toString()?:"Set due date")};IconButton(onClick={due=null},enabled=due!=null){Icon(Ico.close,"Clear due date")}}
                    Text("Priority");Seg(listOf("Low","Normal","High").map{it to it},priority){priority=it}
                    if(exists) Row(verticalAlignment=Alignment.CenterVertically){Checkbox(done,{done=it});Text("Completed")}
                    if(exists) TextButton(onClick={confirm(ctx,"Delete this task?","Delete",onDelete)}){Text("Delete task",color=LocalPal.current.bad)}
                }
                Button(onClick={onSave(t.copy(title=title.trim(),notes=notes.trim(),due=due,priority=priority,done=done))},enabled=title.isNotBlank(),modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag("task_save")){Text("Save task")}
            }
        }
    }
}
