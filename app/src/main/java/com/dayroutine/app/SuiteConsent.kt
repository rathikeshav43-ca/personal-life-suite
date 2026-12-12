package com.dayroutine.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

object SuiteConsent {
    const val VERSION = "2026-12-12-private-v2"
    private fun prefs(c: Context) = c.getSharedPreferences("suite_consent",Context.MODE_PRIVATE)
    fun accepted(c: Context) = prefs(c).getString("version",null)==VERSION
    fun accept(c: Context) = prefs(c).edit().putString("version",VERSION).putLong("accepted_at",System.currentTimeMillis()).commit()
    val terms = "Private adult testing only. Use your own or authorised data. You retain rights to your entries. This software is experimental; records and calculations may be inaccurate or lost. It is not medical advice, a guaranteed medication alarm, investment advice, a tax filing service or an emergency service. No professional services are enabled. Follow prescribed treatment and verify financial calculations independently. Do not infringe third-party rights. Indian law applies; mandatory statutory rights are not excluded."
    val data get() = when { Suite.health -> "Medicine schedules, stock, doses, hydration, symptoms, sleep, appointment notes, optional medical PDF/image attachments, readings, fitness and nutrition records to track your health. Local reminder notifications are optional and approximate. Opening a medical attachment shares it with the viewer you select."; Suite.journal -> "Journal text, mood, attachments, voice recordings and an optional planner summary to create personal entries."; Suite.planner -> "Routine, activity times, habits, calendar and optional contacts to plan and track time. A summary is sent to the journal only after your confirmation."; else -> "Financial entries, accounts, assets, liabilities and investment records for personal tracking and reports. Optional CSV and JSON snapshot exports are unencrypted; choose a private destination." }
    val privacy get() = "$data Records are intended to remain in app-private device storage in this split build. They are not guaranteed to be separately encrypted. No cloud sync, ads, analytics or professional data sharing is intended in this preview. Optional permissions are subject to Android controls; sharing/export may create separate copies. Keep only test data until the security and backup review is complete. To stop local processing, stop using the app and revoke permissions in Android Settings. To erase local records and acceptance, use Android Settings > Apps > this app > Storage > Clear data; this is irreversible and does not erase exported copies. The operator/contact is the private repository owner; a public grievance address must be added before external distribution."
}

@Composable fun ConsentGate(act: MainActivity, onAccept: () -> Unit) {
    var terms by remember { mutableStateOf(false) }; var privacy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(Suite.title,style=MaterialTheme.typography.headlineMedium)
        Text("Private development preview",style=MaterialTheme.typography.titleMedium)
        Text("Terms of use",style=MaterialTheme.typography.titleLarge); Text(SuiteConsent.terms)
        Row(verticalAlignment=Alignment.CenterVertically) {Checkbox(checked=terms,onCheckedChange={terms=it});Text("I accept the terms of use")}
        HorizontalDivider(); Text("Separate privacy notice",style=MaterialTheme.typography.titleLarge);Text(SuiteConsent.privacy)
        Row(verticalAlignment=Alignment.CenterVertically) {Checkbox(checked=privacy,onCheckedChange={privacy=it});Text("I consent to the described local processing")}
        Button(enabled=terms&&privacy,onClick={if(SuiteConsent.accept(act)) onAccept() else toast(act,"Could not record acceptance")},modifier=Modifier.fillMaxWidth()){Text("Accept and continue")}
        OutlinedButton(onClick={act.finish()},modifier=Modifier.fillMaxWidth()){Text("Decline and exit")}
        Text("Notice version ${SuiteConsent.VERSION}")
    }
}
