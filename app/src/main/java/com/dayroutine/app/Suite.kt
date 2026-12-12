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
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    if (!consent) { AppTheme(isSystemInDarkTheme()) { ConsentGate(act) { consent = true; act.enableSuiteAfterConsent() } }; return }
    val v = Repo.version.intValue
    val tabs = Tab.values().filter { tabOn(it) }
    val nav = remember { Nav().apply { tab = tabs.first() } }
    val dark = when (remember(v) { Repo.settings().str("theme", "system") }) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(act.window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        if (Suite.finance || Suite.health || Suite.journal) {
            act.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    val launch = act.launch.value
    LaunchedEffect(launch) {
        if (launch != null) {
            handleLaunch(launch, nav)
            if (nav.tab !in tabs) nav.tab = tabs.first()
            act.launch.value = null
        }
    }
    val cur = if (nav.tab in tabs) nav.tab else tabs.first()
    BackHandler(enabled = cur != tabs.first()) { nav.tab = tabs.first(); nav.more = null }
    AppTheme(dark) {
        val p = LocalPal.current
        val drawer = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        fun route(tab: Tab, sub: String? = null) { nav.tab = tab; nav.more = sub; scope.launch { drawer.close() } }
        val links = when {
            Suite.health -> listOf(Triple("Overview", Tab.WORKOUT, null), Triple("Medicines", Tab.MORE, "medicine"), Triple("Vitals", Tab.MORE, "vitals"))
            Suite.journal -> listOf(Triple("Journal & memories", Tab.JOURNAL, null), Triple("Reflect on today", Tab.MORE, "journalImport"), Triple("Preferences", Tab.MORE, null))
            Suite.planner -> listOf(Triple("Today & tracking", Tab.TODAY, null), Triple("Calendar", Tab.CALENDAR, null), Triple("Focus studio", Tab.MORE, "focus"), Triple("Habits", Tab.MORE, "habits"), Triple("Routine templates", Tab.MORE, "sched"), Triple("Insights", Tab.MORE, "rep"))
            else -> listOf(Triple("Finance dashboard", Tab.MONEY, null), Triple("Original ledger (test only)", Tab.MORE, "legacyMoney"))
        }
        ModalNavigationDrawer(drawerState = drawer, drawerContent = {
            ModalDrawerSheet(drawerContainerColor = p.sf) {
                Column(Modifier.padding(20.dp)) {
                    Text(Suite.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = p.ac)
                    Text("Your personal space", color = p.mu)
                }
                HorizontalDivider()
                links.forEach { (label, tab, sub) -> NavigationDrawerItem(label = { Text(label) }, selected = cur == tab && nav.more == sub,
                    onClick = { route(tab, sub) }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) }
                NavigationDrawerItem(label = { Text("Settings & appearance") }, selected = cur == Tab.MORE && nav.more == null,
                    onClick = { route(Tab.MORE) }, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }) {
            Scaffold(containerColor = p.bg, topBar = {
                TopAppBar(title = { Text(Suite.title, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = { IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Ico.menu, "Open navigation") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = p.sf, titleContentColor = p.tx, navigationIconContentColor = p.ac))
            }, bottomBar = { if (!Suite.finance || cur == Tab.MORE) BottomBar(nav, tabs, cur) }) { pad ->
                Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = if (Suite.finance) 1200.dp else 760.dp).fillMaxSize()) {
                        when (cur) {
                            Tab.TODAY -> if (Suite.planner) PlannerToday(act, nav) else TodayScreen(act, nav)
                            Tab.CALENDAR -> CalendarScreen(act, nav)
                            Tab.JOURNAL -> JournalScreen(act, nav)
                            Tab.WORKOUT -> if (Suite.health) HealthHome(act, nav) else WorkoutScreen(act, nav)
                            Tab.MONEY -> if (Suite.finance) FinancePreview(act) else MoneyScreen(act, nav)
                            Tab.MORE -> SuiteMore(act, nav, dark)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuiteMore(act: MainActivity, nav: Nav, dark: Boolean) {
    val p = LocalPal.current
    val page = nav.more
    if (page != null && page in setOf("habits", "rep", "sched", "settings", "medicine", "financePro", "legacyMoney", "focus", "vitals", "journalImport", "legal")) {
        Column(Modifier.fillMaxSize()) {
            TopBar(when (page) {
                "habits" -> "Habits"
                "rep" -> "Insights"
                "sched" -> "Plan"
                "medicine" -> "Medicine log"
                "focus" -> "Focus studio"
                "journalImport" -> "Day reflection"
                "legal" -> "Terms & privacy"
                "vitals" -> "Vital measurements"
                "financePro" -> "Finance Pro preview"
                "legacyMoney" -> "Original Money module"
                else -> "Settings"
            }, onBack = { nav.more = null })
            BackHandler { nav.more = null }
            when (page) {
                "habits" -> HabitsScreen()
                "medicine" -> MedicineLog()
                "focus" -> FocusStudio()
                "journalImport" -> JournalImport(act, nav)
                "legal" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Terms of use", style=MaterialTheme.typography.titleLarge); Text(SuiteConsent.terms); Text("Privacy notice", style=MaterialTheme.typography.titleLarge); Text(SuiteConsent.privacy); Text(SuiteConsent.VERSION) }
                "vitals" -> VitalLog()
                "financePro" -> FinancePreview(act)
                "legacyMoney" -> MoneyScreen(act, nav)
                else -> key(page, dark) {
                    WebSection(act, "file:///android_asset/index.html?embed=$page", dark) { nav.more = null }
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Suite.title, style = MaterialTheme.typography.headlineSmall, color = p.tx)
        if (Suite.health) {
            Button(onClick = { nav.more = "medicine" }) { Text("Medicine log") }
            Text("Manual dose recording. Automated reminders are not yet enabled.", color = p.mu)
        }
        if (Suite.finance) {
            Button(onClick = { nav.more = "legacyMoney" }) { Text("Original Money module (separate ledger)") }
            Text("The updated finance preview is the main Money tab. Do not enter the same live transactions in both ledgers; migration and reconciliation are pending.", color = p.mu)
        }
        if (Suite.planner) {
            Button(onClick = { nav.more = "focus" }) { Text("Focus studio") }
            Button(onClick = { nav.more = "sched" }) { Text("Plan & schedules") }
            Button(onClick = { nav.more = "habits" }) { Text("Habits") }
            Button(onClick = { nav.more = "rep" }) { Text("Insights") }
            Button(onClick = { nav.more = "settings" }) { Text("Alarm settings") }
        }
        if (Suite.journal) Button(onClick = { nav.more = "journalImport" }) { Text("Import today from planner") }
        OutlinedButton(onClick = { nav.more = "legal" }) { Text("Terms & privacy") }
        Text("Appearance", color = p.tx)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("system", "light", "dark").forEach { mode ->
                OutlinedButton(onClick = { Repo.settings().put("theme", mode); Repo.save(false) }) { Text(mode) }
            }
        }
        Text("Development build. Data is stored separately in this app. Keep the original Life Manager installed; automatic backup and migration are not yet enabled in these split builds.", color = p.mu)
    }
}

/** Local preview only. No JavaScript bridge and no remote resources. Device authentication is required. */
@Composable
private fun FinancePreview(act: MainActivity) {
    val p = LocalPal.current
    var unlocked by remember { mutableStateOf(false) }
    // use a distinct authentication gate, even if the native Money tab was already unlocked
    if (!unlocked || !Lock.unlocked.value) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Unlock Finance Pro", color = p.tx)
            Text("Set a device screen lock if you have not already done so. This is an isolated local preview, not an encrypted financial vault.", color = p.mu)
            Button(onClick = { Lock.prompt(act, "Unlock Finance Pro") { unlocked = true } }) { Text("Unlock") }
        }
        return
    }
    var web by remember { mutableStateOf<WebView?>(null) }
    AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
        WebView(c).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.blockNetworkLoads = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.toString() != "file:///android_asset/finance_pro.html"
            }
            webChromeClient = object : WebChromeClient() {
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
    DisposableEffect(Unit) { onDispose { web?.destroy() } }
}

@Composable
private fun HealthHome(act: MainActivity, nav: Nav) {
    var page by remember { mutableStateOf(if (nav.workoutLog != null) "train" else "home") }
    LaunchedEffect(nav.workoutLog) { if (nav.workoutLog != null) page = "train" }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Seg(listOf("home" to "Today", "train" to "Fitness", "meds" to "Medicines", "vitals" to "Vitals"), page) { page = it }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (page) {
                "train" -> WorkoutScreen(act, nav)
                "meds" -> MedicineLog()
                "vitals" -> VitalLog()
                else -> HealthOverview { page = it }
            }
        }
    }
}
