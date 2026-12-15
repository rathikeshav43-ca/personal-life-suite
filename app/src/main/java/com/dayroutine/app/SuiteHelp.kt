package com.dayroutine.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

object SuiteHelp {
    const val support = "+91 9370979499"
    fun seen(c:Context)=c.getSharedPreferences("suite_welcome",Context.MODE_PRIVATE).getBoolean("seen_v1",false)
    fun markSeen(c:Context)=c.getSharedPreferences("suite_welcome",Context.MODE_PRIVATE).edit().putBoolean("seen_v1",true).commit()
    val sections get() = when {
        Suite.finance -> listOf("Home" to "Balances, income, expenses and financial overview.","Transactions" to "Entries, accounts, people, reimbursement claims and recurring payments.","Wealth" to "Investments, net worth, holdings, insurance and goals.","Reports" to "Monthly analysis, cash flow, tax and returns.","Tools" to "Classification rules, Excel and BOB imports, exports, profile and support.")
        Suite.health -> listOf("Home" to "Overview of your health records.","Fitness" to "Exercise and nutrition logs.","Medicines" to "Dose history, schedules and stock.","Vitals" to "Measurements, hydration, sleep and symptoms.","More" to "Appointments, medical documents, profile and support.")
        Suite.journal -> listOf("Journal" to "Write, edit and search your entries; use date circles to revisit days.","Calendar" to "Browse entries by date.","Memories" to "Revisit photo entries.","More" to "Import daily activities from Planner, tags, profile and support.")
        else -> listOf("Today" to "Plan your routine or freely time activities; choose a date using the circles.","Calendar" to "Manage and manually share events and schedules.","Tasks" to "Create, prioritise and complete to-do items.","Focus" to "Focus timer and Android distraction settings; does not block apps automatically.","More" to "Habits, routine templates, insights, reminders, profile and support.")
    }
    val faq get()=listOf(
        "How do I navigate?" to "Tap an icon in the floating bottom dock. Some icons open a sheet of related features. Use + to add, the pencil to edit and × to close.",
        "How do I create a profile?" to "Choose Your profile under More or Tools. Use Connect shared account to register or sign in. A local profile works without Firebase.",
        "Can I use the same account in all apps?" to "Yes, when they are built with the same Firebase project. Use the same sign-in method, or link another method to your existing account. Each installation has one record owner; family switching is not enabled.",
        "Where is my data stored?" to "Actual records stay on this device. Only the optional shared identity and profile go online. Firebase is not a record backup. Do not uninstall or clear data containing important records.",
        "Why is Google or SMS sign-in unavailable?" to "The owner must configure Firebase, enable the provider and register the APK signing fingerprints. A fresh configured APK is needed. SMS verification is subject to provider quotas and charges.",
        "How do I update the app?" to "Install the next APK signed with the same key and package ID. Do not uninstall an earlier version with valuable records.") + when {
        Suite.finance -> listOf("How do I import my bank statement?" to "Tools > Data & exports > Import / export tools > BOB statement. Select the original .xlsx with date, narration, debit, credit and balance columns. Review and classify every row, then confirm posting. Use Import Excel only for the PLS template. PDF is not supported.","Why are statement headers not found?" to "Check that you used BOB statement rather than Import Excel, and that the workbook contains a transaction table, not just a summary or a PDF converted without columns. Contact support with a redacted example.","Why is a deposit not always income?" to "Transfers, borrowings and recoveries have different accounting treatments. Review each classification and reconcile against the statement before posting.")
        Suite.health -> listOf("Will reminders always arrive on time?" to "Android notification permissions and battery settings can delay reminders. This is not an emergency monitoring or medical advice service.")
        Suite.planner -> listOf("What is the difference between routine and free tracking?" to "Planned routine compares a schedule with actual progress; free tracking records what you start and finish. Focus profiles provide timers and system settings shortcuts.")
        else -> listOf("How do I import today's activities?" to "More > Import daily activity. Authorise the transfer from Planner, review the summary and save it as an entry.")
    }
}
@Composable fun SuiteHelpScreen(act:MainActivity, welcome:Boolean=false, onProfile:()->Unit={}, onDone:()->Unit={}) {
    Column(Modifier.fillMaxSize().imePadding().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(if(welcome) "Welcome to ${Suite.title}" else "Help & getting started",style=MaterialTheme.typography.headlineSmall)
            Text("A quick guide to your personal management app. Tap the icons below the screen to switch sections; secondary options appear in a sheet.")
            SuiteHelp.sections.forEach { (title,description) ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {Text(title,style=MaterialTheme.typography.titleMedium);Text(description,style=MaterialTheme.typography.bodyMedium)} }
            }
            Text("Frequently asked questions",style=MaterialTheme.typography.titleLarge)
            SuiteHelp.faq.forEach { (q,a) -> Text(q,style=MaterialTheme.typography.titleMedium);Text(a);HorizontalDivider() }
            Text("Customer care",style=MaterialTheme.typography.titleLarge)
            Text(SuiteHelp.support)
            OutlinedButton(onClick={runCatching{act.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:+919370979499")))}.onFailure{toast(act,"Call ${SuiteHelp.support}")}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Contact support")}
            Text("Private development preview. Do not share passwords, OTPs, signing keys or unredacted sensitive records with support.",style=MaterialTheme.typography.bodySmall)
        }
        if(welcome) {
            Button(onClick=onProfile,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("intro_profile")){Text("Set up profile & sign-in")}
            OutlinedButton(onClick=onDone,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("intro_continue")){Text("Continue to app")}
        } else TextButton(onClick=onDone,modifier=Modifier.fillMaxWidth()){Text("Back")}
    }
}
