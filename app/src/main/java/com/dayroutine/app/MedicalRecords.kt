package com.dayroutine.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

private const val DOCUMENT_LIMIT = 15L * 1024 * 1024
private fun medicalFolder(c:Context)=File(c.filesDir,"health_documents").apply{mkdirs()}
private fun medicalFile(c:Context,id:String):File? = if(Regex("[a-f0-9-]{36}\\.(pdf|jpg|png|webp)").matches(id)) File(medicalFolder(c),id) else null
private data class MedicalAttachment(val file:String,val name:String,val mime:String)
private fun copyMedicalFile(c:Context,uri:Uri):MedicalAttachment {
    val mime=c.contentResolver.getType(uri) ?: error("Unsupported file type")
    val ext=when(mime){"application/pdf"->"pdf";"image/jpeg"->"jpg";"image/png"->"png";"image/webp"->"webp";else->error("Select PDF, JPEG, PNG or WebP")}
    val filename="${UUID.randomUUID()}.$ext"
    val f=medicalFile(c,filename) ?: error("Invalid file name")
    val name=runCatching{c.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{q->if(q.moveToFirst())q.getString(0) else null}}.getOrNull()?.take(150) ?: "Document.$ext"
    try {
        c.contentResolver.openInputStream(uri)?.use{input->f.outputStream().use{output->
            val buffer=ByteArray(8192);var total=0L
            while(true){val n=input.read(buffer);if(n<0)break;total+=n;if(total>DOCUMENT_LIMIT)error("File exceeds 15 MB");output.write(buffer,0,n)}
            if(total==0L)error("Empty file")
        }} ?: error("Unable to read document")
        return MedicalAttachment(filename,name,mime)
    } catch(e:Exception){f.delete();throw e}
}

@Composable fun MedicalRecordsScreen(){
    val c=LocalContext.current;val scope=rememberCoroutineScope()
    var list by remember{mutableStateOf(HealthPlusStore.read(c,"medicalRecords"))}
    var title by remember{mutableStateOf("")};var note by remember{mutableStateOf("")};var day by remember{mutableStateOf(LocalDate.now().toString())};var busy by remember{mutableStateOf(false)}
    fun save(next:List<JSONObject>):Boolean {if(!HealthPlusStore.write(c,"medicalRecords",next)){toast(c,"Could not save record");return false};list=next;return true}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!busy){
            val recordTitle=title.trim();val recordNote=note.trim();val recordDay=day
            busy=true;scope.launch{
                val result=withContext(Dispatchers.IO){runCatching{copyMedicalFile(c,uri)}}
                val a=result.getOrNull()
                if(a!=null){
                    val r=JSONObject().put("id",uid()).put("date",recordDay).put("value",recordTitle).put("note",recordNote).put("file",a.file).put("filename",a.name).put("mime",a.mime)
                    if(save(listOf(r)+list)){title="";note=""}else medicalFile(c,a.file)?.delete()
                }else toast(c,"Could not copy file. Choose a supported file up to 15 MB.")
                busy=false
            }
        }
    }
    val valid=title.isNotBlank()&&runCatching{LocalDate.parse(day)}.isSuccess
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text("Medical records",style=MaterialTheme.typography.headlineMedium)
        Text("Keep personal notes or attach a copy of a PDF, JPEG, PNG or WebP (up to 15 MB). Records stay in app-private storage but are not separately encrypted. Opening a file shares it with a viewer you select.")
        OutlinedTextField(day,{day=it},label={Text("Date (YYYY-MM-DD)")},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(title,{title=it},label={Text("Report / prescription title")},enabled=!busy,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(note,{note=it},label={Text("Notes")},enabled=!busy,modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=valid&&!busy,onClick={if(save(listOf(JSONObject().put("id",uid()).put("date",day).put("value",title.trim()).put("note",note.trim()))+list)){title="";note=""}}){Text("Save note")}
            OutlinedButton(enabled=valid&&!busy,onClick={picker.launch(arrayOf("application/pdf","image/jpeg","image/png","image/webp"))}){Text("Attach & save")}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        HorizontalDivider();Text("History",style=MaterialTheme.typography.titleLarge)
        list.sortedByDescending{it.str("date")}.forEach{r->ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){
            Text(r.str("date"),color=LocalPal.current.mu);Text(r.str("value"),style=MaterialTheme.typography.titleMedium);if(r.str("note").isNotBlank())Text(r.str("note"))
            val f=medicalFile(c,r.str("file"))
            if(f!=null){Text(r.str("filename"));TextButton(onClick={confirm(c,"Open this private record in another app? The selected viewer can read this file.","Open"){
                runCatching{val u=FileProvider.getUriForFile(c,c.packageName+".files",f);c.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(u,r.str("mime")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"Open record"))}.onFailure{toast(c,"No suitable viewer or file unavailable")}
            }}){Text("Open attachment")}}
            TextButton(enabled=!busy,onClick={confirm(c,"Delete this record and its local attachment?","Delete"){if(save(list.filter{it.str("id")!=r.str("id")}))f?.delete()}}){Text("Delete")}
        }}}
    }
}
