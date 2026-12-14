@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.dayroutine.app

import android.content.Context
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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun MedicineLog() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("medicine_log_v1", Context.MODE_PRIVATE) }
    var records by remember { mutableStateOf(
        try { JSONArray(prefs.getString("records", "[]") ?: "[]").objs() }
        catch (e: Exception) { emptyList<JSONObject>() }
    ) }
    var name by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Taken") }
    val p = LocalPal.current
    fun persist(next: List<JSONObject>) {
        val json = JSONArray()
        next.forEach { json.put(it) }
        if (prefs.edit().putString("records", json.toString()).commit()) records = next
        else toast(ctx, "Could not save; please try again.")
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Record a dose", style = MaterialTheme.typography.titleLarge, color = p.tx)
        Text("Use this as a personal record of your prescribed medicines. No dosing advice. Set daily reminders under Medicine schedules.", color = p.mu)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Medicine name") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("medicine_name"))
        OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Prescribed dose (e.g. 5 mg)") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("medicine_dose"))
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Notes (optional)") },
            modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Taken", "Missed", "Skipped").forEach { option ->
                FilterChip(selected = status == option, onClick = { status = option }, label = { Text(option) }, modifier = Modifier.heightIn(min = 48.dp).testTag("medicine_status_$option"))
            }
        }
        Button(modifier = Modifier.fillMaxWidth().testTag("medicine_save"), enabled = name.isNotBlank() && dose.isNotBlank(), onClick = {
            val entry = JSONObject().put("id", uid()).put("name", name.trim()).put("dose", dose.trim())
                .put("note", note.trim()).put("status", status)
                .put("recordedAt", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
            val previousSize = records.size
            persist(listOf(entry) + records)
            if (records.size > previousSize) { name = ""; dose = ""; note = "" }
        }) { Text("Save record for now") }
        HorizontalDivider()
        Text("Dose history", style = MaterialTheme.typography.titleMedium, color = p.tx)
        if (records.isEmpty()) Text("No doses recorded.", color = p.mu)
        records.forEach { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("${r.str("name")} · ${r.str("dose")}", color = p.tx)
                    Text("${r.str("status")} · ${r.str("recordedAt").replace('T', ' ').take(16)}", color = p.mu)
                    if (r.str("note").isNotBlank()) Text(r.str("note"), color = p.tx)
                    if(Suite.health && r.str("status")!="Taken") TextButton(onClick={ shareHealthRecord(ctx,"Medicine check · ${r.str("recordedAt").replace('T',' ').take(16)}\n${r.str("name")} · ${r.str("dose")} · ${r.str("status")}") }){Text("Share with caregiver")}
                    TextButton(onClick = { confirm(ctx, "Delete this dose record?", "Delete") {
                        persist(records.filter { it.str("id") != r.str("id") })
                    } }) { Text("Delete record") }
                }
            }
        }
    }
}

internal fun shareHealthRecord(c:Context,text:String) {
    confirm(c,"Share this health information with someone you choose? It is not an automatic alert.\n\n$text","Share") {
        runCatching { c.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,text),"Share health record")) }.onFailure{toast(c,"No sharing app available")}
    }
}
