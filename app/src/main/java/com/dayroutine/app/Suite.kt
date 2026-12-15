@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.dayroutine.app

import android.os.Build
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebChromeClient
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONTokener
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import org.json.JSONObject

/** Product flavor selects capabilities, not a user-editable feature toggle. */
object Suite {
    val legacy get() = BuildConfig.FLAVOR == "legacy"
    val health get() = BuildConfig.FLAVOR == "health"
    val journal get() = BuildConfig.FLAVOR == "journal"
    val planner get() = BuildConfig.FLAVOR == "planner"
    val finance get() = BuildConfig.FLAVOR == "finance"
    val title get() = when {
        health -> "PLS Health Assistant"
        journal -> "PLS Journal"
        planner -> "PLS Personal Tracker"
        finance -> "PLS Finance"
        else -> "Life Manager"
    }

    fun prepare() {
        val s = Repo.settings()
        val first = !s.optBoolean("setupDone")
        val m = JSONObject()
        FEATURES.forEach { f -> m.put(f.key, Mods.on(f.key)) }
        s.put("modules", m).put("setupDone", true).put("onboarded", true)
        if (first && journal) {
            Journal.saveReminders(listOf(JRem("suite-default", "21:30", (1..7).toList(), "A few lines about today?", true)))
        }
        Repo.save(false)
    }
}

@Composable
fun SuiteRoot(act: MainActivity) {
    var consent by remember { mutableStateOf(SuiteConsent.accepted(act)) }
    val v = Repo.version.intValue
    val nav = remember { Nav().apply { tab = when { Suite.health -> Tab.WORKOUT; Suite.journal -> Tab.JOURNAL; Suite.finance -> Tab.MONEY; else -> Tab.TODAY } } }
    var financeSection by rememberSaveable { mutableStateOf("dashboard") }
    var quickRequest by rememberSaveable { mutableStateOf(0L) }
    var welcome by remember { mutableStateOf(!SuiteHelp.seen(act)) }
    var profileReady by remember { mutableStateOf(SuiteProfile.ready(act)) }
    var profileVersion by remember { mutableIntStateOf(0) }
    var accountSetup by remember { mutableStateOf(false) }
    val accountAllowed = remember(profileVersion,v) { SuiteAccount.mayOpen(act) }
    // Read only the shared profile after opening a linked app. Offline errors retain the local profile.
    LaunchedEffect(consent, accountAllowed) {
        if(consent && accountAllowed && SuiteAccount.bound(act)!=null) {
            val refreshed=withContext(Dispatchers.IO){runCatching{SuiteAccount.refreshBound(act)}.getOrDefault(false)}
            if(refreshed && SuiteAccount.mayOpen(act)) { Mods.name=SuiteProfile.name(act);profileVersion++ }
        }
    }
    val home = when { Suite.health -> Tab.WORKOUT; Suite.journal -> Tab.JOURNAL; Suite.finance -> Tab.MONEY; else -> Tab.TODAY }
    val dark = when (remember(v) { Repo.settings().str("theme", "system") }) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val view = LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(act.window, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
        if (Suite.finance || Suite.health || Suite.journal || SuiteAccount.bound(act)!=null) act.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    val launch = act.launch.value
    LaunchedEffect(launch, consent, accountAllowed) {
        if (launch != null && consent && accountAllowed) {
            nav.more = null
            if(Suite.finance && launch.substringBefore('|')=="financeQuick") {nav.tab=Tab.MONEY;financeSection="entries";quickRequest=System.nanoTime()} else handleLaunch(launch, nav)
            if (!tabOn(nav.tab)) { nav.tab = home; nav.more = null }
            if (Suite.health && nav.workoutLog != null) { nav.tab = Tab.MORE; nav.more = "fitness" }
            act.launch.value = null
        }
    }
    AppTheme(dark) {
        val p = LocalPal.current
        if (!consent) {
            Scaffold(containerColor=p.bg) { pad -> Box(Modifier.padding(pad).fillMaxSize()) { ConsentGate(act) { consent = true; act.enableSuiteAfterConsent() } } }
            return@AppTheme
        }
        if (!accountAllowed || accountSetup) {
            Scaffold(containerColor=p.bg) { pad -> Box(Modifier.padding(pad).fillMaxSize()) {
                SuiteAccountScreen(act,!accountAllowed) {
                    accountSetup=false;profileReady=SuiteProfile.ready(act);profileVersion++
                    if(SuiteAccount.mayOpen(act))act.enableSuiteAfterConsent()
                }
            } }
            return@AppTheme
        }
        // One process-level device-authenticated session, never a screen-local flag.
        if ((Suite.finance || (Suite.journal && Journal.lockEnabled)) && !Lock.unlocked.value) {
            Scaffold(containerColor=p.bg) { pad -> Column(Modifier.padding(pad).fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment=Alignment.CenterHorizontally) {
                Icon(Ico.lock, null, tint=p.ac, modifier=Modifier.size(48.dp))
                Text(Suite.title, style=MaterialTheme.typography.headlineMedium)
                Text("Unlock with your device screen lock. Your session stays unlocked during navigation and locks after two minutes away or when you lock it manually.", color=p.mu)
                Button(onClick={Lock.prompt(act,if(Suite.finance)"Unlock Finance" else "Unlock journal")},modifier=Modifier.fillMaxWidth().testTag("finance_unlock")){Text("Unlock")}
            } }
            return@AppTheme
        }
        if(welcome) {
            Scaffold(containerColor=p.bg) { pad -> Box(Modifier.padding(pad).fillMaxSize()) { SuiteHelpScreen(act,true,onProfile={if(SuiteHelp.markSeen(act)){welcome=false;profileReady=false}},onDone={if(SuiteHelp.markSeen(act))welcome=false}) } }
            return@AppTheme
        }
        if(!profileReady) {
            Scaffold(containerColor=p.bg) { pad -> Box(Modifier.padding(pad).fillMaxSize()) { SuiteProfileScreen(true,onAccount={accountSetup=true}){profileReady=true;profileVersion++} } }
            return@AppTheme
        }
        var sheet by remember { mutableStateOf<String?>(null) }
        fun goHome() { nav.tab = home; nav.more = null; nav.journalView="entries"; nav.journalEntry=null; if(Suite.finance) financeSection="dashboard" }
        fun route(tab: Tab, sub: String? = null) { nav.tab = tab; nav.more = sub; sheet=null }
        val links = when {
            Suite.health -> listOf(Triple("Overview", Tab.WORKOUT, null), Triple("Fitness & nutrition", Tab.MORE,"fitness"), Triple("Medicine log", Tab.MORE,"medicine"), Triple("Medicine schedules & stock",Tab.MORE,"medicineSchedule"), Triple("Vital measurements",Tab.MORE,"vitals"), Triple("Hydration",Tab.MORE,"hydration"), Triple("Sleep diary",Tab.MORE,"sleep"), Triple("Symptoms",Tab.MORE,"symptoms"), Triple("Appointments",Tab.MORE,"appointments"), Triple("Medical records",Tab.MORE,"medicalRecords"))
            Suite.journal -> listOf(Triple("Journal",Tab.JOURNAL,null),Triple("Import daily activity",Tab.MORE,"journalImport"))
            Suite.planner -> listOf(Triple("Today & tracking",Tab.TODAY,null),Triple("Calendar",Tab.CALENDAR,null),Triple("Focus studio",Tab.MORE,"focus"),Triple("To-do list",Tab.MORE,"tasks"),Triple("Habits",Tab.MORE,"habits"),Triple("Routine templates",Tab.MORE,"sched"),Triple("Insights",Tab.MORE,"rep"),Triple("Alarm settings",Tab.MORE,"settings"))
            else -> emptyList()
        }
        val cur = if (tabOn(nav.tab)) nav.tab else home
        val sub = if(cur==Tab.MORE) nav.more else null
        val title = when { Suite.finance && cur==Tab.MONEY -> SuiteNavigation.financeLabel(financeSection); Suite.journal && cur==Tab.JOURNAL -> when(nav.journalView){"calendar"->"Journal calendar";"photos"->"Memories";"tags"->"Tags";else->"Journal"}; cur==Tab.MORE -> links.firstOrNull { it.third==sub && sub!=null }?.first ?: if(sub=="legal") "Terms & privacy" else if(sub=="ownerProfile") "Your profile" else if(sub=="account") "Shared account" else if(sub=="help") "Help & FAQ" else "Settings"; else -> links.firstOrNull { it.second==cur }?.first ?: Suite.title }
        val active = when {
            Suite.finance -> if(cur==Tab.MONEY) SuiteNavigation.financeGroup(financeSection) else "Tools"
            Suite.health -> when(sub){"fitness"->"Fitness";"medicine","medicineSchedule"->"Medicines";"vitals","hydration","sleep","symptoms"->"Vitals";else->if(cur==home)"Home" else "More"}
            Suite.journal -> if(cur==Tab.JOURNAL) when(nav.journalView){"calendar"->"Calendar";"photos"->"Memories";"tags"->"More";else->"Journal"} else "More"
            else -> when(cur){Tab.TODAY->"Today";Tab.CALENDAR->"Calendar";else->when(sub){"focus"->"Focus";"tasks"->"Tasks";else->"More"}}
        }
        val items=when {
            Suite.finance->listOf("Home" to Ico.today,"Transactions" to Ico.money,"Wealth" to Ico.insights,"Reports" to Ico.journal,"Tools" to Ico.more)
            Suite.health->listOf("Home" to Ico.today,"Fitness" to Ico.workout,"Medicines" to Ico.medicine,"Vitals" to Ico.insights,"More" to Ico.more)
            Suite.journal->listOf("Journal" to Ico.journal,"Calendar" to Ico.calendar,"Memories" to Ico.image,"More" to Ico.more)
            else->listOf("Today" to Ico.today,"Calendar" to Ico.calendar,"Tasks" to Ico.tasks,"Focus" to Ico.focus,"More" to Ico.more)
        }
        fun journalView(id:String) { nav.journalEntry=null; nav.journalView=id; route(Tab.JOURNAL) }
        fun pickGroup(group:String) {
            when {
                Suite.finance -> if(group=="Home")goHome() else sheet=group
                Suite.health -> when(group){"Home"->goHome();"Fitness"->route(Tab.MORE,"fitness");else->sheet=group}
                Suite.journal -> when(group){"Journal"->journalView("entries");"Calendar"->journalView("calendar");"Memories"->journalView("photos");else->sheet=group}
                else -> when(group){"Today"->route(Tab.TODAY);"Calendar"->route(Tab.CALENDAR);"Focus"->route(Tab.MORE,"focus");"Tasks"->route(Tab.MORE,"tasks");else->sheet=group}
            }
        }
        val editor=Suite.journal && cur==Tab.JOURNAL && nav.journalEntry!=null
        val journalLocked=Suite.journal && Journal.lockEnabled && !Lock.unlocked.value
        BackHandler(enabled=sheet!=null || cur!=home || (Suite.journal && nav.journalView!="entries" && !editor)) {
            if(sheet!=null)sheet=null else goHome()
        }
        Scaffold(containerColor=p.bg, topBar={
            if(!editor) TopAppBar(title={Column {Text(title,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis);if(cur==home && sub==null){val n=remember(profileVersion,v){SuiteProfile.name(act)};if(n.isNotBlank())Text(n,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)}}},colors=TopAppBarDefaults.topAppBarColors(containerColor=p.sf,titleContentColor=p.tx))
        }, bottomBar={
            if(!editor && !journalLocked && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)==0) SuiteDock(items,active,::pickGroup)
        }) { pad -> Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize(),contentAlignment=Alignment.TopCenter) {
            Box(Modifier.widthIn(max=if(Suite.finance)1200.dp else 760.dp).fillMaxSize()) {
                when(cur) {
                    Tab.TODAY -> PlannerToday(act,nav)
                    Tab.CALENDAR -> CalendarScreen(act,nav)
                    Tab.JOURNAL -> JournalScreen(act,nav)
                    Tab.WORKOUT -> HealthOverview { page -> route(Tab.MORE,when(page){"train"->"fitness";"meds"->"medicine";else->page}) }
                    Tab.MONEY -> FinancePreview(act,financeSection,sheet!=null,quickRequest,{quickRequest=0L}){id->if(SuiteNavigation.financeValid(id))financeSection=id}
                    Tab.MORE -> key(sub,dark) { if(sub=="ownerProfile") SuiteProfileScreen(false,onAccount={route(Tab.MORE,"account")}){profileVersion++;goHome()} else if(sub=="account") SuiteAccountScreen(act,false){profileReady=SuiteProfile.ready(act);profileVersion++;if(SuiteAccount.mayOpen(act))act.enableSuiteAfterConsent();goHome()} else SuiteMore(act,nav,dark,goHome={goHome()}) }
                }
            }
        } }
        sheet?.let { group ->
            ModalBottomSheet(onDismissRequest={sheet=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=p.sf) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(group,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.padding(bottom=8.dp))
                    if(Suite.finance) SuiteNavigation.financeGroups.firstOrNull{it.first==group}?.second?.forEach { (id,label) ->
                        SuiteMenuRow(label,cur==Tab.MONEY && financeSection==id,"finance_$id"){financeSection=id;route(Tab.MONEY)}
                    } else {
                        val choices=when {
                            Suite.health && group=="Medicines" -> setOf("medicine","medicineSchedule")
                            Suite.health && group=="Vitals" -> setOf("vitals","hydration","sleep","symptoms")
                            Suite.health -> setOf("appointments","medicalRecords")
                            Suite.journal -> setOf("journalImport")
                            else -> setOf("habits","sched","rep","settings")
                        }
                        links.filter{it.third in choices}.forEach { (label,tab,page) -> SuiteMenuRow(label,cur==tab && sub==page,"route_$page"){route(tab,page)} }
                        if(Suite.journal) SuiteMenuRow("Tags",nav.journalView=="tags","journal_tags"){journalView("tags")}
                    }
                    if(group=="More" || group=="Tools") {
                        HorizontalDivider(Modifier.padding(vertical=8.dp))
                        SuiteMenuRow("Your profile",sub=="ownerProfile","route_ownerProfile"){route(Tab.MORE,"ownerProfile")}
                        SuiteMenuRow("Shared account",sub=="account","route_account"){route(Tab.MORE,"account")}
                        SuiteMenuRow("Settings & appearance",cur==Tab.MORE && sub==null,"route_preferences"){route(Tab.MORE)}
                        SuiteMenuRow("Help & FAQ",sub=="help","route_help"){route(Tab.MORE,"help")}
                        SuiteMenuRow("Terms & privacy",sub=="legal","route_legal"){route(Tab.MORE,"legal")}
                        if(Suite.finance) SuiteMenuRow("Lock finance",false,"finance_lock"){sheet=null;Lock.unlocked.value=false}
                    }
                }
            }
        }
    }
}

/** A single, inset-aware icon dock. Labels live in accessibility semantics and screen titles. */
@Composable private fun SuiteDock(items:List<Pair<String,ImageVector>>,selected:String,onSelect:(String)->Unit) {
    val p=LocalPal.current
    Box(Modifier.fillMaxWidth().background(p.bg).navigationBarsPadding().padding(horizontal=12.dp,vertical=6.dp),contentAlignment=Alignment.Center) {
        Surface(shape=RoundedCornerShape(26.dp),color=p.sf,shadowElevation=4.dp,modifier=Modifier.widthIn(max=440.dp).fillMaxWidth()) {
            Row(Modifier.padding(horizontal=6.dp,vertical=4.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                items.forEach { (label,icon) ->
                    val on=label==selected
                    Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(22.dp)).selectable(selected=on,role=Role.Tab,onClick={onSelect(label)}).testTag("dock_$label"),contentAlignment=Alignment.Center) {
                        Box(Modifier.size(width=48.dp,height=40.dp).clip(RoundedCornerShape(18.dp)).background(if(on)p.acT else p.sf),contentAlignment=Alignment.Center){Icon(icon,label,tint=if(on)p.ac else p.mu,modifier=Modifier.size(24.dp))}
                    }
                }
            }
        }
    }
}

@Composable private fun SuiteMenuRow(label:String,selected:Boolean,tag:String,action:()->Unit) {
    val p=LocalPal.current
    Surface(onClick=action,color=if(selected)p.acT else p.sf,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag(tag)) {
        Row(Modifier.padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Text(label,modifier=Modifier.weight(1f),color=if(selected)p.ac else p.tx);Icon(Ico.chev,null,tint=p.mu)}
    }
}

@Composable
private fun SuiteMore(act: MainActivity, nav: Nav, dark: Boolean, goHome: () -> Unit) {
    val p=LocalPal.current
    when(nav.more) {
        "fitness" -> WorkoutScreen(act,nav)
        "habits" -> HabitsScreen()
        "tasks" -> PlannerTasksScreen()
        "medicine" -> MedicineLog()
        "medicineSchedule" -> MedicineScheduleScreen()
        "hydration", "sleep", "symptoms", "appointments" -> HealthRecordScreen(nav.more!!)
        "medicalRecords" -> MedicalRecordsScreen()
        "focus" -> FocusStudio()
        "journalImport" -> JournalImport(act,nav)
        "vitals" -> VitalLog()
        "help" -> SuiteHelpScreen(act,onDone=goHome)
        "legal" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {Text("Terms of use",style=MaterialTheme.typography.titleLarge);Text(SuiteConsent.terms);Text("Privacy notice",style=MaterialTheme.typography.titleLarge);Text(SuiteConsent.privacy);Text(SuiteConsent.VERSION)}
        "sched","rep","settings" -> WebSection(act,"file:///android_asset/index.html?embed=${nav.more}",dark,goHome)
        else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Appearance",style=MaterialTheme.typography.titleLarge)
            listOf("system","light","dark").forEach { mode ->
                val selected=Repo.settings().str("theme","system")==mode
                OutlinedButton(onClick={Repo.settings().put("theme",mode);Repo.save(false)},modifier=Modifier.fillMaxWidth()){Text(if(selected) "✓ $mode" else mode)}
            }
            if(Suite.finance) Text("Finance uses one active ledger. The earlier native Money module is not exposed to avoid duplicate entry. Financial reports remain a local development preview.",color=p.mu)
            Text("Development build. Keep original Life Manager and a separate backup; migration and restoration are not yet verified.",color=p.mu)
        }
    }
}

/** Local preview only. No JavaScript bridge and no remote resources. Device authentication is required. */
@Composable
private fun FinancePreview(act: MainActivity, section: String, drawerOpen: Boolean, quickRequest:Long, onQuickOpened:()->Unit, onSection: (String) -> Unit) {
    val p = LocalPal.current
    var pendingCsv by remember { mutableStateOf<String?>(null) }
    var pendingSnapshot by remember { mutableStateOf<String?>(null) }
    val exportScope = rememberCoroutineScope()
    fun writeExport(uri: Uri?, content: String?) {
        if(uri==null || content==null) return
        exportScope.launch {
            val ok=withContext(Dispatchers.IO) { runCatching { act.contentResolver.openOutputStream(uri,"wt")?.use { it.write(content.toByteArray(Charsets.UTF_8)) } ?: error("No output stream") }.isSuccess }
            toast(act,if(ok) "Export saved" else "Could not write export")
        }
    }
    val csvPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> val text=pendingCsv;pendingCsv=null;writeExport(uri,text) }
    val snapshotPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> val text=pendingSnapshot;pendingSnapshot=null;writeExport(uri,text) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var ready by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var dataActionsExpanded by remember { mutableStateOf(false) }
    val templatePicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if(uri!=null) exportScope.launch {
            val ok=withContext(Dispatchers.IO) { runCatching { act.assets.open("finance_import_template.xlsx").use { src -> act.contentResolver.openOutputStream(uri,"wt")?.use { dst -> src.copyTo(dst) } ?: error("No output stream") } }.isSuccess }
            toast(act,if(ok) "Excel template saved" else "Could not save template")
        }
    }
    val importPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null && Lock.unlocked.value) exportScope.launch {
            importing=true;importError=null
            val parsed=withContext(Dispatchers.IO) { runCatching {
                val rows=act.contentResolver.openInputStream(uri)?.use { FinanceWorkbook.read(it) } ?: error("Cannot open workbook")
                JSONArray().apply { rows.forEach { row -> put(JSONArray(row)) } }.toString()
            } }
            importing=false
            if(Lock.unlocked.value && ready) {
                parsed.onSuccess { payload -> web?.evaluateJavascript("window.suitePreviewExcel&&suitePreviewExcel(JSON.parse("+JSONObject.quote(payload)+"))",null) }
                    .onFailure { importError=(it.message?.take(220) ?: "Invalid Excel workbook") + " For an original bank statement use BOB statement instead.";dataActionsExpanded=true }
            }
        }
    }

    val bankPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null && Lock.unlocked.value) exportScope.launch {
            importing=true;importError=null
            val parsed=withContext(Dispatchers.IO) { runCatching {
                val rows=act.contentResolver.openInputStream(uri)?.use { FinanceWorkbook.readBank(it) } ?: error("Cannot open statement")
                JSONArray().apply { rows.forEach { row -> put(JSONArray(row)) } }.toString()
            } }
            importing=false
            if(Lock.unlocked.value && ready) {
                parsed.onSuccess { payload -> dataActionsExpanded=false;web?.evaluateJavascript("window.suitePreviewBank&&suitePreviewBank(JSON.parse("+JSONObject.quote(payload)+"))",null) }
                    .onFailure { importError=it.message?.take(240) ?: "Invalid Bank of Baroda workbook";dataActionsExpanded=true }
            }
        }
    }

    val sectionCallback by rememberUpdatedState(onSection)
    LaunchedEffect(ready,section) { if(ready) web?.evaluateJavascript("window.suiteNavigate&&suiteNavigate("+JSONObject.quote(section)+")",null) }
    LaunchedEffect(ready,quickRequest) { if(ready && quickRequest!=0L) web?.evaluateJavascript("(function(){if(typeof openQuickAdd!=='function')return false;openQuickAdd();return true})()") { result -> if(result=="true")onQuickOpened() } }
    Column(Modifier.fillMaxSize()) {
        if(section=="data") {
        OutlinedButton(onClick={dataActionsExpanded=!dataActionsExpanded},modifier=Modifier.fillMaxWidth().padding(horizontal=12.dp)){Text(if(dataActionsExpanded) "− Import / export tools" else "+ Import / export tools")}
        if(dataActionsExpanded) {
        importError?.let { Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(horizontal=12.dp,vertical=4.dp)) }
        Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                OutlinedButton(enabled=ready&&!importing,onClick={templatePicker.launch("PLS_Finance_Import_Template.xlsx")},modifier=Modifier.weight(1f)){Text("↓ Excel template")}
                Button(enabled=ready&&!importing,onClick={importPicker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))},modifier=Modifier.weight(1f)){Text(if(importing) "Reading…" else "↑ Import Excel")}
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Button(enabled=ready&&!importing,onClick={bankPicker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))},modifier=Modifier.weight(1f)){Text("↑ BOB statement (.xlsx)")}
                OutlinedButton(enabled=ready&&!importing,onClick={dataActionsExpanded=false;web?.evaluateJavascript("window.suiteResumeBank&&suiteResumeBank()",null)},modifier=Modifier.weight(1f)){Text("Resume review")}
            }
            OutlinedButton(enabled=ready&&pendingCsv==null&&pendingSnapshot==null,onClick={
                confirm(act,"Export all transactions as unencrypted CSV? Choose a private destination.","Export") {
                web?.evaluateJavascript("JSON.stringify(typeof entries !== 'undefined' ? entries.map(e=>({date:e.Date,type:e.TransactionType,description:e.Description,amount:e.Amount,account:e.Account,category:e.Category,person:e.Person})) : [])") { raw ->
                    if(!Lock.unlocked.value)return@evaluateJavascript
                    val text=runCatching {
                        val arr=JSONArray(JSONTokener(raw).nextValue() as String)
                        buildString {
                            appendLine("Date,Type,Description,Amount,Account,Category,Person")
                            arr.objs().forEach { e ->
                                val fields=listOf("date","type","description","amount","account","category","person")
                                appendLine(fields.joinToString(",") { k -> if(k=="amount") e.str(k).toBigDecimalOrNull()?.toPlainString() ?: "" else SuiteRules.csvCell(e.str(k)) })
                            }
                        }
                    }.getOrNull()
                    if(text==null)toast(act,"Could not prepare CSV") else {pendingCsv=text;csvPicker.launch("pls-finance-transactions.csv")}
                }
                }
            },modifier=Modifier.fillMaxWidth()){Text("Export transactions (CSV)")}
            OutlinedButton(enabled=ready&&pendingCsv==null&&pendingSnapshot==null,onClick={
                confirm(act,"Export an unencrypted financial data snapshot? Choose a private destination. This is an export for inspection, not a tested restore file.","Export") {
                    web?.evaluateJavascript("JSON.stringify({format:'pls-finance-snapshot-v1',exportedAt:new Date().toISOString(),data:Object.fromEntries(['ft_entries_v2','ft_investments_v1','ft_recurring_v1','ft_rules_v1','ft_nw_history_v1','ft_accounts_v1','ft_month_overrides_v1','ft_var_income_v1','ft_trash_v1','ft_people_v1','ft_income_v2','ft_networth_v1','ft_goals_v1','ft_reporting_period_v1','ft_tally_ledger_masters_v2','ft_custom_subcategories_v1','ft_holding_register_v1','ft_insurance_register_v1'].map(k=>[k,localStorage.getItem(k)]))})") { raw ->
                        if(!Lock.unlocked.value)return@evaluateJavascript
                        val text=runCatching { JSONObject(JSONTokener(raw).nextValue() as String).toString(2) }.getOrNull()
                        if(text==null)toast(act,"Could not prepare snapshot") else {pendingSnapshot=text;snapshotPicker.launch("pls-finance-snapshot.json")}
                    }
                }
            },modifier=Modifier.fillMaxWidth()){Text("Export data snapshot (JSON)")}
        }
        Text("Unencrypted exports. Excel imports are previewed before saving. Full record restoration is not yet available.",modifier=Modifier.padding(horizontal=12.dp,vertical=3.dp),color=p.mu,style=MaterialTheme.typography.bodySmall)
        }
        }
    AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { c ->
        WebView(c).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.blockNetworkLoads = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.toString() != "file:///android_asset/finance_pro.html"
                override fun onPageFinished(view: WebView, url: String) { ready = url == "file:///android_asset/finance_pro.html" }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView, title: String?) {
                    val id=title?.takeIf{it.startsWith("PLS-section:")}?.removePrefix("PLS-section:") ?: return
                    if(ready && SuiteNavigation.financeValid(id)) sectionCallback(id)
                }
                override fun onJsAlert(view: WebView, url: String?, message: String?, result: JsResult): Boolean {
                    android.app.AlertDialog.Builder(act).setMessage(message)
                        .setPositiveButton("OK") { _, _ -> result.confirm() }
                        .setOnCancelListener { result.cancel() }.show()
                    return true
                }
                override fun onJsConfirm(view: WebView, url: String?, message: String?, result: JsResult): Boolean {
                    android.app.AlertDialog.Builder(act).setMessage(message)
                        .setPositiveButton("OK") { _, _ -> result.confirm() }
                        .setNegativeButton("Cancel") { _, _ -> result.cancel() }
                        .setOnCancelListener { result.cancel() }.show()
                    return true
                }
                override fun onShowFileChooser(w: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                    // Import/export is deliberately disabled until storage and migration are validated.
                    cb.onReceiveValue(null)
                    return true
                }
            }
            loadUrl("file:///android_asset/finance_pro.html")
            web = this
        }
    })
    BackHandler(enabled=!drawerOpen) { if(!ready) { if(section!="dashboard")sectionCallback("dashboard") else act.finish() } else web?.evaluateJavascript("window.suiteBack&&suiteBack()") { result -> if(result!="true") { if(section!="dashboard")sectionCallback("dashboard") else act.finish() } } }
    DisposableEffect(Unit) { onDispose { web?.destroy() } }
    }
}

